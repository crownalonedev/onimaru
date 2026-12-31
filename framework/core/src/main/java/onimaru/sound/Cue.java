package onimaru.sound;

/** What a sound is for. The sound set decides how it sounds, so every menu on a server sounds like it belongs. */
public enum Cue {
    /** A menu opened by a command, an NPC or an item. */
    OPEN,
    CLICK,
    /** An amount going up or down. */
    MORE, LESS,
    /** Turning a page. */
    PAGE,
    BACK, CLOSE,
    /** Something worked: bought, claimed, saved. */
    SUCCESS,
    /** Something isn't possible right now. */
    DENY,
    /** News for everyone. */
    ANNOUNCE,
    /** Someone waits for an answer from this player. */
    ASK,
    /** One second of a countdown. */
    TICK,
    /** A big moment: a won game, a rare prize. */
    WIN
}
