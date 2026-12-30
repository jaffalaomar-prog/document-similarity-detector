package similarity;

import java.util.List;

/** Plain-text results for the console. */
final class Report {
    private Report() {}

    static String table(Analysis analysis, List<SimilarityPair> pairs) {
        StringBuilder out = new StringBuilder();
        for (SimilarityPair pair : pairs) {
            out.append(String.format("%n  %3d%%  %-15s %s  |  %s", pair.percent(), pair.label(),
                    analysis.documents().get(pair.a()).name(), analysis.documents().get(pair.b()).name()));
        }
        return out.toString();
    }
}
