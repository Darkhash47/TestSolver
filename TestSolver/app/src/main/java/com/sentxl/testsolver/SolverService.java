package com.sentxl.testsolver;

import android.accessibilityservice.AccessibilityService;
import android.annotation.TargetApi;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SolverService extends AccessibilityService {

    private static final int MAX_ITEMS = 400;

    private static final String SYS_TEXT =
            "Ты помощник для решения тестов. Тебе дают список текстовых элементов с экрана телефона "
                    + "в формате `id: текст`. Пометка [вариант] значит, что элемент это переключатель или чекбокс.\n"
                    + "Задача: найти на экране вопросы теста и определить правильные ответы.\n"
                    + "- Если у вопроса есть варианты ответа, в ids укажи номера элементов с правильным вариантом "
                    + "(сам текст варианта, а не вопрос). Если правильных несколько, укажи все.\n"
                    + "- Если вариантов нет (открытый вопрос), ids оставь пустым и напиши ответ кратко.\n"
                    + "- В answer пиши букву или номер варианта, если он есть, и сам ответ коротко.\n"
                    + "- Отвечай на языке вопроса. Элементы интерфейса (меню, кнопки, время) пропускай.\n"
                    + "Верни только JSON: {\"items\":[{\"q\":\"вопрос кратко\",\"answer\":\"ответ\",\"ids\":[3],"
                    + "\"confidence\":90}],\"note\":\"\"}. Если вопросов на экране нет, items пустой, "
                    + "а в note коротко объясни почему.";

    private static final String SYS_SHOT =
            "Ты помощник для решения тестов. Тебе дают скриншот экрана телефона.\n"
                    + "Задача: найти на скриншоте вопросы теста и определить правильные ответы.\n"
                    + "- Если у вопроса есть варианты ответа, для каждого правильного варианта верни box: рамку "
                    + "[ymin, xmin, ymax, xmax] в координатах 0-1000 относительно скриншота, охватывающую текст варианта.\n"
                    + "- Если вариантов нет, boxes оставь пустым и напиши ответ кратко.\n"
                    + "- В answer пиши букву или номер варианта, если он есть, и сам ответ коротко.\n"
                    + "- Отвечай на языке вопроса.\n"
                    + "Верни только JSON: {\"items\":[{\"q\":\"вопрос кратко\",\"answer\":\"ответ\","
                    + "\"boxes\":[[500,100,540,900]],\"confidence\":90}],\"note\":\"\"}. Если вопросов нет, "
                    + "items пустой, а в note коротко объясни почему.";

    private static class Item {
        int id;
        String text;
        Rect rect;
        boolean option;
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;

    private TextView bubble;
    private WindowManager.LayoutParams bubbleLp;
    private GradientDrawable bubbleBg;

    private HighlightView highlight;
    private TextView banner;

    private boolean busy = false;

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        createBubble();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Ничего не делаем: работаем только по нажатию кнопки.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        clearOverlays();
        if (bubble != null && bubble.isAttachedToWindow()) wm.removeView(bubble);
        super.onDestroy();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private WindowManager.LayoutParams overlayParams(int w, int h, int flags) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                w, h,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return lp;
    }

    // ---------------------------------------------------------------- bubble

    private void createBubble() {
        bubble = new TextView(this);
        bubble.setText("?");
        bubble.setTextColor(Color.WHITE);
        bubble.setTextSize(20);
        bubble.setTypeface(Typeface.DEFAULT_BOLD);
        bubble.setGravity(Gravity.CENTER);

        bubbleBg = new GradientDrawable();
        bubbleBg.setShape(GradientDrawable.OVAL);
        bubbleBg.setColor(0xFF2563EB);
        bubbleBg.setStroke(dp(2), 0x66FFFFFF);
        bubble.setBackground(bubbleBg);

        int opacity = Prefs.get(this).getInt(Prefs.OPACITY, 75);
        bubble.setAlpha(Math.max(15, Math.min(100, opacity)) / 100f);

        int size = dp(46);
        bubbleLp = overlayParams(size, size,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        bubbleLp.x = 0;
        bubbleLp.y = getResources().getDisplayMetrics().heightPixels / 3;

        bubble.setOnTouchListener(new BubbleTouch());
        wm.addView(bubble, bubbleLp);
    }

    private class BubbleTouch implements View.OnTouchListener {
        private int startX, startY;
        private float downX, downY;
        private boolean moved, longFired;

        private final Runnable longPress = () -> {
            longFired = true;
            clearOverlays();
            bubble.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        };

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startX = bubbleLp.x;
                    startY = bubbleLp.y;
                    downX = e.getRawX();
                    downY = e.getRawY();
                    moved = false;
                    longFired = false;
                    main.postDelayed(longPress, 550);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - downX;
                    float dy = e.getRawY() - downY;
                    if (!moved && (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8))) {
                        moved = true;
                        main.removeCallbacks(longPress);
                    }
                    if (moved) {
                        bubbleLp.x = Math.max(0, startX + (int) dx);
                        bubbleLp.y = Math.max(0, startY + (int) dy);
                        wm.updateViewLayout(bubble, bubbleLp);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    main.removeCallbacks(longPress);
                    if (moved) {
                        // Прилипает к левому краю
                        bubbleLp.x = 0;
                        wm.updateViewLayout(bubble, bubbleLp);
                    } else if (!longFired && e.getActionMasked() == MotionEvent.ACTION_UP) {
                        solve();
                    }
                    return true;
            }
            return false;
        }
    }

    private void setBusy(boolean b) {
        busy = b;
        if (bubble == null) return;
        bubble.setText(b ? "…" : "?");
        bubbleBg.setColor(b ? 0xFFF59E0B : 0xFF2563EB);
    }

    // ---------------------------------------------------------------- solving

    private void solve() {
        if (busy) return;
        clearOverlays();

        SharedPreferences p = Prefs.get(this);
        String key = p.getString(Prefs.KEY, "").trim();
        if (key.isEmpty()) {
            showBanner("Укажи ключ Gemini в приложении Test Solver", true);
            return;
        }
        String mode = p.getString(Prefs.MODE, "auto");
        setBusy(true);

        List<Item> items = "shot".equals(mode) ? new ArrayList<>() : collectItems();
        int chars = 0;
        for (Item it : items) chars += it.text.length();

        boolean wantShot = "shot".equals(mode) || ("auto".equals(mode) && chars < 25);
        if (wantShot) {
            if (Build.VERSION.SDK_INT >= 30) {
                solveScreenshot(p, key);
            } else {
                fail("На экране нет текста, а режим скриншота работает только на Android 11+");
            }
            return;
        }
        solveText(p, key, items);
    }

    private void solveText(SharedPreferences p, String key, List<Item> items) {
        final String model = p.getString(Prefs.MODEL, Prefs.DEFAULT_MODEL);
        final boolean quick = p.getBoolean(Prefs.QUICK, true);
        StringBuilder sb = new StringBuilder("Элементы экрана:\n");
        for (Item it : items) {
            sb.append(it.id);
            if (it.option) sb.append(" [вариант]");
            sb.append(": ").append(it.text).append('\n');
        }
        final String prompt = sb.toString();
        new Thread(() -> {
            try {
                String res = GeminiClient.ask(key, model, quick, SYS_TEXT, prompt, null);
                main.post(() -> showResult(res, items, 0, 0));
            } catch (Exception e) {
                main.post(() -> fail(e.getMessage()));
            }
        }).start();
    }

    @TargetApi(30)
    private void solveScreenshot(SharedPreferences p, String key) {
        final String model = p.getString(Prefs.MODEL, Prefs.DEFAULT_MODEL);
        final boolean quick = p.getBoolean(Prefs.QUICK, true);
        bubble.setVisibility(View.INVISIBLE);
        main.postDelayed(() -> takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(),
                new TakeScreenshotCallback() {
                    @Override
                    public void onSuccess(ScreenshotResult result) {
                        bubble.setVisibility(View.VISIBLE);
                        HardwareBuffer hb = result.getHardwareBuffer();
                        Bitmap hw = Bitmap.wrapHardwareBuffer(hb, result.getColorSpace());
                        if (hw == null) {
                            hb.close();
                            fail("Не удалось прочитать скриншот");
                            return;
                        }
                        Bitmap sw = hw.copy(Bitmap.Config.ARGB_8888, false);
                        hb.close();
                        final int w = sw.getWidth();
                        final int h = sw.getHeight();
                        new Thread(() -> {
                            try {
                                String b64 = encode(sw);
                                String res = GeminiClient.ask(key, model, quick, SYS_SHOT,
                                        "Реши тест на этом скриншоте.", b64);
                                main.post(() -> showResult(res, null, w, h));
                            } catch (Exception e) {
                                main.post(() -> fail(e.getMessage()));
                            }
                        }).start();
                    }

                    @Override
                    public void onFailure(int errorCode) {
                        bubble.setVisibility(View.VISIBLE);
                        fail("Скриншот запрещён этим приложением или системой (код " + errorCode + ")");
                    }
                }), 180);
    }

    private static String encode(Bitmap src) {
        int w = src.getWidth(), h = src.getHeight();
        float scale = Math.min(1f, 1400f / Math.max(w, h));
        Bitmap b = scale < 1f
                ? Bitmap.createScaledBitmap(src, Math.round(w * scale), Math.round(h * scale), true)
                : src;
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 82, bo);
        return Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
    }

    // ---------------------------------------------------------------- screen text

    private List<Item> collectItems() {
        List<Item> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<AccessibilityNodeInfo> roots = new ArrayList<>();
        String self = getPackageName();

        try {
            for (AccessibilityWindowInfo w : getWindows()) {
                if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo r = w.getRoot();
                if (r != null && !self.contentEquals(String.valueOf(r.getPackageName()))) roots.add(r);
            }
        } catch (Exception ignored) {
        }
        if (roots.isEmpty()) {
            AccessibilityNodeInfo r = getRootInActiveWindow();
            if (r != null) roots.add(r);
        }
        for (AccessibilityNodeInfo r : roots) walk(r, out, seen, 0, false);

        Collections.sort(out, (a, b) -> a.rect.top != b.rect.top
                ? Integer.compare(a.rect.top, b.rect.top)
                : Integer.compare(a.rect.left, b.rect.left));
        for (int i = 0; i < out.size(); i++) out.get(i).id = i;
        return out;
    }

    private void walk(AccessibilityNodeInfo n, List<Item> out, Set<String> seen, int depth,
                      boolean parentCheckable) {
        if (n == null || depth > 80 || out.size() >= MAX_ITEMS) return;
        boolean checkable = n.isCheckable();
        CharSequence t = n.getText();
        if (t == null || t.toString().trim().isEmpty()) t = n.getContentDescription();
        if (t != null && n.isVisibleToUser()) {
            String s = t.toString().replaceAll("\\s+", " ").trim();
            if (!s.isEmpty()) {
                Rect r = new Rect();
                n.getBoundsInScreen(r);
                if (r.width() > 0 && r.height() > 0) {
                    if (s.length() > 500) s = s.substring(0, 500) + "…";
                    if (seen.add(s + "|" + r.toShortString())) {
                        Item it = new Item();
                        it.text = s;
                        it.rect = r;
                        it.option = checkable || parentCheckable;
                        out.add(it);
                    }
                }
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            walk(n.getChild(i), out, seen, depth + 1, checkable);
        }
    }

    // ---------------------------------------------------------------- results

    private void showResult(String raw, List<Item> items, int shotW, int shotH) {
        setBusy(false);
        SharedPreferences p = Prefs.get(this);
        try {
            JSONObject o = GeminiClient.extractJson(raw);
            JSONArray arr = o.optJSONArray("items");
            List<Rect> rects = new ArrayList<>();
            StringBuilder text = new StringBuilder();
            int pad = dp(5);

            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject it = arr.getJSONObject(i);
                    String answer = it.optString("answer", "").trim();
                    int conf = it.optInt("confidence", -1);
                    if (text.length() > 0) text.append('\n');
                    text.append("✓ ").append(answer.isEmpty() ? "?" : answer);
                    if (conf >= 0) text.append("  · ").append(conf).append('%');

                    JSONArray ids = it.optJSONArray("ids");
                    if (ids != null && items != null) {
                        for (int k = 0; k < ids.length(); k++) {
                            int id = ids.optInt(k, -1);
                            if (id >= 0 && id < items.size()) {
                                Rect r = new Rect(items.get(id).rect);
                                r.inset(-pad, -pad);
                                rects.add(r);
                            }
                        }
                    }
                    JSONArray boxes = it.optJSONArray("boxes");
                    if (boxes != null && shotW > 0) {
                        for (int k = 0; k < boxes.length(); k++) {
                            JSONArray b = boxes.optJSONArray(k);
                            if (b == null || b.length() < 4) continue;
                            int top = (int) (b.optDouble(0) / 1000.0 * shotH);
                            int left = (int) (b.optDouble(1) / 1000.0 * shotW);
                            int bottom = (int) (b.optDouble(2) / 1000.0 * shotH);
                            int right = (int) (b.optDouble(3) / 1000.0 * shotW);
                            if (right > left && bottom > top) {
                                Rect r = new Rect(left, top, right, bottom);
                                r.inset(-pad, -pad);
                                rects.add(r);
                            }
                        }
                    }
                }
            }
            if (text.length() == 0) {
                String note = o.optString("note", "").trim();
                text.append(note.isEmpty() ? "Вопрос на экране не найден" : note);
            }

            boolean showHl = p.getBoolean(Prefs.HIGHLIGHT, true) && !rects.isEmpty();
            if (showHl) showHighlights(rects);
            if (p.getBoolean(Prefs.BANNER, true) || !showHl) showBanner(text.toString(), false);
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    private void fail(String msg) {
        setBusy(false);
        showBanner("Ошибка: " + (msg == null ? "неизвестно" : msg), true);
    }

    // ---------------------------------------------------------------- overlays

    private void showHighlights(List<Rect> rects) {
        if (highlight == null) highlight = new HighlightView(this);
        highlight.setRects(rects);
        if (!highlight.isAttachedToWindow()) {
            WindowManager.LayoutParams lp = overlayParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            wm.addView(highlight, lp);
        }
    }

    private void showBanner(String text, boolean error) {
        if (banner != null && banner.isAttachedToWindow()) wm.removeView(banner);
        banner = new TextView(this);
        banner.setText(text);
        banner.setTextColor(Color.WHITE);
        banner.setTextSize(15);
        banner.setMaxLines(10);
        banner.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(error ? 0xEEB91C1C : 0xEE111827);
        bg.setStroke(dp(1), error ? 0x66FFFFFF : 0x8822C55E);
        banner.setBackground(bg);
        banner.setOnClickListener(v -> clearOverlays());

        int screenW = getResources().getDisplayMetrics().widthPixels;
        boolean bottom = Prefs.get(this).getBoolean(Prefs.BOTTOM, false);
        WindowManager.LayoutParams lp = overlayParams(
                screenW - dp(24),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        lp.gravity = (bottom ? Gravity.BOTTOM : Gravity.TOP) | Gravity.CENTER_HORIZONTAL;
        lp.y = bottom ? dp(64) : dp(40);
        wm.addView(banner, lp);
    }

    private void clearOverlays() {
        if (highlight != null && highlight.isAttachedToWindow()) wm.removeView(highlight);
        if (banner != null && banner.isAttachedToWindow()) wm.removeView(banner);
    }

    /** Прозрачный слой, который рисует зелёные рамки вокруг правильных вариантов. */
    private static class HighlightView extends View {
        private final List<Rect> rects = new ArrayList<>();
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] loc = new int[2];
        private final float radius;

        HighlightView(Context c) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(3 * d);
            stroke.setColor(0xFF22C55E);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(0x2622C55E);
            radius = 10 * d;
        }

        void setRects(List<Rect> r) {
            rects.clear();
            rects.addAll(r);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            getLocationOnScreen(loc);
            for (Rect r : rects) {
                RectF f = new RectF(r.left - loc[0], r.top - loc[1], r.right - loc[0], r.bottom - loc[1]);
                canvas.drawRoundRect(f, radius, radius, fill);
                canvas.drawRoundRect(f, radius, radius, stroke);
            }
        }
    }
}
