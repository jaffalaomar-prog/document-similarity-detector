package similarity;

import java.util.ArrayList;
import java.util.List;

/** Module 4: compares every pair of documents, then ranks and stores the results. */
public class Analysis {
    private final List<Document> documents;
    private final List<SimilarityPair> ranked;
    private final SimilarityTree tree = new SimilarityTree();

    public Analysis(List<Document> documents) {
        this.documents = List.copyOf(documents);
        List<SimilarityPair> pairs = new ArrayList<>();
        for (int a = 0; a < documents.size(); a++) {
            for (int b = a + 1; b < documents.size(); b++) {
                SimilarityPair pair = new SimilarityPair(a, b, jaccard(documents.get(a), documents.get(b)));
                pairs.add(pair);
                tree.insert(pair);
            }
        }
        ranked = MergeSort.byScore(pairs);
    }

    public List<Document> documents() { return documents; }

    /** Every pair, highest score first. */
    public List<SimilarityPair> ranked() { return ranked; }

    /** Pairs scoring at least the minimum, highest first. */
    public List<SimilarityPair> atLeast(double minimum) { return tree.atLeast(minimum); }

    /** Number of fingerprints the two documents have in common. */
    public static int shared(Document a, Document b) {
        // Walk the smaller set and look each fingerprint up in the larger one
        if (a.fingerprints().size() > b.fingerprints().size()) {
            return shared(b, a);
        }
        int count = 0;
        for (String fingerprint : a.fingerprints()) {
            if (b.hasFingerprint(fingerprint)) count++;
        }
        return count;
    }

    /** Jaccard similarity: |A and B| / |A or B|. */
    public static double jaccard(Document a, Document b) {
        int shared = shared(a, b);
        int union = a.fingerprints().size() + b.fingerprints().size() - shared;
        return union == 0 ? 0 : (double) shared / union;
    }
}
