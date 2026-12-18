package com.sentxl.testsolver;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Минимальный клиент Gemini API без сторонних библиотек. */
public final class GeminiClient {

    private static final String BASE = "https://generativelanguage.googleapis.com/v1beta/models/";

    public static class HttpError extends Exception {
        public final int code;

        public HttpError(int code, String msg) {
            super(msg);
            this.code = code;
        }
    }

    private GeminiClient() {
    }

    private static final String LIST_URL = "https://generativelanguage.googleapis.com/v1beta/models?pageSize=200";

    /** Запасной список, если получить список моделей не удалось. Новые модели идут первыми. */
    private static final String[] FALLBACK = {
            "gemini-flash-lite-latest", "gemini-3.5-flash-lite", "gemini-3.1-flash-lite",
            "gemini-flash-latest", "gemini-3.6-flash", "gemini-3.5-flash"};

    /** Модели, которые реально доступны этому ключу (берутся из ListModels). */
    private static volatile List<String> discovered = null;
    private static volatile long discoveredAt = 0;

    /**
     * Отправляет запрос. Пробует выбранную модель, потом доступные ключу модели Flash,
     * потом запасной список. Если Google в ошибке 404 советует другую модель, пробует её.
     */
    public static String ask(String key, String model, boolean quick, String system,
                             String user, String imageB64) throws Exception {
        List<String> models = new ArrayList<>();
        addModel(models, model);
        List<String> found = discovered;
        if (found == null || System.currentTimeMillis() - discoveredAt > 6 * 3600_000L) {
            try {
                found = discover(key);
            } catch (Exception ignored) {
            }
        }
        if (found != null) for (String m : found) addModel(models, m);
        for (String m : FALLBACK) addModel(models, m);

        Exception best = null;
        int bestRank = -1;
        int tries = 0;
        for (int i = 0; i < models.size() && tries < 6; i++) {
            String m = models.get(i);
            tries++;
            try {
                return callQuick(key, m, quick, system, user, imageB64);
            } catch (HttpError e) {
                if (e.code == 404) {
                    // "...Please update your code to use models/gemini-X..."
                    java.util.regex.Matcher mt = java.util.regex.Pattern
                            .compile("use models/([a-z0-9.\\-]+)").matcher(String.valueOf(e.getMessage()));
                    if (mt.find()) {
                        String sug = mt.group(1).replaceAll("[.\\-]+$", "");
                        if (!models.contains(sug)) models.add(i + 1, sug);
                    }
                }
                if (e.code == 404 || e.code == 429 || e.code >= 500) {
                    int rank = e.code >= 500 ? 3 : e.code == 429 ? 2 : 0;
                    if (rank > bestRank) {
                        best = e;
                        bestRank = rank;
                    }
                    continue;
                }
                throw e;
            } catch (java.net.SocketTimeoutException e) {
                if (1 > bestRank) {
                    best = new Exception("сервер Google долго не отвечает");
                    bestRank = 1;
                }
            }
        }
        if (bestRank == 3) throw new Exception("Модели Gemini сейчас перегружены, попробуй через минуту");
        if (bestRank == 2) throw new Exception("Лимит бесплатного ключа исчерпан, подожди минуту");
        if (bestRank == 0) throw new Exception("Не нашёл доступную модель. Нажми «Lite» в приложении или проверь ключ");
        throw best != null ? best : new Exception("Нет доступной модели");
    }

    private static void addModel(List<String> list, String m) {
        m = cleanModel(m);
        if (!m.isEmpty() && !list.contains(m)) list.add(m);
    }

    /** Получает список моделей Flash, доступных ключу. Lite и более новые идут первыми. */
    public static List<String> discover(String key) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(LIST_URL).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("x-goog-api-key", key.trim());
        int code = c.getResponseCode();
        InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
        String body = is == null ? "" : readAll(is);
        if (code >= 400) throw new HttpError(code, "HTTP " + code);
        JSONArray arr = new JSONObject(body).optJSONArray("models");
        List<String> out = new ArrayList<>();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject m = arr.getJSONObject(i);
                String name = cleanModel(m.optString("name"));
                if (!name.startsWith("gemini") || !name.contains("flash")) continue;
                if (name.matches(".*(tts|image|live|audio|embed|robotics|transcribe|translate|omni|exp|thinking|computer).*")) continue;
                JSONArray meth = m.optJSONArray("supportedGenerationMethods");
                if (meth == null || !meth.toString().contains("generateContent")) continue;
                out.add(name);
            }
        }
        java.util.Collections.sort(out, (x, y) -> {
            int lx = x.contains("lite") ? 0 : 1, ly = y.contains("lite") ? 0 : 1;
            if (lx != ly) return lx - ly;
            int px = x.contains("preview") ? 1 : 0, py = y.contains("preview") ? 1 : 0;
            if (px != py) return px - py;
            return Double.compare(version(y), version(x));
        });
        if (out.size() > 6) out = new ArrayList<>(out.subList(0, 6));
        discovered = out;
        discoveredAt = System.currentTimeMillis();
        return out;
    }

    private static double version(String name) {
        if (name.contains("latest")) return 99;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("gemini-(\\d+(?:\\.\\d+)?)").matcher(name);
        return m.find() ? Double.parseDouble(m.group(1)) : 0;
    }

    /**
     * Режим "размышлений": 0 = thinkingBudget 0 (Gemini 2.x), 1 = thinkingLevel minimal (Gemini 3.x),
     * 2 = без настройки. Какой режим принимает модель, запоминаем, чтобы не тратить время на 400.
     */
    private static final Map<String, Integer> THINK_MODE = new ConcurrentHashMap<>();

    private static String callQuick(String key, String m, boolean quick, String system,
                                    String user, String imageB64) throws Exception {
        if (!quick) return call(key, m, 2, system, user, imageB64);
        Integer cached = THINK_MODE.get(m);
        int mode = cached != null ? cached : 0;
        while (true) {
            try {
                String r = call(key, m, mode, system, user, imageB64);
                THINK_MODE.put(m, mode);
                return r;
            } catch (HttpError e) {
                if (e.code == 400 && mode < 2) {
                    mode++;
                    continue;
                }
                throw e;
            }
        }
    }

    private static volatile long lastWarm = 0;

    /**
     * Заранее открывает TLS-соединение с Google, чтобы настоящий запрос не ждал рукопожатия.
     * Соединение потом переиспользуется (keep-alive).
     */
    public static void warmUp(final String key) {
        if (key == null || key.trim().isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now - lastWarm < 40000) return;
        lastWarm = now;
        new Thread(() -> {
            try {
                discover(key);
            } catch (Exception ignored) {
                lastWarm = 0;
            }
        }).start();
    }

    private static String cleanModel(String m) {
        if (m == null) return "";
        m = m.trim();
        if (m.startsWith("models/")) m = m.substring(7);
        return m;
    }

    private static String call(String key, String model, int thinkMode, String system,
                               String user, String imageB64) throws Exception {
        JSONObject body = new JSONObject();

        JSONObject sys = new JSONObject();
        sys.put("parts", new JSONArray().put(new JSONObject().put("text", system)));
        body.put("systemInstruction", sys);

        JSONArray parts = new JSONArray();
        parts.put(new JSONObject().put("text", user));
        if (imageB64 != null) {
            JSONObject inline = new JSONObject();
            inline.put("mimeType", "image/jpeg");
            inline.put("data", imageB64);
            parts.put(new JSONObject().put("inlineData", inline));
        }
        JSONObject content = new JSONObject();
        content.put("role", "user");
        content.put("parts", parts);
        body.put("contents", new JSONArray().put(content));

        JSONObject gen = new JSONObject();
        gen.put("temperature", 0);
        gen.put("responseMimeType", "application/json");
        if (thinkMode == 0) {
            gen.put("maxOutputTokens", 400);
            gen.put("thinkingConfig", new JSONObject().put("thinkingBudget", 0));
        } else if (thinkMode == 1) {
            gen.put("maxOutputTokens", 600);
            gen.put("thinkingConfig", new JSONObject().put("thinkingLevel", "minimal"));
        }
        body.put("generationConfig", gen);

        HttpURLConnection c = (HttpURLConnection) new URL(BASE + model + ":generateContent").openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        c.setRequestProperty("x-goog-api-key", key.trim());

        byte[] out = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = c.getOutputStream()) {
            os.write(out);
        }

        int code = c.getResponseCode();
        InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
        String resp = is == null ? "" : readAll(is);

        if (code >= 400) {
            String msg = resp;
            try {
                msg = new JSONObject(resp).getJSONObject("error").optString("message", resp);
            } catch (Exception ignored) {
            }
            if (msg.length() > 300) msg = msg.substring(0, 300);
            throw new HttpError(code, "HTTP " + code + ": " + msg);
        }

        JSONObject r = new JSONObject(resp);
        JSONArray cands = r.optJSONArray("candidates");
        if (cands == null || cands.length() == 0) {
            JSONObject fb = r.optJSONObject("promptFeedback");
            String reason = fb != null ? fb.optString("blockReason", "") : "";
            throw new Exception("Пустой ответ модели " + reason);
        }
        JSONObject cont = cands.getJSONObject(0).optJSONObject("content");
        if (cont == null) throw new Exception("Модель не дала ответ");
        JSONArray ps = cont.optJSONArray("parts");
        StringBuilder sb = new StringBuilder();
        if (ps != null) {
            for (int i = 0; i < ps.length(); i++) {
                JSONObject p = ps.getJSONObject(i);
                if (p.optBoolean("thought", false)) continue;
                sb.append(p.optString("text", ""));
            }
        }
        return sb.toString();
    }

    private static String readAll(InputStream is) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        return bo.toString("UTF-8");
    }

    /** Достаёт JSON-объект из текста, даже если модель обернула его в ```json. */
    public static JSONObject extractJson(String text) throws Exception {
        int a = text.indexOf('{');
        int b = text.lastIndexOf('}');
        if (a < 0 || b <= a) throw new Exception("Неожиданный ответ: " + shorten(text));
        return new JSONObject(text.substring(a, b + 1));
    }

    private static String shorten(String s) {
        return s.length() > 150 ? s.substring(0, 150) + "…" : s;
    }
}
