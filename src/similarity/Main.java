package similarity;

import java.awt.Desktop;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

public class Main {
    private static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) throws Exception {
        String mode = args.length == 0 ? "web" : args[0];
        switch (mode) {
            case "web" -> startWeb(args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_PORT);
            case "chat" -> new Chatbot().run(new Scanner(System.in));
            case "report" -> report(args.length > 1 ? args[1] : "samples");
            default -> System.out.println("Usage: web [port] | chat | report [folder]");
        }
    }

    private static void startWeb(int port) throws Exception {
        try {
            new WebServer(port, Path.of("samples")).start();
        } catch (java.net.BindException e) {
            System.err.println("Port " + port + " is already in use. Try another one: web " + (port + 1));
            return;
        }
        String url = "http://localhost:" + port;
        System.out.println("Running at " + url + "  (press Ctrl+C to stop)");
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (Exception | Error e) {
            // No desktop available: the address above is enough
        }
    }

    private static void report(String folder) {
        try {
            Analysis analysis = new Analysis(DocumentLoader.load(Path.of(folder), 2));
            List<SimilarityPair> flagged = analysis.atLeast(0.40);
            System.out.println("Compared " + analysis.ranked().size() + " pairs from " + folder + ". "
                    + flagged.size() + " score 40% or more:" + Report.table(analysis, flagged));
        } catch (java.io.IOException e) {
            System.err.println(e.getMessage());
        }
    }
}
