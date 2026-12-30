package similarity;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Module 7: PlagiarBot, a keyword-driven console assistant. */
public class Chatbot {
    enum Intent { LOAD, COMPARE, TOP, NEAR_DUPLICATES, EXPLAIN, HELP, EXIT, UNKNOWN }

    private static final int WORDS_PER_PHRASE = 2;
    private static final Pattern FOLDER =
            Pattern.compile(".*\\b(?:folder|directory|from)\\s+(.+)$", Pattern.CASE_INSENSITIVE);

    private Analysis analysis;

    public void run(Scanner in) {
        System.out.println("PlagiarBot: Hello! Type 'help' to see what I can do.");
        while (true) {
            System.out.print("\nYou: ");
            if (!in.hasNextLine()) return;
            String input = in.nextLine().trim();
            if (input.isEmpty()) continue;
            System.out.println("\nPlagiarBot: " + reply(input));
            if (detectIntent(input) == Intent.EXIT) return;
        }
    }

    String reply(String input) {
        return switch (detectIntent(input)) {
            case LOAD -> load(folderIn(input));
            case COMPARE -> analysis == null ? needDocuments() : summary();
            case TOP -> analysis == null ? needDocuments() : top(numberIn(input, 5));
            case NEAR_DUPLICATES -> analysis == null ? needDocuments() : nearDuplicates();
            case EXPLAIN -> explain(input);
            case HELP -> """
                    Try one of these:
                      load documents from folder samples
                      compare documents
                      show top 5 suspicious pairs
                      show near duplicates
                      explain module 3   (modules 1 to 7)
                      exit""";
            case EXIT -> "Goodbye!";
            case UNKNOWN -> "I did not understand that. Type 'help' for the list of commands.";
        };
    }

    /** The verb decides first, so "compare documents" is not mistaken for loading documents. */
    static Intent detectIntent(String input) {
        String s = input.toLowerCase();
        if (s.matches("(exit|quit|bye|goodbye|stop)\\W*")) return Intent.EXIT;
        if (s.matches("(load|open|read)\\b.*")) return Intent.LOAD;
        if (s.matches("(explain|what is|how does|tell me about)\\b.*")) return Intent.EXPLAIN;
        if (s.contains("help") || s.contains("what can you")) return Intent.HELP;
        if (s.contains("duplicate") || s.contains("identical")) return Intent.NEAR_DUPLICATES;
        if (s.matches(".*\\b(top|suspicious|highest|most similar)\\b.*")) return Intent.TOP;
        if (s.matches(".*(compare|similar|score).*")) return Intent.COMPARE;
        return Intent.UNKNOWN;
    }

    static String folderIn(String input) {
        Matcher m = FOLDER.matcher(input);
        String folder = m.matches() ? m.group(1) : input.replaceFirst("^\\S+\\s*", "");
        return folder.replaceAll("^[\"']|[\"']$", "").trim();
    }

    private static int numberIn(String input, int fallback) {
        Matcher m = Pattern.compile("\\b\\d{1,6}\\b").matcher(input);
        return m.find() ? Math.max(1, Integer.parseInt(m.group())) : fallback;
    }

    private String load(String folder) {
        if (folder.isEmpty()) return "Which folder? For example: load documents from folder samples";
        try {
            List<Document> documents = DocumentLoader.load(Path.of(folder), WORDS_PER_PHRASE);
            analysis = new Analysis(documents);
            return "Loaded " + documents.size() + " documents. Say 'compare documents' next.";
        } catch (IOException | java.nio.file.InvalidPathException e) {
            return e.getMessage();
        }
    }

    private static String needDocuments() {
        return "Load some documents first. For example: load documents from folder samples";
    }

    private String summary() {
        int near = 0, high = 0, moderate = 0, low = 0;
        for (SimilarityPair pair : analysis.ranked()) {
            switch (pair.label()) {
                case "Near duplicate" -> near++;
                case "High" -> high++;
                case "Moderate" -> moderate++;
                default -> low++;
            }
        }
        return String.format("Compared %d pairs.%n  Near duplicate (85%%+)  %d%n  High (70-84%%)          %d%n"
                + "  Moderate (40-69%%)      %d%n  Low (under 40%%)        %d%nSay 'show top 5 suspicious pairs' to see them.",
                analysis.ranked().size(), near, high, moderate, low);
    }

    private String top(int count) {
        List<SimilarityPair> pairs = analysis.ranked();
        return "Most similar pairs:" + Report.table(analysis, pairs.subList(0, Math.min(count, pairs.size())));
    }

    private String nearDuplicates() {
        List<SimilarityPair> pairs = analysis.atLeast(0.85);
        return pairs.isEmpty()
                ? "No near duplicates: no pair scores 85% or more."
                : "Near duplicates (85% or more):" + Report.table(analysis, pairs);
    }

    private static String explain(String input) {
        String s = input.toLowerCase();
        int module = numberIn(input, 0);
        if (module == 0) {
            if (s.contains("read") || s.contains("file")) module = 1;
            else if (s.contains("process") || s.contains("token") || s.contains("clean")) module = 2;
            else if (s.contains("hash") || s.contains("fingerprint") || s.contains("shingl")) module = 3;
            else if (s.contains("jaccard") || s.contains("similar")) module = 4;
            else if (s.contains("sort") || s.contains("rank")) module = 5;
            else if (s.contains("tree") || s.contains("bst")) module = 6;
            else if (s.contains("chat") || s.contains("report")) module = 7;
        }
        return switch (module) {
            case 1 -> "Module 1, file reader: reads every .txt file in a folder.";
            case 2 -> "Module 2, preprocessing: lowercases the text, drops punctuation and digits, and removes "
                    + "common words such as 'the'.";
            case 3 -> "Module 3, fingerprinting: hashes every pair of neighbouring words with DJB2 and keeps the "
                    + "unique hashes in a custom hash table.";
            case 4 -> "Module 4, similarity: Jaccard score = shared fingerprints / all unique fingerprints. "
                    + "{1,2,3} and {2,3,4} score 2/4 = 50%.";
            case 5 -> "Module 5, ranking: merge sort puts the highest scores first in O(n log n).";
            case 6 -> "Module 6, storage: a binary search tree keyed by score finds every pair above a threshold "
                    + "without checking them all.";
            case 7 -> "Module 7, reporting: this chatbot, the console report and the web page.";
            default -> "I can explain modules 1 to 7. For example: explain module 3";
        };
    }
}
