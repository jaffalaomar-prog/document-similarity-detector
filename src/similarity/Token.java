package similarity;

/** One word, with its position in the original text so it can be highlighted. */
public record Token(String word, int start, int end) {}
