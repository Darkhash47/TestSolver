package com.sentxl.testsolver;

import android.content.Context;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Простые переводы RU / EN без ресурсов: язык можно переключить прямо в приложении. */
public final class I18n {

    private static volatile String lang = "ru";
    private static final Map<String, String> RU = new HashMap<>();
    private static final Map<String, String> EN = new HashMap<>();

    private I18n() {
    }

    /** Читает язык из настроек. Пусто = язык системы (ru/uk/be → русский, остальное → английский). */
    public static void init(Context c) {
        String p = Prefs.get(c).getString(Prefs.LANG, "");
        if (p.isEmpty()) {
            String sys = Locale.getDefault().getLanguage();
            p = (sys.equals("ru") || sys.equals("uk") || sys.equals("be")) ? "ru" : "en";
        }
        lang = p;
    }

    public static String lang() {
        return lang;
    }

    public static boolean en() {
        return "en".equals(lang);
    }

    public static String t(String key) {
        String v = (en() ? EN : RU).get(key);
        if (v == null) v = RU.get(key);
        return v == null ? key : v;
    }

    public static String f(String key, Object... args) {
        return String.format(Locale.US, t(key), args);
    }

    private static void p(String k, String ru, String en) {
        RU.put(k, ru);
        EN.put(k, en);
    }

    static {
        // ---------------------------------------------------------------- service
        p("notif_channel", "Скрытая кнопка", "Hidden button");
        p("notif_title", "Кнопка Test Solver скрыта", "Test Solver button hidden");
        p("notif_text", "Нажми, чтобы вернуть", "Tap to bring it back");
        p("need_key", "Укажи ключ Gemini в приложении Test Solver", "Add your Gemini key in the Test Solver app");
        p("no_text_shot", "На экране нет текста, а скриншоты работают только на Android 11+",
                "No text on screen, and screenshots need Android 11+");
        p("shot_read_fail", "Не удалось прочитать скриншот", "Couldn't read the screenshot");
        p("shot_blocked", "Это приложение или система запрещает скриншоты (код %d)",
                "This app or the system blocks screenshots (code %d)");
        p("not_found", "Вопрос на экране не найден", "No question found on screen");
        p("from_cache", "из памяти", "from memory");
        p("sec", "%.1f с", "%.1f s");
        p("accurate_tag", " · точный режим", " · accurate mode");
        p("tap_close", "(нажми, чтобы закрыть)", "(tap to close)");
        p("error", "Ошибка: ", "Error: ");
        p("unknown", "неизвестно", "unknown");

        // ---------------------------------------------------------------- Gemini client
        p("slow", "сервер Google долго не отвечает", "Google's server is not responding");
        p("overloaded", "Модели Gemini сейчас перегружены, попробуй через минуту",
                "Gemini models are overloaded right now, try again in a minute");
        p("quota", "Лимит бесплатного ключа исчерпан, подожди минуту", "Free key limit reached, wait a minute");
        p("no_model", "Не нашёл доступную модель. Выбери Lite в приложении или проверь ключ",
                "No available model found. Pick Lite in the app or check your key");
        p("no_model_short", "Нет доступной модели", "No available model");
        p("empty", "Пустой ответ модели ", "Empty model response ");
        p("no_answer", "Модель не дала ответ", "The model gave no answer");
        p("unexpected", "Неожиданный ответ: ", "Unexpected response: ");

        // ---------------------------------------------------------------- navigation
        p("tab_home", "ГЛАВНАЯ", "HOME");
        p("tab_settings", "НАСТРОЙКИ", "SETTINGS");
        p("tab_guide", "ГАЙД", "GUIDE");

        // ---------------------------------------------------------------- home
        p("tag_ai", "GEMINI AI", "GEMINI AI");
        p("tag_overlay", "ПОВЕРХ ЭКРАНА", "OVERLAY");
        p("tag_open", "OPEN SOURCE", "OPEN SOURCE");
        p("hero_sub", "ОДНО НАЖАТИЕ. ПРАВИЛЬНЫЙ ОТВЕТ ОБВЕДЁН ПРЯМО НА ЭКРАНЕ.",
                "ONE TAP. THE RIGHT ANSWER, OUTLINED RIGHT ON SCREEN.");
        p("stat_avg", "Среднее время ответа", "Average answer time");
        p("stat_count", "Решено заданий", "Tasks solved");
        p("sec_status", "СТАТУС", "STATUS");
        p("status_on", "Кнопка включена", "Button is on");
        p("status_off", "Кнопка выключена", "Button is off");
        p("status_off_hint", "Включи Test Solver в спецвозможностях, и слева появится синяя кнопка.",
                "Turn on Test Solver in Accessibility and a blue button appears on the left.");
        p("status_on_hint", "Открой любой тест и нажми синюю кнопку слева.",
                "Open any test and tap the blue button on the left.");
        p("btn_accessibility", "ОТКРЫТЬ СПЕЦВОЗМОЖНОСТИ", "OPEN ACCESSIBILITY");
        p("btn_show", "ПОКАЗАТЬ", "SHOW");
        p("btn_hide", "СКРЫТЬ", "HIDE");
        p("toast_shown", "Кнопка показана", "Button shown");
        p("toast_hidden", "Кнопка скрыта", "Button hidden");
        p("toast_enable_first", "Сначала включи Test Solver в спецвозможностях",
                "Turn on Test Solver in Accessibility first");
        p("sec_key", "КЛЮЧ GEMINI", "GEMINI KEY");
        p("key_hint", "Вставь API ключ", "Paste your API key");
        p("btn_get_key", "ПОЛУЧИТЬ БЕСПЛАТНЫЙ КЛЮЧ", "GET A FREE KEY");
        p("btn_check", "ПРОВЕРИТЬ КЛЮЧ", "CHECK KEY");
        p("check_empty", "Сначала вставь ключ", "Paste a key first");
        p("check_wait", "Проверяю…", "Checking…");
        p("check_ok", "Работает, %d мс. Ответ: %s", "Works, %d ms. Answer: %s");
        p("check_q", "Столица Украины? а) Львов б) Киев в) Одесса. Верни {\"answer\":\"...\"}",
                "Capital of Ukraine? a) Lviv b) Kyiv c) Odesa. Return {\"answer\":\"...\"}");
        p("sec_quick", "КАК ПОЛЬЗОВАТЬСЯ", "HOW TO USE");
        p("quick_tap", "Нажатие: быстрый ответ", "Tap: fast answer");
        p("quick_long", "Долгое нажатие: точный ответ", "Long press: accurate answer");
        p("quick_drag", "Перетащи на ✕: скрыть кнопку", "Drag onto ✕: hide the button");
        p("quick_auto", "Новый вопрос: подсказки убираются сами", "Next question: hints clear by themselves");

        // ---------------------------------------------------------------- settings
        p("set_title", "НАСТРОЙКИ", "SETTINGS");
        p("sec_model", "МОДЕЛЬ", "MODEL");
        p("model_lite", "LITE", "LITE");
        p("model_flash", "FLASH", "FLASH");
        p("model_lite_d", "Самая быстрая. Подходит для большинства тестов.",
                "The fastest. Good for most tests.");
        p("model_flash_d", "Точнее на сложных вопросах, но медленнее.",
                "More accurate on hard questions, but slower.");
        p("model_custom", "Своя модель (необязательно)", "Custom model (optional)");
        p("sec_mode", "КАК ЧИТАТЬ ВОПРОС", "HOW TO READ THE QUESTION");
        p("mode_auto", "АВТО", "AUTO");
        p("mode_text", "ТЕКСТ", "TEXT");
        p("mode_shot", "СКРИНШОТ", "SCREENSHOT");
        p("mode_auto_d", "Сначала текст, если его нет, скриншот. Лучший вариант по умолчанию.",
                "Text first, screenshot if there's none. The best default.");
        p("mode_text_d", "Только текст с экрана. Самый быстрый, точная обводка.",
                "Screen text only. The fastest, with precise outlines.");
        p("mode_shot_d", "Для вопросов на картинках и в PDF. Нужен Android 11+.",
                "For questions in images and PDFs. Needs Android 11+.");
        p("sec_answers", "ОТВЕТЫ", "ANSWERS");
        p("opt_quick", "Быстрый ответ", "Fast answer");
        p("opt_quick_d", "Модель отвечает без размышлений", "The model answers without thinking");
        p("opt_hl", "Обводить правильный вариант", "Outline the right option");
        p("opt_hl_d", "Рамка прямо поверх теста", "A frame right on top of the test");
        p("opt_banner", "Показывать ответ текстом", "Show the answer as text");
        p("opt_banner_d", "Плашка с ответом и уверенностью", "A card with the answer and confidence");
        p("opt_bottom", "Плашка снизу", "Card at the bottom");
        p("opt_bottom_d", "Если сверху она закрывает вопрос", "If at the top it covers the question");
        p("opt_auto", "Сразу решать следующий", "Solve the next one automatically");
        p("opt_auto_d", "Без нажатия, тратит больше запросов", "No tap needed, uses more requests");
        p("sec_button", "КНОПКА", "BUTTON");
        p("opacity", "Прозрачность", "Opacity");
        p("sec_lang", "ЯЗЫК", "LANGUAGE");
        p("saved_auto", "Все изменения сохраняются сразу.", "All changes are saved instantly.");

        // ---------------------------------------------------------------- guide
        p("guide_title", "ГАЙД", "GUIDE");
        p("guide_intro",
                "Test Solver добавляет на экран плавающую кнопку. Нажимаешь её на любом тесте, приложение "
                        + "читает вопрос, спрашивает Google Gemini и обводит правильный вариант зелёной рамкой.",
                "Test Solver adds a floating button to your screen. Tap it on any test: the app reads the "
                        + "question, asks Google Gemini and outlines the right option in green.");
        p("sec_how", "КАК ЭТО РАБОТАЕТ", "HOW IT WORKS");
        p("how1", "Нажатие", "Tap");
        p("how1d", "Кнопка слева поверх любого приложения", "The button on the left, over any app");
        p("how2", "Чтение экрана", "Reading");
        p("how2d", "Текст вопроса и вариантов с их местом на экране", "Question and options with their position");
        p("how3", "Gemini", "Gemini");
        p("how3d", "Модель выбирает правильный ответ", "The model picks the right answer");
        p("how4", "Ответ", "Answer");
        p("how4d", "Рамка на варианте и плашка с текстом", "A frame on the option and a text card");
        p("sec_setup", "НАСТРОЙКА", "SETUP");
        p("setup1", "Получи ключ", "Get a key");
        p("setup1d", "Бесплатно на aistudio.google.com/apikey. Нужен только Google-аккаунт.",
                "Free at aistudio.google.com/apikey. You only need a Google account.");
        p("setup2", "Вставь ключ", "Paste the key");
        p("setup2d", "На главной в поле «Ключ Gemini», затем нажми «Проверить ключ».",
                "On Home, in the Gemini key field, then tap Check key.");
        p("setup3", "Включи кнопку", "Turn on the button");
        p("setup3d", "Спецвозможности → Установленные приложения → Test Solver.",
                "Accessibility → Installed apps → Test Solver.");
        p("setup4", "Если переключатель серый", "If the switch is grey");
        p("setup4d", "Настройки → Приложения → Test Solver → ⋮ → Разрешить ограниченные настройки.",
                "Settings → Apps → Test Solver → ⋮ → Allow restricted settings.");
        p("setup5", "Открой тест и нажми", "Open a test and tap");
        p("setup5d", "Ответ появится через 1-3 секунды.", "The answer appears in 1-3 seconds.");
        p("go", "ОТКРЫТЬ", "OPEN");
        p("sec_controls", "УПРАВЛЕНИЕ", "CONTROLS");
        p("c_tap", "Нажатие", "Tap");
        p("c_tap_d", "быстрый ответ", "fast answer");
        p("c_long", "Долгое нажатие", "Long press");
        p("c_long_d", "точный ответ (умнее, но дольше)", "accurate answer (smarter, slower)");
        p("c_drag", "Перетаскивание", "Drag");
        p("c_drag_d", "кнопка прилипает к левому краю", "the button snaps to the left edge");
        p("c_trash", "На ✕ внизу", "Onto ✕ at the bottom");
        p("c_trash_d", "скрыть, вернуть через уведомление", "hide, bring back from the notification");
        p("c_card", "Тап по плашке", "Tap the card");
        p("c_card_d", "убрать подсказки", "clear the hints");
        p("c_match", "Цифры и цвета", "Numbers and colours");
        p("c_match_d", "пары в заданиях на сопоставление", "pairs in matching tasks");
        p("sec_trouble", "ЕСЛИ НЕ РАБОТАЕТ", "TROUBLESHOOTING");
        p("t1", "Play Protect заблокировал установку", "Play Protect blocked the install");
        p("t1d", "Play Маркет → профиль → Play Защита → ⚙ → выключи проверку. Установи APK и включи защиту обратно.",
                "Play Store → profile → Play Protect → ⚙ → turn off scanning. Install the APK, then turn it back on.");
        p("t2", "Переключатель в спецвозможностях серый", "The Accessibility switch is grey");
        p("t2d", "Нажми на серый Test Solver один раз. Затем Настройки → Приложения → Test Solver → ⋮ → "
                        + "Разрешить ограниченные настройки.",
                "Tap the grey Test Solver once. Then Settings → Apps → Test Solver → ⋮ → Allow restricted settings.");
        p("t3", "Ошибка 503, модель перегружена", "Error 503, model overloaded");
        p("t3d", "Серверы Google заняты. Приложение само пробует другие модели. Если заняты все, подожди минуту.",
                "Google's servers are busy. The app tries other models by itself. If all are busy, wait a minute.");
        p("t4", "Ошибка 429, лимит", "Error 429, quota");
        p("t4d", "У бесплатного ключа есть лимит в минуту. Подожди или переключись между Lite и Flash.",
                "The free key has a per-minute limit. Wait, or switch between Lite and Flash.");
        p("t5", "Timeout", "Timeout");
        p("t5d", "Выключи VPN и частный DNS. В настройках приложения разреши фоновые данные и батарею без ограничений.",
                "Turn off VPN and Private DNS. In app settings allow background data and set battery to Unrestricted.");
        p("t6", "Вопрос не найден", "Question not found");
        p("t6d", "Страница не отдаёт текст. Включи режим «Скриншот» в настройках.",
                "The page doesn't expose its text. Switch to Screenshot mode in Settings.");
        p("t7", "Кнопка пропала сама", "The button disappeared");
        p("t7d", "Телефон выключил службу ради батареи. Поставь батарею «Без ограничений» и включи службу заново.",
                "The phone stopped the service to save battery. Set battery to Unrestricted and turn it on again.");
        p("sec_about", "О ПРИЛОЖЕНИИ", "ABOUT");
        p("about_text",
                "Открытый исходный код, без рекламы и аналитики. Ключ хранится только на телефоне. "
                        + "ИИ может ошибаться: смотри на процент уверенности.",
                "Open source, no ads, no tracking. The key stays on your phone. "
                        + "AI can be wrong: check the confidence score.");
        p("version", "Версия", "Version");
        p("author", "Автор", "Author");

        // ---------------------------------------------------------------- auto fill and task types
        p("sec_auto", "АВТОЗАПОЛНЕНИЕ", "AUTO FILL");
        p("opt_fill", "Вписывать ответы", "Type the answers");
        p("opt_fill_d", "В поля ввода и выпадающие списки", "Into text fields and dropdowns");
        p("opt_click", "Отмечать варианты", "Tick the options");
        p("opt_click_d", "Сам нажимает правильные ответы", "Taps the right answers for you");
        p("opt_drag", "Перетаскивать пары", "Drag the pairs");
        p("opt_drag_d", "В заданиях на сопоставление, может не сработать на некоторых сайтах",
                "In matching tasks, may not work on some sites");
        p("auto_note", "Кнопку «Отправить» приложение никогда не нажимает само.",
                "The app never presses Submit by itself.");
        p("sec_types", "ТИПЫ ЗАДАНИЙ", "TASK TYPES");
        p("ty1", "Один ответ, Верно/Неверно", "Single choice, True/False");
        p("ty1d", "зелёная рамка на варианте", "green frame on the option");
        p("ty2", "Несколько ответов", "Multiple choice");
        p("ty2d", "рамки на всех правильных", "frames on every right one");
        p("ty3", "Вписать ответ, пропуски", "Fill in, blanks");
        p("ty3d", "ответ на поле, вписывается сам", "answer on the field, typed for you");
        p("ty4", "Выпадающий список", "Dropdown");
        p("ty4d", "нужный пункт выбирается сам", "the right item is picked for you");
        p("ty5", "Сопоставление", "Matching");
        p("ty5d", "пары одного цвета и цифры", "pairs with one colour and number");
        p("ty6", "Порядок", "Ordering");
        p("ty6d", "номера 1, 2, 3", "numbers 1, 2, 3");
        p("ty7", "Таблица", "Grid");
        p("ty7d", "ответ в каждой строке", "an answer in every row");
        p("ty8", "Место на картинке", "Image hotspot");
        p("ty8d", "рамка на нужном месте (скриншот)", "frame on the spot (screenshot)");
        p("ty9", "Развёрнутый ответ", "Essay");
        p("ty9d", "текст 3-6 предложений в поле", "3-6 sentences in the field");
        p("ty10", "Задачи и расчёты", "Problems and maths");
        p("ty10d", "число в точном формате", "the number in the exact format");
        p("quick_fill", "Поля ввода заполняются сами", "Text fields are filled in for you");
        p("btn_github", "ИСХОДНЫЙ КОД НА GITHUB", "SOURCE CODE ON GITHUB");
    }
}
