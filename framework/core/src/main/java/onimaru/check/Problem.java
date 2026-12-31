package onimaru.check;

/** Something about a menu that breaks a style rule. {@code slot} is -1 when it's about the whole menu. */
public record Problem(Rule rule, int slot, String message) {
    public enum Rule { HARD_TO_READ, RAW_COLOR, WRONG_JOB, NO_HINT, HINT_WITHOUT_CLICK, LONG_TITLE, LONG_LINE, EMPTY_ROWS, NAVIGATION }

    @Override public String toString() { return (slot < 0 ? "" : "Slot " + slot + ": ") + message; }
}
