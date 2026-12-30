package similarity;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

/**
 * Serves the web page and a small JSON API with the JDK's built-in HTTP server.
 * Listens on this computer only. Documents stay in memory and are never saved.
 */
public class WebServer {
    private static final int MAX_BODY = 20 * 1024 * 1024;
    private static final int MAX_DOCUMENTS = 200;
    private static final int MAX_ANALYSES = 10;
    private static final Map<String, String> PAGES = Map.of(
            "/", "index.html", "/style.css", "style.css", "/app.js", "app.js",
            "/fonts/ui.woff2", "fonts/ui.woff2", "/fonts/paper.woff2", "fonts/paper.woff2");

    private final HttpServer server;
    private final Path samples;
    private final Map<String, Analysis> analyses = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Analysis> eldest) {
            return size() > MAX_ANALYSES;
        }
    };

    /** A problem the person using the page can fix. */
    private static class BadRequest extends RuntimeException {
        BadRequest(String message) { super(message); }
    }

    public WebServer(int port, Path samples) throws IOException {
        this.samples = samples;
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", this::handle);
        server.setExecutor(Executors.newFixedThreadPool(4, task -> {
            Thread thread = new Thread(task);
            thread.setDaemon(true);
            return thread;
        }));
    }

    public void start() { server.start(); }

    public void stop() { server.stop(0); }

    public int port() { return server.getAddress().getPort(); }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            if (PAGES.containsKey(path)) {
                sendPage(exchange, PAGES.get(path));
                return;
            }
            try {
                String json = switch (path) {
                    case "/api/samples" -> save(DocumentLoader.load(samples, phraseLength(query(exchange))));
                    case "/api/analyze" -> save(uploaded(exchange));
                    case "/api/pairs" -> pairs(query(exchange));
                    case "/api/compare" -> compare(query(exchange));
                    default -> null;
                };
                if (json == null) send(exchange, 404, "application/json", error("Not found."));
                else send(exchange, 200, "application/json", json.getBytes(StandardCharsets.UTF_8));
            } catch (BadRequest | IOException e) {
                send(exchange, 400, "application/json", error(e.getMessage()));
            } catch (RuntimeException e) {
                e.printStackTrace();
                send(exchange, 500, "application/json", error("Something went wrong on the server."));
            }
        }
    }

    // ---- API -------------------------------------------------------------

    private List<Document> uploaded(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY + 1);
        if (body.length > MAX_BODY) {
            throw new BadRequest("Those files are too large. Keep the total under 20 MB.");
        }
        List<String[]> fields = parseForm(new String(body, StandardCharsets.UTF_8));
        int k = phraseLength(firstValues(fields));
        List<Document> documents = new ArrayList<>();
        String name = "Untitled";
        for (String[] field : fields) {
            if (field[0].equals("name")) name = field[1];
            if (field[0].equals("text")) documents.add(new Document(name, field[1], k));
        }
        if (documents.size() < 2) throw new BadRequest("Add at least two .txt files to compare.");
        if (documents.size() > MAX_DOCUMENTS) {
            throw new BadRequest("That is too many files. The limit is " + MAX_DOCUMENTS + ".");
        }
        return documents;
    }

    private String save(List<Document> documents) {
        Analysis analysis = new Analysis(documents);
        String id = UUID.randomUUID().toString();
        synchronized (analyses) {
            analyses.put(id, analysis);
        }
        List<String> docs = new ArrayList<>();
        for (Document d : documents) {
            docs.add("{\"name\":" + quote(d.name()) + ",\"words\":" + d.wordCount()
                    + ",\"phrases\":" + d.fingerprints().size() + "}");
        }
        return "{\"id\":" + quote(id) + ",\"documents\":[" + String.join(",", docs)
                + "],\"pairs\":" + toJson(analysis.ranked()) + "}";
    }

    private String pairs(Map<String, String> query) {
        return toJson(find(query).atLeast(number(query, "min")));
    }

    private String compare(Map<String, String> query) {
        List<Document> documents = find(query).documents();
        int a = (int) number(query, "a");
        int b = (int) number(query, "b");
        if (a < 0 || b < 0 || a >= documents.size() || b >= documents.size()) {
            throw new BadRequest("That document does not exist.");
        }
        Document first = documents.get(a);
        Document second = documents.get(b);
        return "{\"score\":" + Analysis.jaccard(first, second) + ",\"shared\":" + Analysis.shared(first, second)
                + ",\"a\":" + side(first, second) + ",\"b\":" + side(second, first) + "}";
    }

    private static String side(Document document, Document other) {
        List<String> passages = new ArrayList<>();
        for (Document.Passage p : document.passagesSharedWith(other)) {
            passages.add("[" + p.start() + "," + p.end() + "," + p.matchStart() + "]");
        }
        return "{\"name\":" + quote(document.name()) + ",\"text\":" + quote(document.text())
                + ",\"phrases\":" + document.fingerprints().size()
                + ",\"passages\":[" + String.join(",", passages) + "]}";
    }

    private Analysis find(Map<String, String> query) {
        synchronized (analyses) {
            Analysis analysis = analyses.get(query.getOrDefault("id", ""));
            if (analysis == null) throw new BadRequest("These results have expired. Add the files again.");
            return analysis;
        }
    }

    // ---- Requests and responses ------------------------------------------

    private static int phraseLength(Map<String, String> values) {
        double k = values.containsKey("k") ? number(values, "k") : 2;
        if (k < 1 || k > 6) throw new BadRequest("Phrase length must be between 1 and 6 words.");
        return (int) k;
    }

    private static double number(Map<String, String> values, String key) {
        try {
            return Double.parseDouble(values.getOrDefault(key, ""));
        } catch (NumberFormatException e) {
            throw new BadRequest("'" + key + "' must be a number.");
        }
    }

    private static Map<String, String> query(HttpExchange exchange) {
        String raw = exchange.getRequestURI().getRawQuery();
        return firstValues(parseForm(raw == null ? "" : raw));
    }

    private static Map<String, String> firstValues(List<String[]> fields) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String[] field : fields) values.putIfAbsent(field[0], field[1]);
        return values;
    }

    private static List<String[]> parseForm(String form) {
        List<String[]> fields = new ArrayList<>();
        for (String part : form.split("&")) {
            int equals = part.indexOf('=');
            if (equals < 0) continue;
            try {
                fields.add(new String[] {
                        URLDecoder.decode(part.substring(0, equals), StandardCharsets.UTF_8),
                        URLDecoder.decode(part.substring(equals + 1), StandardCharsets.UTF_8)});
            } catch (IllegalArgumentException e) {
                throw new BadRequest("The request could not be read.");
            }
        }
        return fields;
    }

    private static String toJson(List<SimilarityPair> pairs) {
        List<String> items = new ArrayList<>();
        for (SimilarityPair p : pairs) {
            items.add("{\"a\":" + p.a() + ",\"b\":" + p.b() + ",\"score\":" + p.score()
                    + ",\"label\":" + quote(p.label()) + "}");
        }
        return "[" + String.join(",", items) + "]";
    }

    static String quote(String s) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c < 0x20 || Character.isSurrogate(c)) out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }

    private static byte[] error(String message) {
        return ("{\"error\":" + quote(message) + "}").getBytes(StandardCharsets.UTF_8);
    }

    private static void sendPage(HttpExchange exchange, String file) throws IOException {
        String type = file.endsWith(".css") ? "text/css"
                : file.endsWith(".js") ? "text/javascript"
                : file.endsWith(".woff2") ? "font/woff2" : "text/html";
        try (InputStream in = WebServer.class.getResourceAsStream("/web/" + file)) {
            if (in == null) send(exchange, 404, "text/plain", "Missing file".getBytes(StandardCharsets.UTF_8));
            else send(exchange, 200, type, in.readAllBytes());
        }
    }

    private static void send(HttpExchange exchange, int status, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type",
                type.startsWith("font") ? type : type + "; charset=utf-8");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }
}
