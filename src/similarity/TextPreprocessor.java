package similarity;

import java.util.ArrayList;
import java.util.List;

/** Module 2: lowercases text, drops punctuation and digits, and removes stopwords. */
public final class TextPreprocessor {
    private static final List<String> STOPWORDS = List.of(
            "the", "is", "a", "an", "and", "of", "to", "in", "it", "that", "for");

    private TextPreprocessor() {}

    public static List<Token> tokenize(String text) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            if (!isWordCharacter(text.charAt(i))) {
                i++;
                continue;
            }
            int start = i;
            while (i < text.length() && isWordCharacter(text.charAt(i))) {
                i++;
            }
            String word = text.substring(start, i).toLowerCase(java.util.Locale.ROOT);
            if (!STOPWORDS.contains(word)) {
                tokens.add(new Token(word, start, i));
            }
        }
        return tokens;
    }

    /** Letters in any alphabet, plus the accent marks that attach to them. */
    private static boolean isWordCharacter(char c) {
        return Character.isLetter(c) || Character.getType(c) == Character.NON_SPACING_MARK;
    }
}
