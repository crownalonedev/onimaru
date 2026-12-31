package onimaru.animation;

/** Why an animation is over. Everything it showed is gone by then. */
public enum Ending {
    FINISHED,
    /** The plugin stopped it. */
    CANCELED,
    /** Nobody it was for is on the server anymore. */
    LEFT,
    /** The part of the world it was in isn't loaded anymore, or something else removed what it showed. */
    UNLOADED,
    /** The plugin is stopping. */
    DISABLED,
    /** Something went wrong. The console says what. */
    FAILED
}
