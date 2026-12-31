package onimaru.command;

/** Why a word can't be used, as a sentence for the player. {@code instead} is the word they probably meant, or null. */
@SuppressWarnings("serial")
final class Wrong extends Exception {
    final String instead;

    Wrong(String message, String instead) { super(message, null, false, false); this.instead = instead; }
}
