package tw.simple.mianxiamiime;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A plain QWERTY keyboard view whose touch targets are not fixed rectangles.
 *
 * Like the iPhone keyboard, the visible keys never change size, but the
 * invisible area that counts as "this key" grows for keys that are likely
 * to come next and shrinks for keys that cannot come next. Likelihood comes
 * from the imported code table: after typing a prefix, only some letters can
 * continue a real code.
 *
 * The bias only moves the border between neighbouring keys. Tapping the
 * centre of an "impossible" key still produces that key.
 */
public class KeyboardView extends View {

    public static final int ACTION_CHAR = 0;
    public static final int ACTION_SPACE = 1;
    public static final int ACTION_ENTER = 2;
    public static final int ACTION_BACKSPACE = 3;
    public static final int ACTION_SHIFT = 4;
    public static final int ACTION_TOGGLE_LANG = 5;
    public static final int ACTION_SYMBOLS = 6;
    public static final int ACTION_LETTERS = 7;
    public static final int ACTION_NONE = 8;
    public static final int ACTION_HIDE = 9;

    public static class Key {
        public final String label;
        public final int action;
        public final float weight;
        final RectF rect = new RectF();

        public Key(String label, int action, float weight) {
            this.label = label;
            this.action = action;
            this.weight = weight;
        }

        public static Key ch(String label) {
            return new Key(label, ACTION_CHAR, 1f);
        }

        public static Key spacer(float weight) {
            return new Key("", ACTION_NONE, weight);
        }
    }

    public interface Listener {
        void onKey(Key key);
    }

    private final Paint bgPaint = new Paint();
    private final Paint keyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specialPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pressedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private List<List<Key>> rows = new ArrayList<>();
    private Listener listener;
    private Key pressed;
    private Map<Character, Double> nextWeights;
    private double maxWeight = 1.0;

    // Long-press alternates (English mode: a -> á à â ã ...), keyed by label.
    private Map<String, String[]> longPressAlternates;
    private String[] popupAlternates;
    private Key popupKey;
    private int popupSelected = 0;
    private final RectF popupRect = new RectF();
    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (pressed != null && longPressAlternates != null) {
                String[] alts = longPressAlternates.get(pressed.label);
                if (alts != null && alts.length > 0) {
                    popupKey = pressed;
                    popupAlternates = alts;
                    popupSelected = 0;
                    invalidate();
                }
            }
        }
    };

    public void setLongPressAlternates(Map<String, String[]> alternates) {
        this.longPressAlternates = alternates;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean backspaceRepeated = false;
    private final Runnable backspaceRepeat = new Runnable() {
        @Override
        public void run() {
            if (pressed != null && pressed.action == ACTION_BACKSPACE && listener != null) {
                backspaceRepeated = true;
                listener.onKey(pressed);
                handler.postDelayed(this, 60);
            }
        }
    };

    public KeyboardView(Context context) {
        super(context);
        bgPaint.setColor(Color.rgb(236, 239, 241));
        keyPaint.setColor(Color.WHITE);
        specialPaint.setColor(Color.rgb(207, 216, 220));
        pressedPaint.setColor(Color.rgb(176, 190, 197));
        textPaint.setColor(Color.rgb(38, 50, 56));
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setRows(List<List<Key>> rows) {
        this.rows = rows;
        pressed = null;
        requestLayout();
        invalidate();
    }

    /** Weights for likely next characters; null disables prediction. */
    public void setNextWeights(Map<Character, Double> weights) {
        this.nextWeights = weights;
        this.maxWeight = 0.0;
        if (weights != null) {
            for (Double v : weights.values()) {
                if (v != null && v > maxWeight) maxWeight = v;
            }
        }
        if (maxWeight <= 0) maxWeight = 1.0;
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = Math.round(dp(58) * Math.max(1, rows.size()));
        setMeasuredDimension(width, height);
    }

    private void layoutKeys() {
        float width = getWidth();
        float rowHeight = rows.isEmpty() ? 0 : (float) getHeight() / rows.size();
        float gap = dp(3);
        for (int r = 0; r < rows.size(); r++) {
            List<Key> row = rows.get(r);
            float totalWeight = 0;
            for (Key k : row) totalWeight += k.weight;
            float x = 0;
            for (Key k : row) {
                float w = width * k.weight / totalWeight;
                k.rect.set(x + gap, r * rowHeight + gap,
                        x + w - gap, (r + 1) * rowHeight - gap);
                x += w;
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        layoutKeys();
        canvas.drawRect(0, 0, getWidth(), getHeight(), bgPaint);
        float radius = dp(6);
        for (List<Key> row : rows) {
            for (Key k : row) {
                if (k.action == ACTION_NONE) continue;
                Paint p = (k == pressed) ? pressedPaint
                        : (k.action == ACTION_CHAR ? keyPaint : specialPaint);
                canvas.drawRoundRect(k.rect, radius, radius, p);
                textPaint.setTextSize(dp(k.label.length() > 2 ? 15 : 20));
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                float cy = k.rect.centerY() - (fm.ascent + fm.descent) / 2f;
                canvas.drawText(k.label, k.rect.centerX(), cy, textPaint);
            }
        }
        drawPopup(canvas);
    }

    private void drawPopup(Canvas canvas) {
        if (popupAlternates == null || popupKey == null) return;
        float cellW = Math.max(popupKey.rect.width(), dp(44));
        float cellH = dp(54);
        float totalW = cellW * popupAlternates.length;
        float left = popupKey.rect.centerX() - totalW / 2f;
        left = Math.max(dp(2), Math.min(left, getWidth() - totalW - dp(2)));
        float top = popupKey.rect.top - cellH - dp(6);
        if (top < 0) top = popupKey.rect.bottom + dp(6);
        popupRect.set(left, top, left + totalW, top + cellH);
        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(Color.rgb(120, 130, 135));
        canvas.drawRoundRect(popupRect, dp(8), dp(8), shadow);
        for (int i = 0; i < popupAlternates.length; i++) {
            RectF cell = new RectF(left + i * cellW + dp(2), top + dp(2),
                    left + (i + 1) * cellW - dp(2), top + cellH - dp(2));
            canvas.drawRoundRect(cell, dp(6), dp(6),
                    i == popupSelected ? pressedPaint : keyPaint);
            textPaint.setTextSize(dp(22));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float cy = cell.centerY() - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(popupAlternates[i], cell.centerX(), cy, textPaint);
        }
    }

    private void updatePopupSelection(float x) {
        if (popupAlternates == null) return;
        float cellW = popupRect.width() / popupAlternates.length;
        int idx = (int) ((x - popupRect.left) / cellW);
        idx = Math.max(0, Math.min(idx, popupAlternates.length - 1));
        if (idx != popupSelected) {
            popupSelected = idx;
            invalidate();
        }
    }

    /**
     * Pick the key for a touch point. Special keys (space, enter, ...)
     * keep their exact rectangles. Character keys compete by distance to
     * their centre, adjusted by how likely they are to come next.
     */
    private Key pick(float x, float y) {
        layoutKeys();
        for (List<Key> row : rows) {
            for (Key k : row) {
                if (k.action != ACTION_CHAR && k.action != ACTION_NONE
                        && k.rect.contains(x, y)) {
                    return k;
                }
            }
        }
        Key best = null;
        double bestScore = Double.MAX_VALUE;
        for (List<Key> row : rows) {
            for (Key k : row) {
                if (k.action != ACTION_CHAR) continue;
                double dx = (x - k.rect.centerX()) / (k.rect.width() * 0.62);
                double dy = (y - k.rect.centerY()) / (k.rect.height() * 0.78);
                double score = dx * dx + dy * dy;
                if (nextWeights != null && k.label.length() == 1) {
                    char c = Character.toLowerCase(k.label.charAt(0));
                    Double w = nextWeights.get(c);
                    if (w != null) {
                        // Likely next key: its area grows.
                        score -= 0.45 * (w / maxWeight);
                    } else if ((c >= 'a' && c <= 'z') || c == ',' || c == '.'
                            || c == '\'' || c == '[' || c == ']') {
                        // Cannot continue any code: its area shrinks,
                        // but its centre still wins when tapped directly.
                        score += 0.55;
                    }
                }
                if (score < bestScore) {
                    bestScore = score;
                    best = k;
                }
            }
        }
        return best;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = pick(event.getX(), event.getY());
                backspaceRepeated = false;
                popupAlternates = null;
                popupKey = null;
                if (pressed != null && pressed.action == ACTION_BACKSPACE) {
                    handler.postDelayed(backspaceRepeat, 420);
                } else if (pressed != null && longPressAlternates != null
                        && longPressAlternates.containsKey(pressed.label)) {
                    handler.postDelayed(longPressRunnable, 350);
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (popupAlternates != null) {
                    updatePopupSelection(event.getX());
                    return true;
                }
                Key k = pick(event.getX(), event.getY());
                if (k != pressed) {
                    pressed = k;
                    handler.removeCallbacks(longPressRunnable);
                    if (pressed != null && longPressAlternates != null
                            && longPressAlternates.containsKey(pressed.label)) {
                        handler.postDelayed(longPressRunnable, 350);
                    }
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(backspaceRepeat);
                handler.removeCallbacks(longPressRunnable);
                if (popupAlternates != null && listener != null) {
                    listener.onKey(new Key(popupAlternates[popupSelected],
                            ACTION_CHAR, 1f));
                } else {
                    Key up = pick(event.getX(), event.getY());
                    if (up != null) pressed = up;
                    if (pressed != null && listener != null
                            && !(pressed.action == ACTION_BACKSPACE && backspaceRepeated)) {
                        listener.onKey(pressed);
                    }
                }
                popupAlternates = null;
                popupKey = null;
                pressed = null;
                invalidate();
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(backspaceRepeat);
                handler.removeCallbacks(longPressRunnable);
                popupAlternates = null;
                popupKey = null;
                pressed = null;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
