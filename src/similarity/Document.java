package similarity;

import java.util.ArrayList;
import java.util.List;

/**
 * Module 3: a document and its fingerprints.
 *
 * Every run of k consecutive words (a shingle) is hashed with DJB2. The set of
 * unique hashes is the document's fingerprint.
 */
public class Document {
    private final String name;
    private final String text;
    private final int k;
    private final List<Token> tokens;
    private final List<String> shingleHashes = new ArrayList<>();
    private final List<String> fingerprints = new ArrayList<>();
    /** Maps each fingerprint to the first shingle where it appears. */
    private final HashTable<Integer> firstPosition = new HashTable<>();

    public Document(String name, String text, int k) {
        this.name = name;
        this.text = text;
        this.k = k;
        this.tokens = TextPreprocessor.tokenize(text);

        for (int i = 0; i + k <= tokens.size(); i++) {
            StringBuilder shingle = new StringBuilder();
            for (int j = i; j < i + k; j++) {
                shingle.append(tokens.get(j).word()).append(' ');
            }
            String hash = Long.toString(HashTable.djb2(shingle.toString()));
            shingleHashes.add(hash);
            if (!firstPosition.contains(hash)) {
                firstPosition.insert(hash, i);
                fingerprints.add(hash);
            }
        }
    }

    public String name() { return name; }

    public String text() { return text; }

    public int wordCount() { return tokens.size(); }

    /** Unique fingerprints, in the order they first appear. */
    public List<String> fingerprints() { return fingerprints; }

    public boolean hasFingerprint(String hash) { return firstPosition.contains(hash); }

    /** A stretch of text that also appears in another document. */
    public record Passage(int start, int end, int matchStart) {}

    /**
     * Finds the passages this document shares with another one. Overlapping
     * shingles are joined, so a copied sentence comes back as one passage.
     * matchStart is where the passage begins in the other document.
     */
    public List<Passage> passagesSharedWith(Document other) {
        List<Passage> passages = new ArrayList<>();
        int lastToken = -1;
        for (int i = 0; i < shingleHashes.size(); i++) {
            Integer match = other.firstPosition.get(shingleHashes.get(i));
            if (match == null) {
                continue;
            }
            int end = tokens.get(i + k - 1).end();
            if (i <= lastToken) {
                Passage previous = passages.remove(passages.size() - 1);
                passages.add(new Passage(previous.start(), end, previous.matchStart()));
            } else {
                passages.add(new Passage(tokens.get(i).start(), end, other.tokens.get(match).start()));
            }
            lastToken = i + k - 1;
        }
        return passages;
    }
}
