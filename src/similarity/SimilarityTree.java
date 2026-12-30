package similarity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Module 6: binary search tree keyed by score. It answers "which pairs score at
 * least x?" without looking at every pair: subtrees below x are skipped.
 *
 * Pairs with equal scores share a node. Unrelated documents all score 0, so
 * giving each its own node would turn the tree into a long chain.
 */
public class SimilarityTree {
    private static class Node {
        final double score;
        final List<SimilarityPair> pairs = new ArrayList<>(1);
        Node left;
        Node right;

        Node(SimilarityPair pair) {
            score = pair.score();
            pairs.add(pair);
        }
    }

    private Node root;

    public void insert(SimilarityPair pair) {
        if (root == null) {
            root = new Node(pair);
            return;
        }
        Node current = root;
        while (true) {
            if (pair.score() == current.score) {
                current.pairs.add(pair);
                return;
            }
            boolean goLeft = pair.score() < current.score;
            Node next = goLeft ? current.left : current.right;
            if (next == null) {
                if (goLeft) current.left = new Node(pair);
                else current.right = new Node(pair);
                return;
            }
            current = next;
        }
    }

    /** Pairs scoring at least the minimum, highest first (reverse in-order traversal). */
    public List<SimilarityPair> atLeast(double minimum) {
        List<SimilarityPair> result = new ArrayList<>();
        Deque<Node> stack = new ArrayDeque<>();
        Node current = root;
        while (current != null || !stack.isEmpty()) {
            while (current != null) {
                stack.push(current);
                current = current.right;
            }
            Node node = stack.pop();
            if (node.score < minimum) {
                break; // everything still to visit is lower
            }
            result.addAll(node.pairs);
            current = node.left;
        }
        return result;
    }
}
