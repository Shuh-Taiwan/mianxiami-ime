package tw.simple.mianxiamiime;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;

public class MainActivity extends Activity {

    private static final int REQ_IMPORT = 1;
    static final String PREFS = "ime_prefs";
    static final String PREF_COUNT = "entry_count";
    static final String PREF_NAME = "table_name";

    private TextView statusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("免蝦米輸入法");
        title.setTextSize(26);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("離線輸入法，不聯網、不收集輸入內容。\n"
                + "匯入你自己的字根表（.lime 或 .cin）後即可打字。\n"
                + "打字時會依已輸入的編碼預測下一顆按鍵，"
                + "自動放大它的觸控判定區，手指按偏一點也比較不容易按錯。\n"
                + "中文模式打 ,,t＋空白是繁體、,,c＋空白是簡體、,,j＋空白是日文（假名與日文漢字）。\n"
                + "候選列右邊的地球鍵可以切換到其他輸入法。");
        desc.setTextSize(16);
        desc.setPadding(0, dp(8), 0, dp(16));
        root.addView(desc);

        statusView = new TextView(this);
        statusView.setTextSize(16);
        statusView.setPadding(0, 0, 0, dp(16));
        root.addView(statusView);

        Button importBtn = new Button(this);
        importBtn.setText("匯入字根表（.lime / .cin）");
        importBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, REQ_IMPORT);
            }
        });
        root.addView(importBtn);

        Button settingsBtn = new Button(this);
        settingsBtn.setText("開啟輸入法設定（啟用本鍵盤）");
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            }
        });
        root.addView(settingsBtn);

        Button switchBtn = new Button(this);
        switchBtn.setText("切換輸入法");
        switchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                InputMethodManager imm = (InputMethodManager)
                        getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showInputMethodPicker();
            }
        });
        root.addView(switchBtn);

        TextView testLabel = new TextView(this);
        testLabel.setText("在這裡試打：");
        testLabel.setTextSize(16);
        testLabel.setPadding(0, dp(20), 0, dp(4));
        root.addView(testLabel);

        EditText test = new EditText(this);
        test.setHint("切換到「免蝦米輸入法」後在這裡打字");
        test.setMinLines(3);
        root.addView(test);

        setContentView(root);
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void refreshStatus() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        int count = prefs.getInt(PREF_COUNT, 0);
        String name = prefs.getString(PREF_NAME, "");
        if (count > 0) {
            statusView.setText("目前字根表：" + name + "\n共 " + count + " 筆對應。");
        } else {
            statusView.setText("尚未匯入字根表。請先匯入你的字根表（.lime 或 .cin 檔）。");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_IMPORT || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;

        final String displayName = queryDisplayName(uri);
        statusView.setText("匯入中…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    InputStream in = getContentResolver().openInputStream(uri);
                    if (in == null) throw new Exception("無法開啟檔案");
                    CodeTable table = CodeTable.parse(in);
                    if (table.isEmpty()) throw new Exception("檔案裡讀不到字根對應");
                    table.save(MainActivity.this);
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                            .putInt(PREF_COUNT, table.size())
                            .putString(PREF_NAME, displayName)
                            .apply();
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            refreshStatus();
                            Toast.makeText(MainActivity.this,
                                    "匯入完成，共 " + table.size() + " 筆",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            refreshStatus();
                            Toast.makeText(MainActivity.this,
                                    "匯入失敗：" + e.getMessage(),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private String queryDisplayName(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = cursor.getString(idx);
                    if (name != null && !name.isEmpty()) return name;
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return "字根表";
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
