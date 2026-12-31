package onimaru.menu;

import onimaru.text.Text;

import java.util.List;

/** One click on a button. */
public record Click(Viewer viewer, Kind kind, int page) {
    public enum Kind {
        ANY("Click"), LEFT("Left-click"), RIGHT("Right-click"), SHIFT("Shift-click");

        private final String words;
        Kind(String words) { this.words = words; }
        public String words() { return words; }
    }

    public void open(Screen screen) { viewer.open(screen); }
    public void refresh() { viewer.refresh(); }
    /** It worked: says so and plays the happy sound. */
    public void success(Text message) { viewer.success(message); }
    /** It didn't work: says why and plays the sound for that. */
    public void deny(Text message) { viewer.deny(message); }
    public void close() { viewer.close(); }
    /** Asks them to type something. Items they put in this menu wait safely, so take them once there is an answer. */
    public void ask(Ask<?> ask) { viewer.ask(ask); }
    /** Takes everything they put in this menu. Count what comes out of here, not what was drawn: they may have changed it just now. */
    public List<Thing> take() { return viewer.take(); }
    public <T> T as(Class<T> type) { return viewer.as(type); }
}
