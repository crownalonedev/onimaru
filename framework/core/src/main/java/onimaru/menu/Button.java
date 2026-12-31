package onimaru.menu;

import onimaru.sound.Cue;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** An icon with a name, some details and what clicking it does. The click hints write themselves. */
public final class Button {
    private record Action(String what, Consumer<Click> run) { }

    private final Icon icon;
    private final Map<Click.Kind, Action> actions = new EnumMap<>(Click.Kind.class);
    private Text name = Text.BLANK;
    private Shade shade;
    private List<Text> details = List.of();
    private Cue cue;

    private Button(Icon icon) { this.icon = icon; }

    public static Button of(Icon icon) { return new Button(icon); }
    public static Button of(String icon) { return new Button(Icon.of(icon)); }

    /** The name, in the color of the category it belongs to. Name it before adding details. */
    public Button name(String words, Shade shade) { this.shade = shade; name = Text.name(words, shade); return this; }

    /** A name colored by its job, such as {@link Job#DANGER} for a cancel button. */
    public Button name(String words, Job job) { name = Text.bold(job, words); return this; }

    public Button details(Consumer<Details> write) {
        var d = new Details(shade);
        write.accept(d);
        details = List.copyOf(d.lines());
        return this;
    }

    /** Any click. {@code what} finishes the sentence "Click ...", such as "to browse". */
    public Button onClick(String what, Consumer<Click> run) { return on(Click.Kind.ANY, what, run); }
    public Button onLeft(String what, Consumer<Click> run) { return on(Click.Kind.LEFT, what, run); }
    public Button onRight(String what, Consumer<Click> run) { return on(Click.Kind.RIGHT, what, run); }
    public Button onShift(String what, Consumer<Click> run) { return on(Click.Kind.SHIFT, what, run); }

    /** The sound of a click that doesn't play one itself. Without this it's {@link Cue#CLICK}, or {@link Cue#DENY} for a button that can't be used and says why in red. */
    public Button sound(Cue cue) { this.cue = cue; return this; }

    /** Null when a click should make no sound, such as on something that's only there to read. */
    Cue cue() {
        if (cue != null) return cue;
        return !actions.isEmpty() ? Cue.CLICK : name.has(Job.DANGER) || details.stream().anyMatch(l -> l.has(Job.DANGER)) ? Cue.DENY : null;
    }

    private Button on(Click.Kind kind, String what, Consumer<Click> run) { actions.put(kind, new Action(what, run)); return this; }

    Look.Slot look(Look.Role role) {
        var lines = new ArrayList<Text>();
        lines.add(name);
        lines.addAll(details);
        if (!actions.isEmpty()) lines.add(Text.BLANK);
        actions.forEach((kind, action) -> lines.add(actions.size() == 1
            ? Text.of(Job.ACTION, kind.words() + " " + action.what + "!")
            : Text.of(Job.ACTION, kind.words() + " ").plus(Job.LABEL, action.what)));
        return new Look.Slot(icon, lines, role, actions.keySet());
    }

    Map<Click.Kind, Consumer<Click>> clicks() {
        var out = new EnumMap<Click.Kind, Consumer<Click>>(Click.Kind.class);
        actions.forEach((kind, action) -> out.put(kind, action.run));
        return out;
    }
}
