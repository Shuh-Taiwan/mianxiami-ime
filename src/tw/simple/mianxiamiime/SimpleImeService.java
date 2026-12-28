package tw.simple.mianxiamiime;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.widget.ImageView;
import android.widget.Toast;
import android.graphics.Color;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal offline IME: type a code, tap a candidate (or press space for
 * the first one). No network, no learning, no settings beyond importing
 * the code table in the main activity.
 */
public class SimpleImeService extends InputMethodService
        implements KeyboardView.Listener {

    private static final int MODE_ZH = 0;
    private static final int MODE_EN = 1;
    private static final int MODE_SYM = 2;

    private CodeTable table = new CodeTable();
    private int mode = MODE_ZH;
    private int prevMode = MODE_ZH; // mode to return to from symbols
    private boolean shift = false;
    private final StringBuilder composing = new StringBuilder();

    private static SimpleImeService instance;

    private SpeechRecognizer recognizer;
    private boolean listening = false;
    private String voiceStatus = null;
    private ImageView micButton;
    private boolean usingOnDevice = false;
    private boolean triedFallback = false;

    private LinearLayout candidateBar;
    private HorizontalScrollView candidateScroll;
    private KeyboardView keyboard;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final CodeTable loaded = CodeTable.load(SimpleImeService.this);
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        table = loaded;
                        refresh();
                    }
                });
            }
        }).start();
    }

    @Override
    public View onCreateInputView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(236, 239, 241));

        candidateBar = new LinearLayout(this);
        candidateBar.setOrientation(LinearLayout.HORIZONTAL);
        candidateBar.setGravity(Gravity.CENTER_VERTICAL);
        candidateBar.setMinimumHeight(dp(54));

        candidateScroll = new HorizontalScrollView(this);
        candidateScroll.setHorizontalScrollBarEnabled(false);
        candidateScroll.addView(candidateBar);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.addView(candidateScroll, new LinearLayout.LayoutParams(
                0, dp(54), 1f));
        ImageView mic = new ImageView(this);
        micButton = mic;
        mic.setImageResource(R.drawable.ic_mic);
        mic.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        mic.setPadding(dp(14), dp(12), dp(14), dp(12));
        mic.setBackgroundResource(android.R.drawable.list_selector_background);
        mic.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startVoiceInput();
            }
        });
        topBar.addView(mic, new LinearLayout.LayoutParams(dp(58), dp(54)));
        root.addView(topBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54)));

        keyboard = new KeyboardView(this);
        keyboard.setListener(this);
        root.addView(keyboard, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        // Reload in case the table was imported after the service started.
        table = CodeTable.load(this);
        refresh();
        return root;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        composing.setLength(0);
        table = CodeTable.load(this);
        refresh();
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        if (listening) stopVoiceInput();
        composing.setLength(0);
        super.onFinishInputView(finishingInput);
    }

    // ------------------------------------------------------------------ keys

    @Override
    public void onKey(KeyboardView.Key key) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;

        switch (key.action) {
            case KeyboardView.ACTION_TOGGLE_LANG:
                finishComposing(ic);
                mode = (mode == MODE_ZH) ? MODE_EN : MODE_ZH;
                shift = false;
                refresh();
                break;
            case KeyboardView.ACTION_SYMBOLS:
                finishComposing(ic);
                prevMode = mode;
                mode = MODE_SYM;
                refresh();
                break;
            case KeyboardView.ACTION_LETTERS:
                mode = prevMode;
                refresh();
                break;
            case KeyboardView.ACTION_SHIFT:
                shift = !shift;
                refresh();
                break;
            case KeyboardView.ACTION_BACKSPACE:
                if (composing.length() > 0) {
                    composing.deleteCharAt(composing.length() - 1);
                    refresh();
                } else {
                    ic.deleteSurroundingText(1, 0);
                }
                break;
            case KeyboardView.ACTION_SPACE:
                if (mode == MODE_ZH && composing.length() > 0) {
                    List<CodeTable.Entry> cands =
                            table.candidates(composing.toString(), 1);
                    if (!cands.isEmpty()) {
                        commit(ic, cands.get(0).word);
                        break;
                    }
                }
                finishComposing(ic);
                ic.commitText(" ", 1);
                break;
            case KeyboardView.ACTION_HIDE:
                requestHideSelf(0);
                break;
            case KeyboardView.ACTION_ENTER:
                if (composing.length() > 0) {
                    commit(ic, composing.toString());
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
                }
                break;
            case KeyboardView.ACTION_CHAR:
            default:
                handleChar(ic, key.label);
                break;
        }
    }

    // ------------------------------------------------------- hardware keys

    /** Bluetooth / USB keyboard support: in Chinese mode physical keys feed
     *  the same composing logic as the on-screen keyboard. In English or
     *  symbol mode keys pass through to the app untouched, except
     *  Ctrl+Space which toggles Chinese/English. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return super.onKeyDown(keyCode, event);

        if (keyCode == KeyEvent.KEYCODE_SPACE && event.isCtrlPressed()) {
            onKey(new KeyboardView.Key("", KeyboardView.ACTION_TOGGLE_LANG, 1f));
            return true;
        }
        if (mode != MODE_ZH) return super.onKeyDown(keyCode, event);

        if (keyCode >= KeyEvent.KEYCODE_A && keyCode <= KeyEvent.KEYCODE_Z) {
            char c = (char) ('a' + keyCode - KeyEvent.KEYCODE_A);
            handleChar(ic, String.valueOf(c));
            return true;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_COMMA: handleChar(ic, ","); return true;
            case KeyEvent.KEYCODE_PERIOD: handleChar(ic, "."); return true;
            case KeyEvent.KEYCODE_APOSTROPHE: handleChar(ic, "'"); return true;
            case KeyEvent.KEYCODE_LEFT_BRACKET: handleChar(ic, "["); return true;
            case KeyEvent.KEYCODE_RIGHT_BRACKET: handleChar(ic, "]"); return true;
            case KeyEvent.KEYCODE_SPACE:
                if (composing.length() > 0) {
                    onKey(new KeyboardView.Key("", KeyboardView.ACTION_SPACE, 1f));
                    return true;
                }
                return super.onKeyDown(keyCode, event);
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (composing.length() > 0) {
                    onKey(new KeyboardView.Key("", KeyboardView.ACTION_ENTER, 1f));
                    return true;
                }
                return super.onKeyDown(keyCode, event);
            case KeyEvent.KEYCODE_DEL:
                if (composing.length() > 0) {
                    onKey(new KeyboardView.Key("", KeyboardView.ACTION_BACKSPACE, 1f));
                    return true;
                }
                return super.onKeyDown(keyCode, event);
            case KeyEvent.KEYCODE_ESCAPE:
                if (composing.length() > 0) {
                    composing.setLength(0);
                    refresh();
                    return true;
                }
                return super.onKeyDown(keyCode, event);
            default:
                if (composing.length() > 0
                        && keyCode >= KeyEvent.KEYCODE_1
                        && keyCode <= KeyEvent.KEYCODE_0) {
                    int idx = keyCode == KeyEvent.KEYCODE_0
                            ? 9 : keyCode - KeyEvent.KEYCODE_1;
                    List<CodeTable.Entry> cands =
                            table.candidates(composing.toString(), 10);
                    if (idx < cands.size()) {
                        commit(ic, cands.get(idx).word);
                        return true;
                    }
                }
                return super.onKeyDown(keyCode, event);
        }
    }

    private void handleChar(InputConnection ic, String label) {
        if (label == null || label.isEmpty()) return;
        if (mode == MODE_SYM) {
            ic.commitText(label, 1);
            return;
        }
        if (mode == MODE_EN) {
            String out = shift ? label.toUpperCase() : label;
            ic.commitText(out, 1);
            if (shift) {
                shift = false;
                refresh();
            }
            return;
        }
        // Chinese mode: letters and , . ' [ ] build up a code
        // (the user's table uses all of them inside codes).
        char c = Character.toLowerCase(label.charAt(0));
        if ((c >= 'a' && c <= 'z') || c == ',' || c == '.' || c == '\''
                || c == '[' || c == ']') {
            composing.append(c);
            refresh();
        } else {
            if (composing.length() > 0) {
                List<CodeTable.Entry> cands =
                        table.candidates(composing.toString(), 1);
                if (!cands.isEmpty()) {
                    composing.setLength(0);
                    ic.commitText(cands.get(0).word, 1);
                } else {
                    finishComposing(ic);
                }
            }
            ic.commitText(label, 1);
            refresh();
        }
    }

    /**
     * Inline dictation: tap, speak, text appears in
     * place. Tries the on-device recognizer first; if that engine fails
     * immediately (common when its language model is not downloaded),
     * falls back to the regular system recognizer -- still inline, never
     * a separate voice-typing screen.
     */
    private void startVoiceInput() {
        if (listening) {
            stopVoiceInput();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            Intent intent = new Intent(this, VoiceActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "這台裝置沒有可用的語音辨識服務",
                    Toast.LENGTH_LONG).show();
            return;
        }
        triedFallback = false;
        boolean preferOnDevice = Build.VERSION.SDK_INT >= 31
                && SpeechRecognizer.isOnDeviceRecognitionAvailable(this);
        beginListening(preferOnDevice);
    }

    private void beginListening(boolean onDevice) {
        destroyRecognizer();
        usingOnDevice = onDevice;
        recognizer = onDevice
                ? SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
                : SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {
                voiceStatus = "聆聽中…請說話";
                refreshCandidates();
            }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() {
                voiceStatus = "辨識中…";
                refreshCandidates();
            }
            @Override public void onError(int error) {
                boolean noSpeech = error == SpeechRecognizer.ERROR_NO_MATCH
                        || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
                if (usingOnDevice && !triedFallback && !noSpeech) {
                    // On-device engine failed right away: retry inline with
                    // the regular system recognizer.
                    triedFallback = true;
                    beginListening(false);
                    return;
                }
                listening = false;
                voiceStatus = null;
                updateMicButton();
                destroyRecognizer();
                if (!noSpeech) {
                    Toast.makeText(SimpleImeService.this,
                            "語音辨識失敗（" + errorName(error) + "）",
                            Toast.LENGTH_LONG).show();
                }
                refreshCandidates();
            }
            @Override public void onResults(Bundle results) {
                listening = false;
                voiceStatus = null;
                updateMicButton();
                java.util.ArrayList<String> texts = results
                        .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                InputConnection ic = getCurrentInputConnection();
                if (ic != null && texts != null && !texts.isEmpty()) {
                    finishComposing(ic);
                    ic.commitText(texts.get(0), 1);
                }
                destroyRecognizer();
                refresh();
            }
            @Override public void onPartialResults(Bundle partial) {
                java.util.ArrayList<String> texts = partial
                        .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (texts != null && !texts.isEmpty()) {
                    voiceStatus = texts.get(0);
                    refreshCandidates();
                }
            }
            @Override public void onEvent(int eventType, Bundle params) { }
        });
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,
                mode == MODE_EN ? "en-US" : "zh-TW");
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        if (onDevice) {
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        }
        listening = true;
        voiceStatus = "準備中…";
        updateMicButton();
        refreshCandidates();
        recognizer.startListening(intent);
    }

    private String errorName(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_AUDIO: return "錄音錯誤";
            case SpeechRecognizer.ERROR_CLIENT: return "用戶端錯誤";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "沒有麥克風權限";
            case SpeechRecognizer.ERROR_NETWORK: return "網路錯誤";
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "網路逾時";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "辨識忙碌中";
            case SpeechRecognizer.ERROR_SERVER: return "伺服器錯誤";
            case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED: return "不支援此語言";
            case SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE: return "語言模型未下載";
            default: return "代碼 " + error;
        }
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            recognizer.destroy();
            recognizer = null;
        }
    }

    private void stopVoiceInput() {
        if (recognizer != null) recognizer.stopListening();
        listening = false;
        voiceStatus = null;
        updateMicButton();
        refreshCandidates();
    }

    private void updateMicButton() {
        if (micButton != null) {
            micButton.setColorFilter(listening
                    ? Color.rgb(211, 47, 47) : Color.rgb(55, 71, 79));
        }
    }

    private void commit(InputConnection ic, String text) {
        composing.setLength(0);
        ic.commitText(text, 1);
        refresh();
    }

    private void finishComposing(InputConnection ic) {
        if (composing.length() > 0) {
            ic.commitText(composing.toString(), 1);
            composing.setLength(0);
        }
    }

    // ------------------------------------------------------------------ view

    private void refresh() {
        if (keyboard == null || candidateBar == null) return;
        keyboard.setRows(buildRows());
        keyboard.setNextWeights(mode == MODE_ZH
                ? table.nextKeyWeights(composing.toString())
                : null);
        keyboard.setLongPressAlternates(mode == MODE_EN ? alternates() : null);
        refreshCandidates();

        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            if (composing.length() > 0) {
                ic.setComposingText(composing.toString(), 1);
            } else {
                ic.finishComposingText();
            }
        }
    }

    private void refreshCandidates() {
        candidateBar.removeAllViews();
        candidateScroll.scrollTo(0, 0);

        if (voiceStatus != null) {
            candidateBar.addView(candidateText(voiceStatus, false, null));
            return;
        }

        if (table.isEmpty()) {
            candidateBar.addView(candidateText(
                    "尚未匯入字根表，請開「免蝦米輸入法」App 匯入", false, null));
            return;
        }
        if (mode != MODE_ZH || composing.length() == 0) {
            candidateBar.addView(candidateText(
                    mode == MODE_EN ? "英文" : (mode == MODE_SYM ? "符號" : "中文"),
                    false, null));
            return;
        }

        candidateBar.addView(candidateText(composing.toString(), true, null));
        List<CodeTable.Entry> cands = table.candidates(composing.toString(), 60);
        if (cands.isEmpty()) {
            candidateBar.addView(candidateText("（無此編碼）", false, null));
            return;
        }
        for (final CodeTable.Entry e : cands) {
            candidateBar.addView(candidateText(e.word, false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    InputConnection ic = getCurrentInputConnection();
                    if (ic != null) commit(ic, e.word);
                }
            }));
        }
    }

    private TextView candidateText(String text, boolean isCode,
                                   View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(isCode ? 18 : 21);
        tv.setTextColor(isCode ? Color.rgb(21, 101, 192) : Color.rgb(38, 50, 56));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(6), dp(12), dp(6));
        if (click != null) {
            tv.setOnClickListener(click);
            tv.setBackgroundResource(android.R.drawable.list_selector_background);
        }
        return tv;
    }

    private List<List<KeyboardView.Key>> buildRows() {
        List<List<KeyboardView.Key>> rows = new ArrayList<>();
        if (mode == MODE_SYM) {
            rows.add(charRow("1234567890"));
            rows.add(charRow("，。、；：？！「」"));
            rows.add(charRow("『』（）《》…—～"));
            rows.add(charRow("!@#$%^&*()"));
            List<KeyboardView.Key> r = new ArrayList<>();
            for (String s : new String[]{"-", "_", "=", "+", "[", "]", "{", "}", "\\", "|"}) {
                r.add(KeyboardView.Key.ch(s));
            }
            rows.add(r);
            List<KeyboardView.Key> r2 = new ArrayList<>();
            for (String s : new String[]{";", ":", "'", "\"", "/", "<", ">", "`", "~"}) {
                r2.add(KeyboardView.Key.ch(s));
            }
            r2.add(new KeyboardView.Key("⌫", KeyboardView.ACTION_BACKSPACE, 1.4f));
            rows.add(r2);
            rows.add(bottomRow(prevMode == MODE_ZH ? "中" : "ABC", KeyboardView.ACTION_LETTERS));
            return rows;
        }

        rows.add(charRow("1234567890"));
        rows.add(charRow(shift && mode == MODE_EN ? "QWERTYUIOP" : "qwertyuiop"));
        List<KeyboardView.Key> row2 = new ArrayList<>();
        row2.add(KeyboardView.Key.spacer(0.5f));
        row2.addAll(charRow(shift && mode == MODE_EN ? "ASDFGHJKL" : "asdfghjkl"));
        row2.add(KeyboardView.Key.spacer(0.5f));
        rows.add(row2);

        List<KeyboardView.Key> row3 = new ArrayList<>();
        row3.add(new KeyboardView.Key(shift ? "⇪" : "⇧",
                KeyboardView.ACTION_SHIFT, 1.5f));
        row3.addAll(charRow(shift && mode == MODE_EN ? "ZXCVBNM" : "zxcvbnm"));
        row3.add(new KeyboardView.Key("⌫", KeyboardView.ACTION_BACKSPACE, 1.5f));
        rows.add(row3);

        // Label shows the mode you switch TO: En while typing Chinese, 中 while typing English.
        rows.add(bottomRow(mode == MODE_ZH ? "En" : "中",
                KeyboardView.ACTION_TOGGLE_LANG));
        return rows;
    }

    /** Bottom row with the space key centred: equal weight on both sides. */
    private List<KeyboardView.Key> bottomRow(String langLabel, int langAction) {
        List<KeyboardView.Key> row = new ArrayList<>();
        row.add(new KeyboardView.Key("⌄", KeyboardView.ACTION_HIDE, 1.0f));
        row.add(new KeyboardView.Key(langLabel, langAction, 1.4f));
        if (mode == MODE_SYM) {
            row.add(KeyboardView.Key.ch(","));
            row.add(KeyboardView.Key.ch("."));
            row.add(new KeyboardView.Key("?", KeyboardView.ACTION_CHAR, 1.2f));
        } else {
            row.add(new KeyboardView.Key("?123", KeyboardView.ACTION_SYMBOLS, 1.2f));
            row.add(KeyboardView.Key.ch(","));
            row.add(KeyboardView.Key.ch("."));
        }
        row.add(new KeyboardView.Key("空白", KeyboardView.ACTION_SPACE, 3.2f));
        String[] right = mode == MODE_ZH ? new String[]{"'", "[", "]"}
                : mode == MODE_EN ? new String[]{"'", "@", "-"}
                : new String[]{"'", "\"", ":"};
        for (String r : right) {
            row.add(new KeyboardView.Key(r, KeyboardView.ACTION_CHAR, 1.2f));
        }
        row.add(new KeyboardView.Key("⏎", KeyboardView.ACTION_ENTER, 2.0f));
        return row;
    }

    /** Long-press alternates for English mode, Portuguese letters first. */
    private Map<String, String[]> alternates() {
        String[][] base = {
            {"a", "á", "à", "â", "ã", "ä", "å", "æ"},
            {"c", "ç", "ć", "č"},
            {"e", "é", "è", "ê", "ë"},
            {"i", "í", "ì", "î", "ï"},
            {"n", "ñ"},
            {"o", "ó", "ò", "ô", "õ", "ö", "ø", "œ"},
            {"u", "ú", "ù", "û", "ü"},
            {"y", "ý", "ÿ"},
            {"s", "ß", "ś", "š"},
            {"l", "ł"},
            {"d", "đ"},
            {"z", "ž", "ź", "ż"},
            {"g", "ğ"},
            {"r", "ř"},
            {"t", "ť"},
        };
        Map<String, String[]> map = new HashMap<>();
        for (String[] row : base) {
            String key = shift ? row[0].toUpperCase() : row[0];
            String[] values = new String[row.length - 1];
            for (int i = 1; i < row.length; i++) {
                values[i - 1] = shift ? row[i].toUpperCase() : row[i];
            }
            map.put(key, values);
        }
        return map;
    }

    private List<KeyboardView.Key> charRow(String chars) {
        List<KeyboardView.Key> row = new ArrayList<>();
        for (int i = 0; i < chars.length(); i++) {
            row.add(KeyboardView.Key.ch(String.valueOf(chars.charAt(i))));
        }
        return row;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
