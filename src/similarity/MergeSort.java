package similarity;

import java.util.ArrayList;
import java.util.List;

/** Module 5: merge sort, highest score first. O(n log n), stable, returns a new list. */
public final class MergeSort {
    private MergeSort() {}

    public static List<SimilarityPair> byScore(List<SimilarityPair> pairs) {
        if (pairs.size() <= 1) {
            return new ArrayList<>(pairs);
        }
        int mid = pairs.size() / 2;
        return merge(byScore(pairs.subList(0, mid)), byScore(pairs.subList(mid, pairs.size())));
    }

    private static List<SimilarityPair> merge(List<SimilarityPair> left, List<SimilarityPair> right) {
        List<SimilarityPair> result = new ArrayList<>(left.size() + right.size());
        int i = 0;
        int j = 0;
        while (i < left.size() && j < right.size()) {
            if (left.get(i).score() >= right.get(j).score()) {
                result.add(left.get(i++));
            } else {
                result.add(right.get(j++));
            }
        }
        while (i < left.size()) result.add(left.get(i++));
        while (j < right.size()) result.add(right.get(j++));
        return result;
    }
}
