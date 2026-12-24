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
                    + "- single: один правильный вариант (в том числе Верно/Неверно). Обычно ответ ровно ОДИН.\n"
                    + "- multi: несколько правильных (чекбоксы или прямо сказано выбрать несколько).\n"
                    + "- fill: вписать ответ в поле или в пропуски в тексте (одно или несколько полей).\n"
                    + "- dropdown: выбрать ответ в выпадающем списке (в том числе несколько списков в тексте).\n"
                    + "- match: сопоставление (соедини, перетащи, drag and drop): пара для КАЖДОГО элемента.\n"
                    + "- order: расставить элементы в правильном порядке.\n"
                    + "- matrix: таблица, в каждой строке выбрать ответ в колонке.\n"
                    + "- hotspot: нажать на нужное место картинки.\n"
                    + "- essay: развёрнутый ответ 3-6 предложений.\n"
                    + "- text: ответ некуда вписать, просто напиши его.\n"
                    + "Правила: отвечай на языке задания. В полях ввода пиши только сам ответ в точном формате: "
                    + "число без лишних слов, единицы только если они нужны, без точки в конце, регистр как в задании. "
                    + "Если в задаче есть вычисления, посчитай внимательно. Элементы интерфейса (меню, кнопки, время) "
                    + "пропускай. Если на экране несколько заданий, реши все.\n";

    private static final String SYS_TEXT =
            "Ты решаешь тесты. Дан список элементов с экрана телефона в формате `id [тип]: текст`. "
                    + "Типы: [вариант] = рядом переключатель или чекбокс; [поле ввода] = сюда вписывают ответ; "
                    + "[список] = выпадающий список, в нём показано текущее значение.\n"
                    + TASK_TYPES
                    + "Как отвечать:\n"
                    + "- single/multi/matrix: ids = номера элементов правильных вариантов (не вопроса).\n"
                    + "- fill/essay: fills = [{\"id\": номер [поле ввода], \"text\": \"ответ\"}] для КАЖДОГО поля. "
                    + "Пропуски в тексте идут по порядку полей.\n"
                    + "- dropdown: selects = [{\"id\": номер [список], \"option\": \"точный текст нужного пункта\"}].\n"
                    + "- match: pairs = [[id того, что перетаскивают, id куда], ...]. В answer пары коротко: «TCP → Transport».\n"
                    + "- order: order = id элементов в правильном порядке.\n"
                    + "- text: ответ в answer.\n"
                    + "В answer всегда коротко продублируй ответ текстом.\n"
                    + "Верни только JSON: {\"items\":[{\"type\":\"fill\",\"answer\":\"42\",\"ids\":[],\"fills\":[{\"id\":7,"
                    + "\"text\":\"42\"}],\"selects\":[],\"pairs\":[],\"order\":[],\"confidence\":90}],\"note\":\"\"}. "
                    + "Если заданий нет, items пустой, а в note 3-5 слов почему.";

    private static final String SYS_SHOT =
            "Ты решаешь тесты по скриншоту экрана телефона. Рамка (box) это [ymin, xmin, ymax, xmax] "
                    + "в координатах 0-1000 относительно скриншота, вокруг элемента.\n"
                    + TASK_TYPES
                    + "Как отвечать:\n"
                    + "- single/multi/matrix/hotspot: boxes = рамки правильных вариантов или нужного места.\n"
                    + "- fill/essay: fills = [{\"box\": рамка поля ввода, \"text\": \"ответ\"}] для каждого поля.\n"
                    + "- dropdown: selects = [{\"box\": рамка списка, \"option\": \"текст пункта\"}].\n"
                    + "- match: pairs = [[рамка того, что перетаскивают, рамка куда], ...]. В answer пары коротко.\n"
                    + "- order: order = рамки элементов в правильном порядке.\n"
                    + "- text: ответ в answer.\n"
                    + "В answer всегда коротко продублируй ответ текстом.\n"
                    + "Верни только JSON: {\"items\":[{\"type\":\"single\",\"answer\":\"б) Ньютон\","
                    + "\"boxes\":[[500,100,540,900]],\"fills\":[],\"selects\":[],\"pairs\":[],\"order\":[],"
                    + "\"confidence\":90}],\"note\":\"\"}. Если заданий нет, items пустой, а в note 3-5 слов почему.";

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
        String note;   // ответ, который нужно вписать или выбрать (рисуется прямо на поле)
    }

    /** Действие автозаполнения: вписать, нажать, выбрать в списке или перетащить. */
    private static class Act {
        static final int FILL = 1, TAP = 2, SELECT = 3, DRAG = 4;
        int kind;
        AccessibilityNodeInfo node;
        Rect rect;
        Rect to;
        String text;
    }

    private final List<Act> acts = new ArrayList<>();
    private boolean executing = false;
    private static final int FILL_COLOR = 0xFF2340FF;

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
        int role;                    // 0 текст, 1 поле ввода, 2 выпадающий список
        AccessibilityNodeInfo node;  // для автозаполнения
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
        if (event == null || executing || (marks.isEmpty() && !isBannerShown())) return;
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
        if (busy || executing || (marks.isEmpty() && !isBannerShown())) return;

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
            if (it.role == 1) sb.append(" [поле ввода]");
            else if (it.role == 2) sb.append(" [список]");
            else if (it.option) sb.append(" [вариант]");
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
        String cls = String.valueOf(n.getClassName());
        boolean editable = n.isEditable();
        boolean drop = !editable && (cls.contains("Spinner") || cls.contains("ComboBox"));
        CharSequence t = n.getText();
        if (t == null || t.toString().trim().isEmpty()) t = n.getContentDescription();
        if (n.isVisibleToUser() && (t != null || editable)) {
            String s = t == null ? "" : t.toString().replaceAll("\\s+", " ").trim();
            String hint = "";
            if (editable && n.getHintText() != null) hint = n.getHintText().toString().replaceAll("\\s+", " ").trim();
            if (!s.isEmpty() || editable) {
                Rect r = new Rect();
                n.getBoundsInScreen(r);
                if (r.width() > 0 && r.height() > 0) {
                    if (s.length() > 250) s = s.substring(0, 250) + "…";
                    if (seen.add(s + "|" + r.toShortString())) {
                        Item it = new Item();
                        it.rect = r;
                        it.option = checkable || parentCheckable;
                        it.role = editable ? 1 : drop ? 2 : 0;
                        it.node = n;
                        if (editable) {
                            boolean empty = s.isEmpty() || s.equals(hint);
                            it.text = empty ? (hint.isEmpty() ? "пусто" : "пусто, подсказка: " + hint)
                                    : "сейчас: " + s;
                        } else {
                            it.text = s;
                        }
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
    private Mark addMark(Object ref, List<Item> items, int w, int h, int color, String label) {
        Mark m = new Mark();
        m.color = color;
        m.label = label;
        if (ref instanceof JSONArray) {
            m.rect = rectFromBox((JSONArray) ref, w, h);
        } else if (items != null && ref instanceof Number) {
            int id = ((Number) ref).intValue();
            if (id < 0 || id >= items.size()) return null;
            m.rect = new Rect(items.get(id).rect);
            m.rect.inset(-dp(5), -dp(5));
            m.text = items.get(id).text;
        }
        if (m.rect == null) return null;
        marks.add(m);
        return m;
    }

    private void addAct(int kind, Object ref, List<Item> items, Rect rect, Rect to, String text) {
        Act a = new Act();
        a.kind = kind;
        a.rect = new Rect(rect);
        a.to = to;
        a.text = text;
        if (items != null && ref instanceof Number) {
            int id = ((Number) ref).intValue();
            if (id >= 0 && id < items.size()) a.node = items.get(id).node;
        }
        acts.add(a);
    }

    // ---------------------------------------------------------------- auto fill

    /**
     * Выполняет действия по очереди, с паузами, чтобы страница успевала реагировать.
     * Что именно делать, решают настройки: вписывать ответы, отмечать варианты, перетаскивать пары.
     * Кнопку «Отправить» приложение никогда не нажимает само.
     */
    private void runActions(SharedPreferences p) {
        boolean fill = p.getBoolean(Prefs.AUTO_FILL, true);
        boolean tap = p.getBoolean(Prefs.AUTO_CLICK, false);
        boolean drag = p.getBoolean(Prefs.AUTO_DRAG, false);
        final List<Act> todo = new ArrayList<>();
        for (Act a : acts) {
            if ((a.kind == Act.FILL || a.kind == Act.SELECT) && fill) todo.add(a);
            else if (a.kind == Act.TAP && tap) todo.add(a);
            else if (a.kind == Act.DRAG && drag) todo.add(a);
        }
        if (todo.isEmpty()) return;
        executing = true;
        setBannerTouchable(false);
        runStep(todo, 0);
    }

    private void runStep(List<Act> todo, int i) {
        if (i >= todo.size()) {
            // даём странице обновиться и запоминаем её новое состояние, чтобы не принять его за новый вопрос
            main.postDelayed(() -> {
                if (!marksFromShot) {
                    List<Item> now = collectItemsKeepType();
                    lastQuestionKey = screenKey(now);
                    // текст в полях изменился: привязываем рамки к новому тексту, иначе их примут за «пропавшие»
                    for (Mark m : marks) {
                        if (m.note == null) continue;
                        Item best = null;
                        int bestD = dp(48);
                        for (Item it : now) {
                            int dd = Math.abs(it.rect.centerX() - m.rect.centerX()) + Math.abs(it.rect.centerY() - m.rect.centerY());
                            if (dd < bestD) {
                                bestD = dd;
                                best = it;
                            }
                        }
                        if (best != null) m.text = best.text;
                    }
                }
                setBannerTouchable(true);
                executing = false;
            }, 700);
            return;
        }
        Act a = todo.get(i);
        long next = 350;
        try {
            if (a.kind == Act.FILL) {
                if (!setText(a.node, a.text)) {
                    tapAt(a.rect.centerX(), a.rect.centerY());
                    final String txt = a.text;
                    main.postDelayed(() -> setText(findFocus(AccessibilityNodeInfo.FOCUS_INPUT), txt), 450);
                    next = 800;
                }
            } else if (a.kind == Act.TAP) {
                tapAt(a.rect.centerX(), a.rect.centerY());
            } else if (a.kind == Act.SELECT) {
                tapAt(a.rect.centerX(), a.rect.centerY());
                final String opt = a.text;
                main.postDelayed(() -> pickOption(opt), 750);
                next = 1400;
            } else if (a.kind == Act.DRAG) {
                drag(a.rect.centerX(), a.rect.centerY(), a.to.centerX(), a.to.centerY());
                next = 1500;
            }
        } catch (Exception ignored) {
        }
        main.postDelayed(() -> runStep(todo, i + 1), next);
    }

    private boolean setText(AccessibilityNodeInfo n, String text) {
        if (n == null || text == null) return false;
        try {
            n.refresh();
            if (!n.isEditable()) return false;
            android.os.Bundle b = new android.os.Bundle();
            b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
        } catch (Exception e) {
            return false;
        }
    }

    /** После нажатия на список ищем на экране пункт с нужным текстом и нажимаем его. */
    private void pickOption(String option) {
        if (option == null || option.isEmpty()) return;
        String want = option.trim().toLowerCase(java.util.Locale.ROOT);
        Rect best = null;
        int bestScore = 0;
        try {
            for (AccessibilityWindowInfo w : getWindows()) {
                AccessibilityNodeInfo r = w.getRoot();
                if (r == null || getPackageName().contentEquals(String.valueOf(r.getPackageName()))) continue;
                List<AccessibilityNodeInfo> found = r.findAccessibilityNodeInfosByText(option.trim());
                for (AccessibilityNodeInfo n : found) {
                    if (!n.isVisibleToUser() || n.isEditable()) continue;
                    CharSequence t = n.getText() != null ? n.getText() : n.getContentDescription();
                    if (t == null) continue;
                    String s = t.toString().trim().toLowerCase(java.util.Locale.ROOT);
                    int score = s.equals(want) ? 3 : s.startsWith(want) ? 2 : 1;
                    if (score > bestScore) {
                        Rect rc = new Rect();
                        n.getBoundsInScreen(rc);
                        if (rc.width() > 0 && rc.height() > 0) {
                            best = rc;
                            bestScore = score;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (best != null) tapAt(best.centerX(), best.centerY());
    }

    private void tapAt(int x, int y) {
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(x, y);
        android.accessibilityservice.GestureDescription g = new android.accessibilityservice.GestureDescription.Builder()
                .addStroke(new android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 60))
                .build();
        dispatchGesture(g, null, null);
    }

    /** Перетаскивание: палец зажимает элемент, ждёт, ведёт к цели и отпускает. */
    private void drag(int x1, int y1, int x2, int y2) {
        android.graphics.Path hold = new android.graphics.Path();
        hold.moveTo(x1, y1);
        hold.lineTo(x1 + 1, y1 + 1);
        android.graphics.Path move = new android.graphics.Path();
        move.moveTo(x1 + 1, y1 + 1);
        move.lineTo(x2, y2);
        android.accessibilityservice.GestureDescription.StrokeDescription s1 =
                new android.accessibilityservice.GestureDescription.StrokeDescription(hold, 0, 450, true);
        android.accessibilityservice.GestureDescription.StrokeDescription s2 = s1.continueStroke(move, 0, 700, false);
        dispatchGesture(new android.accessibilityservice.GestureDescription.Builder().addStroke(s1).build(),
                new GestureResultCallback() {
                    @Override
                    public void onCompleted(android.accessibilityservice.GestureDescription d) {
                        dispatchGesture(new android.accessibilityservice.GestureDescription.Builder().addStroke(s2).build(),
                                null, null);
                    }
                }, null);
    }

    /** Пока приложение само нажимает на экран, плашка не должна перехватывать эти нажатия. */
    private void setBannerTouchable(boolean touchable) {
        if (banner == null || !banner.isAttachedToWindow()) return;
        try {
            WindowManager.LayoutParams lp = (WindowManager.LayoutParams) banner.getLayoutParams();
            if (touchable) lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            else lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            wm.updateViewLayout(banner, lp);
        } catch (Exception ignored) {
        }
    }

    private void showResult(String raw, List<Item> items, int shotW, int shotH, boolean fromCache) {
        setBusy(false);
        SharedPreferences p = Prefs.get(this);
        try {
            JSONObject o = GeminiClient.extractJson(raw);
            JSONArray arr = o.optJSONArray("items");
            marks.clear();
            acts.clear();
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
                    text.append(type.equals("match") ? "⇄ " : type.equals("order") ? "↕ "
                            : (type.equals("fill") || type.equals("essay")) ? "✎ " : type.equals("dropdown") ? "▾ " : "✓ ")
                            .append(answer.isEmpty() ? "?" : answer);
                    if (conf >= 0) text.append("  · ").append(conf).append('%');

                    // single / multi
                    JSONArray ids = it.optJSONArray(items != null ? "ids" : "boxes");
                    if (ids != null) {
                        int max = ids.length();
                        if (items != null && (answerType == 1 || type.equals("single"))) max = Math.min(max, 1);
                        if (type.equals("multi") || type.equals("matrix")) max = ids.length();
                        for (int k = 0; k < max; k++) {
                            Mark m = addMark(ids.opt(k), items, shotW, shotH, GREEN, null);
                            if (m != null) addAct(Act.TAP, ids.opt(k), items, m.rect, null, null);
                        }
                    }
                    // fill / essay: вписать ответ в поля
                    JSONArray fills = it.optJSONArray("fills");
                    if (fills != null) {
                        for (int k = 0; k < fills.length(); k++) {
                            JSONObject f = fills.optJSONObject(k);
                            if (f == null) continue;
                            Object ref = items != null ? f.opt("id") : f.optJSONArray("box");
                            String val = f.optString("text", "");
                            Mark m = addMark(ref, items, shotW, shotH, FILL_COLOR, null);
                            if (m != null) {
                                m.note = val;
                                addAct(Act.FILL, ref, items, m.rect, null, val);
                            }
                        }
                    }
                    // dropdown: выбрать пункт в списке
                    JSONArray selects = it.optJSONArray("selects");
                    if (selects != null) {
                        for (int k = 0; k < selects.length(); k++) {
                            JSONObject f = selects.optJSONObject(k);
                            if (f == null) continue;
                            Object ref = items != null ? f.opt("id") : f.optJSONArray("box");
                            String val = f.optString("option", "");
                            Mark m = addMark(ref, items, shotW, shotH, FILL_COLOR, null);
                            if (m != null) {
                                m.note = "▾ " + val;
                                addAct(Act.SELECT, ref, items, m.rect, null, val);
                            }
                        }
                    }
                    // match: одна и та же цифра и цвет на обоих элементах пары
                    JSONArray pairs = it.optJSONArray("pairs");
                    if (pairs != null) {
                        for (int k = 0; k < pairs.length(); k++) {
                            JSONArray pr = pairs.optJSONArray(k);
                            if (pr == null || pr.length() < 2) continue;
                            int color = PAIR_COLORS[pairNo % PAIR_COLORS.length];
                            String label = String.valueOf(pairNo + 1);
                            Mark a1 = addMark(pr.opt(0), items, shotW, shotH, color, label);
                            Mark a2 = addMark(pr.opt(1), items, shotW, shotH, color, label);
                            if (a1 != null && a2 != null) {
                                Act d = new Act();
                                d.kind = Act.DRAG;
                                d.rect = new Rect(a1.rect);
                                d.to = new Rect(a2.rect);
                                acts.add(d);
                            }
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
            boolean fillHere = !marks.isEmpty();
            if (showHl) showHighlights();
            else marks.clear();
            if (p.getBoolean(Prefs.BANNER, true) || !showHl) showBanner(text.toString(), false);
            if (fillHere) runActions(p);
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
        private final Paint noteText = new Paint(Paint.ANTI_ALIAS_FLAG);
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
            noteText.setColor(Color.WHITE);
            noteText.setTextSize(13 * d);
            noteText.setTypeface(Typeface.DEFAULT_BOLD);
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
                if (m.note != null && !m.note.isEmpty()) {
                    String n = m.note;
                    float maxW = Math.max(f.width() - 16 * d, 60 * d);
                    while (n.length() > 1 && noteText.measureText("✎ " + n) > maxW - 16 * d) {
                        n = n.substring(0, n.length() - 2) + "…";
                    }
                    String shown = n.startsWith("▾") ? n : "✎ " + n;
                    float tw = noteText.measureText(shown);
                    float ph = 22 * d;
                    float px = f.left + 6 * d, py = f.centerY() - ph / 2f;
                    if (f.height() < ph + 4 * d) py = f.top - ph - 4 * d;   // поле низкое: подпись над ним
                    badge.setColor(m.color);
                    canvas.drawRoundRect(new RectF(px, py, px + tw + 16 * d, py + ph), 6 * d, 6 * d, badge);
                    canvas.drawText(shown, px + 8 * d, py + ph / 2f + 4.5f * d, noteText);
                }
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
