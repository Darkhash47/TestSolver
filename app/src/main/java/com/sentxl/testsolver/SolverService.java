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

    private static final int MAX_ITEMS = 250;

    private static final String TASK_TYPES =
            "Типы заданий:\n"
                    + "- single: один правильный вариант. Обычно правильный ответ ровно ОДИН, не выбирай несколько без причины.\n"
                    + "- multi: несколько правильных (чекбоксы или в вопросе прямо сказано выбрать несколько).\n"
                    + "- match: сопоставление (match, соедини, перетащи, drag and drop): слева понятия, справа "
                    + "ответы или определения. Найди пару для КАЖДОГО левого элемента.\n"
                    + "- order: расставить элементы в правильном порядке.\n"
                    + "- text: открытый вопрос, поле ввода или выпадающий список. Просто напиши ответ.\n"
                    + "Правила: отвечай на языке задания, кратко, без пояснений. Элементы интерфейса (меню, кнопки, "
                    + "время, навигацию) пропускай. Если на экране несколько заданий, реши все.\n";

    private static final String SYS_TEXT =
            "Ты решаешь тесты. Дан список текстовых элементов с экрана телефона в формате `id: текст`. "
                    + "Пометка [вариант] значит, что рядом есть переключатель или чекбокс.\n"
                    + TASK_TYPES
                    + "Как отвечать:\n"
                    + "- single/multi: ids = номера элементов с текстом правильных вариантов (не вопроса).\n"
                    + "- match: pairs = [[id левого, id правого], ...]. В answer пары коротко: «TCP → Transport; IP → Network».\n"
                    + "- order: order = id элементов в правильном порядке.\n"
                    + "- text: ids пустой, ответ в answer.\n"
                    + "Верни только JSON: {\"items\":[{\"type\":\"single\",\"answer\":\"б) Ньютон\",\"ids\":[3],"
                    + "\"pairs\":[],\"order\":[],\"confidence\":90}],\"note\":\"\"}. Если заданий нет, items пустой, "
                    + "а в note 3-5 слов почему.";

    private static final String SYS_SHOT =
            "Ты решаешь тесты по скриншоту экрана телефона. Рамка (box) это [ymin, xmin, ymax, xmax] "
                    + "в координатах 0-1000 относительно скриншота, вокруг текста элемента.\n"
                    + TASK_TYPES
                    + "Как отвечать:\n"
                    + "- single/multi: boxes = рамки правильных вариантов.\n"
                    + "- match: pairs = [[рамка левого, рамка правого], ...]. В answer пары коротко.\n"
                    + "- order: order = рамки элементов в правильном порядке.\n"
                    + "- text: boxes пустой, ответ в answer.\n"
                    + "Верни только JSON: {\"items\":[{\"type\":\"single\",\"answer\":\"б) Ньютон\","
                    + "\"boxes\":[[500,100,540,900]],\"pairs\":[],\"order\":[],\"confidence\":90}],\"note\":\"\"}. "
                    + "Если заданий нет, items пустой, а в note 3-5 слов почему.";

    /** Цвета пар для сопоставления. */
    private static final int[] PAIR_COLORS = {0xFF3B82F6, 0xFFF59E0B, 0xFFEC4899, 0xFF8B5CF6,
            0xFF14B8A6, 0xFFEF4444, 0xFF84CC16, 0xFF06B6D4};
    private static final int GREEN = 0xFF22C55E;

    /** Одна подсветка на экране. text нужен, чтобы найти элемент снова после прокрутки. */
    private static class Mark {
        Rect rect;
        int color;
        String label;
        String text;
    }

    private final List<Mark> marks = new ArrayList<>();
    private boolean marksFromShot = false;
    private boolean lastSolveSucceeded = false;
    private int pendingEvents = 0;

    /** Кэш ответов: тот же экран (например, пересдача теста) отвечается мгновенно. */
    private final java.util.LinkedHashMap<String, String> cache =
            new java.util.LinkedHashMap<String, String>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, String> e) {
                    return size() > 60;
                }
            };

    private static class Item {
        int id;
        String text;
        Rect rect;
        boolean option;
    }

    /** Переключатель или чекбокс на экране (часто без своего текста, подпись лежит рядом). */
    private static class Check {
        Rect rect;
        int kind; // 1 = radio (один ответ), 2 = checkbox (несколько), 0 = неизвестно
    }

    private final List<Check> checks = new ArrayList<>();
    /** 1 = на экране только radio, 2 = есть чекбоксы, 0 = непонятно. */
    private int answerType = 0;

    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;

    private TextView bubble;
    private WindowManager.LayoutParams bubbleLp;
    private GradientDrawable bubbleBg;

    private HighlightView highlight;
    private TextView banner;

    private boolean busy = false;
    private long startedAt = 0;

    private TextView trash;

    /** Прозрачность и другие настройки применяются сразу, без перезапуска службы. */
    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener = (sp, k) -> {
        if (Prefs.LANG.equals(k)) I18n.init(this);
        if (Prefs.OPACITY.equals(k) && bubble != null) {
            main.post(() -> bubble.setAlpha(Math.max(15, Math.min(100, sp.getInt(Prefs.OPACITY, 75))) / 100f));
        }
    };
    private boolean bubbleHidden = false;

    private static final String ACTION_SHOW = "com.sentxl.testsolver.SHOW_BUBBLE";
    private static final String CHANNEL = "bubble";
    private static final int NOTIF_ID = 7;
    private static SolverService instance;

    private final android.content.BroadcastReceiver showReceiver = new android.content.BroadcastReceiver() {
        @Override
        public void onReceive(Context c, android.content.Intent i) {
            showBubble();
        }
    };

    /** Для кнопок в приложении: показать или скрыть плавающую кнопку. */
    public static boolean setBubbleVisibleFromApp(boolean visible) {
        SolverService s = instance;
        if (s == null) return false;
        s.main.post(() -> {
            if (visible) s.showBubble();
            else s.hideBubble();
        });
        return true;
    }

    public static boolean isRunning() {
        return instance != null;
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        I18n.init(this);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        instance = this;
        android.content.IntentFilter f = new android.content.IntentFilter(ACTION_SHOW);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(showReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(showReceiver, f);
        }
        createBubble();
        Prefs.get(this).registerOnSharedPreferenceChangeListener(prefListener);
        GeminiClient.warmUp(Prefs.get(this).getString(Prefs.KEY, ""));
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Следим за экраном только пока показан ответ: убираем старые подсказки, когда вопрос сменился.
        if (event == null || (marks.isEmpty() && !isBannerShown())) return;
        CharSequence pkg = event.getPackageName();
        if (pkg != null && getPackageName().contentEquals(pkg)) return;
        pendingEvents |= event.getEventType();
        main.removeCallbacks(recheck);
        main.postDelayed(recheck, 350);
    }

    private boolean isBannerShown() {
        return banner != null && banner.isAttachedToWindow();
    }

    private final Runnable recheck = this::recheckScreen;

    /**
     * Экран изменился. Ищем подсвеченные варианты заново: если они на месте, двигаем рамки
     * (прокрутка), если исчезли, значит вопрос сменился: убираем подсказки.
     */
    private void recheckScreen() {
        int ev = pendingEvents;
        pendingEvents = 0;
        if (busy || (marks.isEmpty() && !isBannerShown())) return;

        boolean changed;
        if (marksFromShot || marks.isEmpty()) {
            // По скриншоту элементы не отследить: убираем при прокрутке или смене окна.
            changed = (ev & (AccessibilityEvent.TYPE_VIEW_SCROLLED | AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)) != 0;
            if (!changed && marks.isEmpty() && lastQuestionKey != null
                    && (ev & AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) != 0) {
                changed = !lastQuestionKey.equals(screenKey(collectItemsKeepType()));
            }
        } else {
            List<Item> now = collectItemsKeepType();
            boolean scrolled = (ev & AccessibilityEvent.TYPE_VIEW_SCROLLED) != 0;
            // Без прокрутки: если тексты на экране стали другими, это новый вопрос
            // (так ловим и вопросы с одинаковыми вариантами, например «Да/Нет»).
            changed = !scrolled && lastQuestionKey != null && !lastQuestionKey.equals(screenKey(now));
            if (!changed) {
                int pad = dp(5);
                List<Mark> lost = new ArrayList<>();
                for (Mark m : marks) {
                    Item best = null;
                    int bestD = Integer.MAX_VALUE;
                    for (Item it : now) {
                        if (!it.text.equals(m.text)) continue;
                        int d = Math.abs(it.rect.centerY() - m.rect.centerY())
                                + Math.abs(it.rect.centerX() - m.rect.centerX());
                        if (d < bestD) {
                            bestD = d;
                            best = it;
                        }
                    }
                    if (best == null) {
                        lost.add(m);
                    } else {
                        Rect r = new Rect(best.rect);
                        r.inset(-pad, -pad);
                        m.rect = r;
                    }
                }
                if (scrolled) {
                    marks.removeAll(lost);           // ушли за край экрана
                    lastQuestionKey = screenKey(now);
                    changed = marks.isEmpty();
                } else {
                    changed = !lost.isEmpty();
                }
                if (!changed && highlight != null) highlight.invalidate();
            }
        }
        if (changed) {
            clearOverlays();
            if (lastSolveSucceeded && Prefs.get(this).getBoolean(Prefs.AUTO_NEXT, false)) {
                lastSolveSucceeded = false;
                main.postDelayed(() -> solve(false), 700);
            }
        }
    }

    private String lastQuestionKey = null;

    /** Отпечаток экрана: по нему видно, сменился ли вопрос. */
    private static String screenKey(List<Item> items) {
        StringBuilder sb = new StringBuilder();
        // Только длинные тексты (вопрос и варианты) без цифр: таймер на странице не должен считаться сменой вопроса.
        for (Item it : items) {
            if (it.text.length() >= 15) sb.append(it.text.replaceAll("[0-9]", "")).append('\n');
        }
        return String.valueOf(sb.toString().hashCode());
    }

    private List<Item> collectItemsKeepType() {
        int t = answerType;
        List<Item> r = collectItems();
        answerType = t;
        return r;
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        instance = null;
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(prefListener);
        try {
            unregisterReceiver(showReceiver);
        } catch (Exception ignored) {
        }
        cancelNotification();
        clearOverlays();
        removeTrash();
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
            bubble.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            solve(true);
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
                    GeminiClient.warmUp(Prefs.get(SolverService.this).getString(Prefs.KEY, ""));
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
                        showTrash();
                        setTrashActive(overTrash(e.getRawX(), e.getRawY()));
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    main.removeCallbacks(longPress);
                    if (moved) {
                        boolean drop = overTrash(e.getRawX(), e.getRawY());
                        removeTrash();
                        // Прилипает к левому краю
                        bubbleLp.x = 0;
                        if (drop) {
                            bubbleLp.y = startY;
                            wm.updateViewLayout(bubble, bubbleLp);
                            main.post(SolverService.this::hideBubble);
                        } else {
                            wm.updateViewLayout(bubble, bubbleLp);
                        }
                    } else if (!longFired && e.getActionMasked() == MotionEvent.ACTION_UP) {
                        solve(false);
                    }
                    return true;
            }
            return false;
        }
    }

    // ---------------------------------------------------------------- hide / show

    private static final int TRASH_DP = 76;     // размер окна с крестиком
    private static final int TRASH_BOTTOM_DP = 64;

    private void showTrash() {
        if (trash != null && trash.isAttachedToWindow()) return;
        trash = new TextView(this);
        trash.setText("✕");
        trash.setTextColor(Color.WHITE);
        trash.setTextSize(22);
        trash.setGravity(Gravity.CENTER);
        setTrashActive(false);
        int size = dp(TRASH_DP);
        WindowManager.LayoutParams lp = overlayParams(size, size,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.y = dp(TRASH_BOTTOM_DP);
        wm.addView(trash, lp);
    }

    /**
     * Круг рисуется внутри окна с отступом, а при наведении отступ уменьшается:
     * круг «растёт», но не выходит за края окна и не обрезается.
     */
    private void setTrashActive(boolean active) {
        if (trash == null) return;
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(active ? 0xEEDC2626 : 0xCC1F2937);
        bg.setStroke(dp(2), 0x88FFFFFF);
        int inset = active ? dp(2) : dp(8);
        trash.setBackground(new android.graphics.drawable.InsetDrawable(bg, inset));
    }

    private boolean overTrash(float rawX, float rawY) {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        float cx = dm.widthPixels / 2f;
        float cy = dm.heightPixels - dp(TRASH_BOTTOM_DP) - dp(TRASH_DP) / 2f;
        float dx = rawX - cx, dy = rawY - cy;
        return Math.sqrt(dx * dx + dy * dy) < dp(80);
    }

    private void removeTrash() {
        if (trash != null && trash.isAttachedToWindow()) wm.removeView(trash);
        trash = null;
    }

    private void hideBubble() {
        if (bubble == null || bubbleHidden) return;
        clearOverlays();
        if (bubble.isAttachedToWindow()) wm.removeView(bubble);
        bubbleHidden = true;
        postShowNotification();
    }

    private void showBubble() {
        if (bubble == null) return;
        if (!bubble.isAttachedToWindow()) wm.addView(bubble, bubbleLp);
        bubbleHidden = false;
        cancelNotification();
    }

    private void postShowNotification() {
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            nm.createNotificationChannel(new android.app.NotificationChannel(
                    CHANNEL, I18n.t("notif_channel"), android.app.NotificationManager.IMPORTANCE_LOW));
            android.content.Intent i = new android.content.Intent(ACTION_SHOW).setPackage(getPackageName());
            android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(this, 0, i,
                    android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
            android.app.Notification n = new android.app.Notification.Builder(this, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notif)
                    .setContentTitle(I18n.t("notif_title"))
                    .setContentText(I18n.t("notif_text"))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(NOTIF_ID, n);
        } catch (Exception ignored) {
            // Нет разрешения на уведомления: кнопку можно вернуть из приложения.
        }
    }

    private void cancelNotification() {
        try {
            ((android.app.NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NOTIF_ID);
        } catch (Exception ignored) {
        }
    }

    private void setBusy(boolean b) {
        busy = b;
        if (bubble == null) return;
        bubble.setText(b ? (accurateRun ? "!" : "…") : "?");
        bubbleBg.setColor(b ? 0xFFF59E0B : 0xFF2563EB);
    }

    // ---------------------------------------------------------------- solving

    private boolean accurateRun = false;

    /** accurate = долгое нажатие: модель Flash с размышлениями, медленнее, но точнее. */
    private void solve(boolean accurate) {
        if (busy) return;
        clearOverlays();
        accurateRun = accurate;

        SharedPreferences p = Prefs.get(this);
        String key = p.getString(Prefs.KEY, "").trim();
        if (key.isEmpty()) {
            showBanner(I18n.t("need_key"), true);
            return;
        }
        String mode = p.getString(Prefs.MODE, "auto");
        setBusy(true);
        startedAt = System.currentTimeMillis();

        List<Item> items = "shot".equals(mode) ? new ArrayList<>() : collectItems();
        int chars = 0;
        for (Item it : items) chars += it.text.length();

        boolean wantShot = "shot".equals(mode) || ("auto".equals(mode) && chars < 25);
        if (wantShot) {
            if (Build.VERSION.SDK_INT >= 30) {
                solveScreenshot(p, key);
            } else {
                fail(I18n.t("no_text_shot"));
            }
            return;
        }
        solveText(p, key, items);
    }

    private void solveText(SharedPreferences p, String key, List<Item> items) {
        final String model = accurateRun ? Prefs.ACCURATE_MODEL : p.getString(Prefs.MODEL, Prefs.DEFAULT_MODEL);
        final boolean quick = !accurateRun && p.getBoolean(Prefs.QUICK, true);
        lastQuestionKey = screenKey(items);
        StringBuilder sb = new StringBuilder();
        if (answerType == 1) sb.append("Тип ответа: переключатели (radio), правильный ответ ровно ОДИН.\n");
        else if (answerType == 2) sb.append("Тип ответа: чекбоксы, правильных может быть несколько.\n");
        else sb.append("Если в вопросе не сказано выбрать несколько, выбери ровно один вариант.\n");
        sb.append("Элементы экрана:\n");
        for (Item it : items) {
            sb.append(it.id);
            if (it.option) sb.append(" [вариант]");
            sb.append(": ").append(it.text).append('\n');
        }
        final String prompt = sb.toString();
        final String cacheKey = (accurateRun ? "A|" : "F|") + prompt;
        final String cached = cache.get(cacheKey);
        if (cached != null) {
            showResult(cached, items, 0, 0, true);
            return;
        }
        new Thread(() -> {
            try {
                String res = GeminiClient.ask(key, model, quick, SYS_TEXT, prompt, null);
                main.post(() -> {
                    cache.put(cacheKey, res);
                    showResult(res, items, 0, 0, false);
                });
            } catch (Exception e) {
                main.post(() -> fail(e.getMessage()));
            }
        }).start();
    }

    @TargetApi(30)
    private void solveScreenshot(SharedPreferences p, String key) {
        final String model = accurateRun ? Prefs.ACCURATE_MODEL : p.getString(Prefs.MODEL, Prefs.DEFAULT_MODEL);
        final boolean quick = !accurateRun && p.getBoolean(Prefs.QUICK, true);
        lastQuestionKey = null;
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
                            fail(I18n.t("shot_read_fail"));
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
                                main.post(() -> showResult(res, null, w, h, false));
                            } catch (Exception e) {
                                main.post(() -> fail(e.getMessage()));
                            }
                        }).start();
                    }

                    @Override
                    public void onFailure(int errorCode) {
                        bubble.setVisibility(View.VISIBLE);
                        fail(I18n.f("shot_blocked", errorCode));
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
        checks.clear();
        for (AccessibilityNodeInfo r : roots) walk(r, out, seen, 0, false);

        // Подписи вариантов часто лежат рядом с кружком, а не внутри него: связываем по строке.
        boolean radio = false, box = false;
        for (Check c : checks) {
            if (c.kind == 1) radio = true;
            if (c.kind == 2) box = true;
            int cy = c.rect.centerY();
            for (Item it : out) {
                if (cy >= it.rect.top && cy <= it.rect.bottom && it.rect.height() < dp(160)) it.option = true;
            }
        }
        answerType = box ? 2 : radio ? 1 : 0;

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
        if (checkable && n.isVisibleToUser()) {
            Check c = new Check();
            c.rect = new Rect();
            n.getBoundsInScreen(c.rect);
            String cls = String.valueOf(n.getClassName());
            c.kind = cls.contains("Radio") ? 1
                    : (cls.contains("CheckBox") || cls.contains("Switch") || cls.contains("Toggle")) ? 2 : 0;
            if (c.rect.width() > 0 && c.rect.height() > 0) checks.add(c);
        }
        CharSequence t = n.getText();
        if (t == null || t.toString().trim().isEmpty()) t = n.getContentDescription();
        if (t != null && n.isVisibleToUser()) {
            String s = t.toString().replaceAll("\\s+", " ").trim();
            if (!s.isEmpty()) {
                Rect r = new Rect();
                n.getBoundsInScreen(r);
                if (r.width() > 0 && r.height() > 0) {
                    if (s.length() > 250) s = s.substring(0, 250) + "…";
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

    private Rect rectFromBox(JSONArray b, int w, int h) {
        if (b == null || b.length() < 4) return null;
        int top = (int) (b.optDouble(0) / 1000.0 * h);
        int left = (int) (b.optDouble(1) / 1000.0 * w);
        int bottom = (int) (b.optDouble(2) / 1000.0 * h);
        int right = (int) (b.optDouble(3) / 1000.0 * w);
        if (right <= left || bottom <= top) return null;
        Rect r = new Rect(left, top, right, bottom);
        r.inset(-dp(5), -dp(5));
        return r;
    }

    /** Добавляет подсветку элемента: по id (текстовый режим) или по рамке (скриншот). */
    private void addMark(Object ref, List<Item> items, int w, int h, int color, String label) {
        Mark m = new Mark();
        m.color = color;
        m.label = label;
        if (ref instanceof JSONArray) {
            m.rect = rectFromBox((JSONArray) ref, w, h);
        } else if (items != null && ref instanceof Number) {
            int id = ((Number) ref).intValue();
            if (id < 0 || id >= items.size()) return;
            m.rect = new Rect(items.get(id).rect);
            m.rect.inset(-dp(5), -dp(5));
            m.text = items.get(id).text;
        }
        if (m.rect != null) marks.add(m);
    }

    private void showResult(String raw, List<Item> items, int shotW, int shotH, boolean fromCache) {
        setBusy(false);
        SharedPreferences p = Prefs.get(this);
        try {
            JSONObject o = GeminiClient.extractJson(raw);
            JSONArray arr = o.optJSONArray("items");
            marks.clear();
            marksFromShot = items == null;
            StringBuilder text = new StringBuilder();
            int pairNo = 0;

            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject it = arr.getJSONObject(i);
                    String type = it.optString("type", "single");
                    String answer = it.optString("answer", "").trim();
                    int conf = it.optInt("confidence", -1);
                    if (text.length() > 0) text.append('\n');
                    text.append(type.equals("match") ? "⇄ " : type.equals("order") ? "↕ " : "✓ ")
                            .append(answer.isEmpty() ? "?" : answer);
                    if (conf >= 0) text.append("  · ").append(conf).append('%');

                    // single / multi
                    JSONArray ids = it.optJSONArray(items != null ? "ids" : "boxes");
                    if (ids != null) {
                        int max = ids.length();
                        if (items != null && (answerType == 1 || type.equals("single"))) max = Math.min(max, 1);
                        for (int k = 0; k < max; k++) addMark(ids.opt(k), items, shotW, shotH, GREEN, null);
                    }
                    // match: одна и та же цифра и цвет на обоих элементах пары
                    JSONArray pairs = it.optJSONArray("pairs");
                    if (pairs != null) {
                        for (int k = 0; k < pairs.length(); k++) {
                            JSONArray pr = pairs.optJSONArray(k);
                            if (pr == null || pr.length() < 2) continue;
                            int color = PAIR_COLORS[pairNo % PAIR_COLORS.length];
                            String label = String.valueOf(pairNo + 1);
                            addMark(pr.opt(0), items, shotW, shotH, color, label);
                            addMark(pr.opt(1), items, shotW, shotH, color, label);
                            pairNo++;
                        }
                    }
                    // order: номера по порядку
                    JSONArray order = it.optJSONArray("order");
                    if (order != null) {
                        for (int k = 0; k < order.length(); k++) {
                            addMark(order.opt(k), items, shotW, shotH, 0xFF3B82F6, String.valueOf(k + 1));
                        }
                    }
                }
            }
            if (text.length() == 0) {
                String note = o.optString("note", "").trim();
                text.append(note.isEmpty() ? I18n.t("not_found") : note);
            }
            lastSolveSucceeded = arr != null && arr.length() > 0;

            double sec = (System.currentTimeMillis() - startedAt) / 1000.0;
            text.append('\n').append(fromCache ? I18n.t("from_cache") : I18n.f("sec", sec));
            if (accurateRun) text.append(I18n.t("accurate_tag"));
            if (!fromCache && lastSolveSucceeded) {
                p.edit().putInt(Prefs.STAT_COUNT, p.getInt(Prefs.STAT_COUNT, 0) + 1)
                        .putLong(Prefs.STAT_MS, p.getLong(Prefs.STAT_MS, 0) + (long) (sec * 1000)).apply();
            }

            boolean showHl = p.getBoolean(Prefs.HIGHLIGHT, true) && !marks.isEmpty();
            if (showHl) showHighlights();
            else marks.clear();
            if (p.getBoolean(Prefs.BANNER, true) || !showHl) showBanner(text.toString(), false);
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    private void fail(String msg) {
        setBusy(false);
        lastSolveSucceeded = false;
        showBanner(I18n.t("error") + (msg == null ? I18n.t("unknown") : msg), true);
    }

    // ---------------------------------------------------------------- overlays

    private void showHighlights() {
        if (highlight == null) highlight = new HighlightView(this, marks);
        highlight.invalidate();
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
        banner.setText(text + "\n" + I18n.t("tap_close"));
        banner.setTextColor(Color.WHITE);
        banner.setTextSize(14);
        banner.setMaxLines(12);
        banner.setLineSpacing(0, 1.1f);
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

        // Ошибки и «вопрос не найден» сами исчезают через 6 секунд.
        if (error || marks.isEmpty()) {
            final TextView mine = banner;
            main.postDelayed(() -> {
                if (banner == mine && mine.isAttachedToWindow() && marks.isEmpty()) wm.removeView(mine);
            }, error ? 6000 : 12000);
        }
    }

    private void clearOverlays() {
        marks.clear();
        main.removeCallbacks(recheck);
        if (highlight != null && highlight.isAttachedToWindow()) wm.removeView(highlight);
        if (banner != null && banner.isAttachedToWindow()) wm.removeView(banner);
    }

    /** Прозрачный слой: рамки вокруг правильных вариантов и цифры для пар и порядка. */
    private static class HighlightView extends View {
        private final List<Mark> marks;
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] loc = new int[2];
        private final float d;

        HighlightView(Context c, List<Mark> marks) {
            super(c);
            this.marks = marks;
            d = c.getResources().getDisplayMetrics().density;
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(3 * d);
            fill.setStyle(Paint.Style.FILL);
            label.setColor(Color.WHITE);
            label.setTextSize(13 * d);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            getLocationOnScreen(loc);
            float radius = 10 * d;
            for (Mark m : marks) {
                RectF f = new RectF(m.rect.left - loc[0], m.rect.top - loc[1],
                        m.rect.right - loc[0], m.rect.bottom - loc[1]);
                fill.setColor((m.color & 0x00FFFFFF) | 0x26000000);
                stroke.setColor(m.color);
                canvas.drawRoundRect(f, radius, radius, fill);
                canvas.drawRoundRect(f, radius, radius, stroke);
                if (m.label != null) {
                    float r = 12 * d;
                    float cx = f.right - r - 4 * d, cy = f.centerY();
                    badge.setColor(m.color);
                    canvas.drawCircle(cx, cy, r, badge);
                    canvas.drawText(m.label, cx, cy + 4.5f * d, label);
                }
            }
        }
    }
}
