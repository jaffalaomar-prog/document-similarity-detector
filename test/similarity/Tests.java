package similarity;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Small test runner with no dependencies. Exits with code 1 if anything fails. */
public class Tests {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        hashTable();
        preprocessing();
        similarity();
        passages();
        rankingAndTree();
        manyUnrelatedDocuments();
        chatbot();
        web();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void hashTable() {
        HashTable<Integer> table = new HashTable<>();
        for (int i = 0; i < 5000; i++) table.insert("key" + i, i);
        table.insert("key7", 70);
        check("keeps every key while growing", table.size() == 5000 && table.get("key4999") == 4999);
        check("replaces an existing key", table.get("key7") == 70);
        check("returns null for a missing key", table.get("nope") == null);
    }

    private static void preprocessing() {
        List<String> words = TextPreprocessor.tokenize("The Cat, and 2 DOGS!").stream().map(Token::word).toList();
        check("lowercases, drops punctuation, digits and stopwords", words.equals(List.of("cat", "dogs")));
        check("keeps accented words whole", TextPreprocessor.tokenize("caf\u00e9").get(0).word().equals("caf\u00e9"));
        check("reads Arabic", TextPreprocessor.tokenize("\u0645\u0631\u062d\u0628\u0627 \u0628\u0643").size() == 2);
    }

    private static void similarity() {
        check("identical text scores 1", score("one two three four", "one two three four") == 1);
        check("unrelated text scores 0", score("one two three", "red green blue") == 0);
        // {one two, two three} and {two three, three four}: 1 shared of 3
        check("partial overlap", Math.abs(score("one two three", "two three four") - 1.0 / 3) < 1e-9);
        check("repeated phrases count once", score("go now go now go now", "go now go") == 1);
        check("empty text scores 0", score("", "") == 0);
    }

    private static void passages() {
        Document a = new Document("a", "Start here. Quick sort uses a pivot, always.", 2);
        Document b = new Document("b", "We know quick sort uses a pivot too.", 2);
        List<Document.Passage> found = a.passagesSharedWith(b);
        check("joins overlapping phrases into one passage", found.size() == 1);
        check("passage points at the original text",
                a.text().substring(found.get(0).start(), found.get(0).end()).equals("Quick sort uses a pivot"));
        check("passage points at its match", b.text().startsWith("quick", found.get(0).matchStart()));
    }

    private static void rankingAndTree() {
        List<SimilarityPair> pairs = new ArrayList<>();
        SimilarityTree tree = new SimilarityTree();
        for (double s : new double[] {0.3, 0.9, 0.6, 0.1, 0.6}) {
            SimilarityPair pair = new SimilarityPair(0, pairs.size() + 1, s);
            pairs.add(pair);
            tree.insert(pair);
        }
        List<SimilarityPair> sorted = MergeSort.byScore(pairs);
        check("merge sort is highest first",
                sorted.stream().map(SimilarityPair::score).toList().equals(List.of(0.9, 0.6, 0.6, 0.3, 0.1)));
        check("the tree agrees with merge sort", tree.atLeast(0).equals(sorted));
        check("the threshold includes equal scores", tree.atLeast(0.6).size() == 3);
    }

    /** One tree node per pair used to overflow the stack here. */
    private static void manyUnrelatedDocuments() {
        List<Document> documents = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            String unique = "w" + (char) ('a' + i / 26) + (char) ('a' + i % 26);
            documents.add(new Document("d" + i, unique + "x " + unique + "y", 2));
        }
        check("handles 19,900 equal scores", new Analysis(documents).atLeast(0).size() == 19900);
    }

    private static void chatbot() {
        check("folder name after 'from folder'",
                Chatbot.folderIn("load documents from folder my essays").equals("my essays"));
        check("short load command", Chatbot.folderIn("load samples").equals("samples"));
        check("compare documents", Chatbot.detectIntent("compare documents") == Chatbot.Intent.COMPARE);
        check("explain jaccard", Chatbot.detectIntent("explain jaccard") == Chatbot.Intent.EXPLAIN);
        check("explain file reader", Chatbot.detectIntent("explain file reader") == Chatbot.Intent.EXPLAIN);
        check("top pairs", Chatbot.detectIntent("show top 5 most similar pairs") == Chatbot.Intent.TOP);
        check("near duplicate documents",
                Chatbot.detectIntent("show near duplicate documents") == Chatbot.Intent.NEAR_DUPLICATES);
        Chatbot bot = new Chatbot();
        bot.reply("load documents from folder samples");
        check("finds the copied sample", bot.reply("show near duplicates").contains("100%"));
    }

    private static void web() throws Exception {
        WebServer server = new WebServer(0, Path.of("samples"));
        server.start();
        String base = "http://localhost:" + server.port();
        try {
            check("serves the page", get(base + "/").body().contains("<title>"));
            check("analyzes the samples", get(base + "/api/samples").body().contains("sorting-1.txt"));
            check("rejects a single file", post(base, "name=a&text=hello").statusCode() == 400);

            String text = URLEncoder.encode("He said \"hi there\"\nagain & again", StandardCharsets.UTF_8);
            String body = post(base, "name=a&text=" + text + "&name=b&text=" + text).body();
            check("scores uploaded files", body.contains("\"score\":1.0"));
            String id = body.replaceAll("^\\{\"id\":\"([^\"]+)\".*", "$1");
            String compared = get(base + "/api/compare?id=" + id + "&a=0&b=1").body();
            check("escapes text in JSON", compared.contains("said \\\"hi there\\\"\\u000aagain & again"));
            check("reports expired results", get(base + "/api/pairs?id=old&min=0").statusCode() == 400);
            check("does not serve other files", get(base + "/../samples/sorting-1.txt").statusCode() == 404);
        } finally {
            server.stop();
        }
    }

    private static double score(String a, String b) {
        return Analysis.jaccard(new Document("a", a, 2), new Document("b", b, 2));
    }

    private static HttpResponse<String> get(String url) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(String base, String form) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(base + "/api/analyze"))
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failed++;
        System.out.println((ok ? "ok    " : "FAIL  ") + name);
    }
}
