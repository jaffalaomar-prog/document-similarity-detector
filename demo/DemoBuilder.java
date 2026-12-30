package similarity;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the online demo in docs/, a copy of the web page that needs no server.
 * It asks the real app to compare the samples and saves every answer in data.json.
 */
public class DemoBuilder {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    public static void main(String[] args) throws Exception {
        Path web = Path.of("src", "web");
        Path docs = Path.of("docs");
        Files.createDirectories(docs.resolve("fonts"));
        for (String file : List.of("style.css", "app.js", "fonts/ui.woff2", "fonts/paper.woff2", "fonts/LICENSES.txt")) {
            Files.copy(web.resolve(file), docs.resolve(file), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.copy(Path.of("demo", "demo.js"), docs.resolve("demo.js"), StandardCopyOption.REPLACE_EXISTING);

        String page = Files.readString(web.resolve("index.html"));
        String script = "<script src=\"app.js\"></script>";
        if (!page.contains(script)) throw new IOException("index.html no longer loads app.js the expected way");
        Files.writeString(docs.resolve("index.html"),
                page.replace(script, "<script src=\"demo.js\"></script>\n  " + script));
        Files.writeString(docs.resolve(".nojekyll"), "");

        Path samples = Path.of("samples");
        int count = DocumentLoader.load(samples, 2).size();
        WebServer server = new WebServer(0, samples);
        server.start();
        try {
            String api = "http://localhost:" + server.port() + "/api/";
            String overview = get(api + "samples?k=2");
            String id = overview.replaceAll("(?s)^\\{\"id\":\"([^\"]+)\".*", "$1");
            List<String> pairs = new ArrayList<>();
            for (int a = 0; a < count; a++) {
                for (int b = a + 1; b < count; b++) {
                    pairs.add("\"" + a + "-" + b + "\":" + get(api + "compare?id=" + id + "&a=" + a + "&b=" + b));
                }
            }
            // The id is random, so a fixed one keeps the file the same from build to build
            Files.writeString(docs.resolve("data.json"), "{\"samples\":" + overview.replace(id, "demo")
                    + ",\n\"compare\":{\n" + String.join(",\n", pairs) + "\n}}\n");
            System.out.println("Built docs/ with " + count + " documents and " + pairs.size() + " pairs");
        } finally {
            server.stop();
        }
    }

    private static String get(String url) throws Exception {
        HttpResponse<String> response = CLIENT.send(HttpRequest.newBuilder(URI.create(url)).build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException(url + " answered " + response.body());
        return response.body();
    }
}
