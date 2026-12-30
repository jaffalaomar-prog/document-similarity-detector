package similarity;

/** Two documents (by position in the document list) and their Jaccard score. */
public record SimilarityPair(int a, int b, double score) {

    /** Whole percent. Only an exact match shows as 100. */
    public long percent() {
        return score < 1 ? Math.min(99, Math.round(score * 100)) : 100;
    }

    public String label() {
        return label(score);
    }

    public static String label(double score) {
        if (score >= 0.85) return "Near duplicate";
        if (score >= 0.70) return "High";
        if (score >= 0.40) return "Moderate";
        return "Low";
    }
}
