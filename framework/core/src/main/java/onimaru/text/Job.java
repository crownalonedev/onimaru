package onimaru.text;

/** What a piece of text is for. The theme decides the color, so everything with the same job looks the same. */
public enum Job {
    /** The name of an item or category, in its category's color. */
    NAME,
    /** A heading or bullet, in its category's color. */
    HEADING,
    LABEL, VALUE, MONEY,
    /** What a click does. */
    ACTION,
    /** Closing, canceling, or something that went wrong. */
    DANGER,
    /** Going ahead with something. */
    CONFIRM,
    /** Less important than a label. */
    QUIET,
    /** The plain part of a menu's title. */
    TITLE,
    /** The important part of a menu's title, in its category's dark color. */
    TITLE_NAME,
    /** A color picked by hand. The style checks report it. */
    CUSTOM
}
