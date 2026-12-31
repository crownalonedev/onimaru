package onimaru.text;

/** How wide text is in the game's normal font, close enough to spot lines that are too long. */
public final class Widths {
    private Widths() { }

    public static int of(Text text) {
        return text.parts().stream().mapToInt(p -> p.words().codePoints().map(c -> letter(c) + (p.bold() ? 1 : 0)).sum()).sum();
    }

    private static int letter(int c) {
        return switch (c) {
            case '!', '\'', ',', '.', ':', ';', 'i', '|' -> 2;
            case '`', 'l', '•' -> 3;
            case ' ', '"', '(', ')', '*', 'I', '[', ']', 't', '{', '}' -> 4;
            case '<', '>', 'f', 'k' -> 5;
            case '@', '~', '»', '«', '✔', '✘' -> 7;
            case '★', '☆', '❤', '→', '←' -> 8;
            case '⚠' -> 10;
            default -> 6;
        };
    }
}
