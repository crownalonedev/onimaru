package onimaru.command;

/** One word offered while typing. {@code about} shows when the mouse is on it, and may be empty. */
public record Suggestion(String word, String about) { }
