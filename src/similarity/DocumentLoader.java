package similarity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Module 1: reads every .txt file in a folder. */
public final class DocumentLoader {
    private DocumentLoader() {}

    public static List<Document> load(Path folder, int k) throws IOException {
        if (!Files.isDirectory(folder)) {
            throw new IOException("Folder not found: " + folder);
        }
        List<Path> files;
        try (Stream<Path> entries = Files.list(folder)) {
            files = entries
                    .filter(p -> Files.isRegularFile(p) && p.toString().toLowerCase().endsWith(".txt"))
                    .sorted()
                    .toList();
        }
        if (files.isEmpty()) {
            throw new IOException("No .txt files in: " + folder);
        }
        List<Document> documents = new ArrayList<>();
        for (Path file : files) {
            // new String replaces invalid bytes instead of failing on old encodings
            String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            documents.add(new Document(file.getFileName().toString(), text, k));
        }
        return documents;
    }
}
