package RecursiveMin;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/* =====================================================================
 *  Course   : CSC263
 *  Project  : DARPA Drone Dispatch (Recursion)
 *  Author   : Timothy Astras
 *  Date     : 2026-05-23
 *
 *  AI ASSISTANCE DISCLOSURE:
 *  All original ideas are my own (Timothy Astras). Claude Code
 *  (Anthropic) helped implement them in Java; I directed and
 *  reviewed every line.
 *
 *  FILE: GrokClient.java
 *  ROLE: Tiny wrapper around the xAI Grok chat API. The rest of the
 *        program just calls GrokClient.ask("..."). API key is loaded
 *        at runtime from a local .env file (XAI_API_KEY=...) -- never
 *        hard-coded into source.
 * --------------------------------------------------------------------- */
public final class GrokClient {

    private static final String API_KEY  = loadKeyFromEnv("XAI_API_KEY");
    private static final String ENDPOINT = "https://api.x.ai/v1/chat/completions";
    private static final String MODEL    = "grok-4.3";

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private GrokClient() {}

    public static boolean isConfigured() {
        return API_KEY != null && !API_KEY.isBlank();
    }

    public static String ask(String userPrompt) {
        if (!isConfigured()) return "(Grok offline -- no XAI_API_KEY found in .env)";
        try {
            String body = "{"
                    + "\"model\":\"" + MODEL + "\","
                    + "\"temperature\":0.4,"
                    + "\"messages\":[{\"role\":\"user\",\"content\":\""
                    + escape(userPrompt) + "\"}]"
                    + "}";

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(ENDPOINT))
                    .timeout(Duration.ofSeconds(45))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + API_KEY)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) {
                return "(Grok HTTP " + res.statusCode() + ": " + res.body() + ")";
            }
            return extractContent(res.body());
        } catch (Exception e) {
            return "(Grok error: " + e.getMessage() + ")";
        }
    }

    private static String loadKeyFromEnv(String name) {
        String fromOs = System.getenv(name);
        if (fromOs != null && !fromOs.isBlank()) return fromOs.trim();
        try {
            Path env = Path.of(".env");
            if (!Files.exists(env)) return "";
            List<String> lines = Files.readAllLines(env);
            for (String raw : lines) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String k = line.substring(0, eq).trim();
                String v = line.substring(eq + 1).trim();
                if (v.startsWith("\"") && v.endsWith("\"") && v.length() >= 2) {
                    v = v.substring(1, v.length() - 1);
                }
                if (k.equals(name)) return v;
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static String escape(String s) {
        StringBuilder out = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': out.append("\\\\"); break;
                case '"':  out.append("\\\""); break;
                case '\n': out.append("\\n");  break;
                case '\r': out.append("\\r");  break;
                case '\t': out.append("\\t");  break;
                default:
                    if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                    else out.append(c);
            }
        }
        return out.toString();
    }

    private static String extractContent(String json) {
        String key = "\"content\":\"";
        int i = json.indexOf(key);
        if (i < 0) return "(no content in response)";
        i += key.length();
        StringBuilder out = new StringBuilder();
        boolean esc = false;
        for (int j = i; j < json.length(); j++) {
            char c = json.charAt(j);
            if (esc) {
                switch (c) {
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case '"': out.append('"');  break;
                    case '\\': out.append('\\'); break;
                    case '/': out.append('/');  break;
                    default:  out.append(c);
                }
                esc = false;
            } else if (c == '\\') {
                esc = true;
            } else if (c == '"') {
                break;
            } else {
                out.append(c);
            }
        }
        return out.toString().trim();
    }
}
