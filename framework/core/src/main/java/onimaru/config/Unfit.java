package onimaru.config;

/** Something in the file that can't be used, and where. Lines start at 0. */
@SuppressWarnings("serial")
final class Unfit extends Exception {
    final int line;
    final String path;
    /** The plugin's own value must not be used instead, because it may allow more than the owner meant. */
    final boolean closed;

    Unfit(int line, String path, String message) { this(line, path, message, false); }
    Unfit(int line, String path, String message, boolean closed) { super(message, null, false, false); this.line = line; this.path = path; this.closed = closed; }
}
