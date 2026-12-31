package onimaru.command;

import onimaru.menu.Screen;
import onimaru.text.Job;
import onimaru.text.Text;
import onimaru.text.Widths;
import onimaru.text.Words;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** A command: what players type, what it needs, and what it does. Wrong input is explained before your code runs. */
public final class Command {
    private record Word(String text, int start, int end) { }
    /** The command or subcommand that was typed, and where its arguments start. */
    private record Found(Command command, String path, int next, boolean allowed) { }

    private static final int MOST = 50;
    private static final Pattern WORD = Pattern.compile("\\S+");

    private final String name, about;
    private final List<String> aliases = new ArrayList<>();
    private final List<Arg<?>> args = new ArrayList<>();
    private final List<Command> subs = new ArrayList<>();
    private int needed;
    private String permission;
    private boolean console;
    private Consumer<Call> run;

    private Command(String name, String about) {
        this.name = named(name);
        this.about = about;
    }

    private static String named(String name) {
        if (!name.matches("[a-z0-9_-]+")) throw new IllegalArgumentException("\"" + name + "\" can't be a command. Use lowercase letters, without the /.");
        return name;
    }

    /** {@code about} is one short sentence, such as "Send someone money." */
    public static Command of(String name, String about) { return new Command(name, about); }

    public Command aliases(String... names) { for (var n : names) aliases.add(named(n)); return this; }
    /** Players without it don't see the command at all. */
    public Command permission(String permission) { this.permission = permission; return this; }
    /** Lets the server's console use it too. */
    public Command console() { console = true; return this; }

    /** What must be typed after it, in order. */
    public Command with(Arg<?>... needed) {
        if (args.size() > this.needed) throw new IllegalArgumentException("In /" + name + ", with(...) comes before maybe(...).");
        for (var arg : needed) add(arg);
        this.needed = args.size();
        return this;
    }
    /** What can be typed after that, or left out. */
    public Command maybe(Arg<?>... more) { for (var arg : more) add(arg); return this; }

    private void add(Arg<?> arg) {
        if (!args.isEmpty() && args.getLast().rest()) throw new IllegalArgumentException("In /" + name + ", nothing can come after the text <" + args.getLast().name() + ">.");
        if (args.stream().anyMatch(a -> a.name().equals(arg.name()))) throw new IllegalArgumentException("/" + name + " has two arguments called " + arg.name() + ".");
        args.add(arg);
    }

    public Command runs(Consumer<Call> run) { this.run = run; return this; }
    public Command opens(Screen screen) { return runs(c -> c.open(screen)); }

    /** A command inside this one, such as give in /coins give. Without {@code runs}, typing only /coins lists them. */
    public Command sub(Command sub) { subs.add(sub); return this; }

    public String name() { return name; }
    public String about() { return about; }
    public List<String> aliases() { return List.copyOf(aliases); }
    /** The permission it needs, or null. */
    public String permission() { return permission; }
    /** Whether anything can follow the command itself. */
    public boolean takesWords() { return !args.isEmpty() || !subs.isEmpty(); }
    /** What can follow it, such as {@code <player> <amount>}, or {@code <command>} when it has subcommands. */
    public String takes() { return subs.isEmpty() || !args.isEmpty() ? takes(0) : "<command>"; }

    /** The same without brackets, one name for each. */
    public List<String> names() { return subs.isEmpty() || !args.isEmpty() ? args.stream().map(Arg::name).toList() : List.of("command"); }

    private String takes(int from) {
        var out = new ArrayList<String>();
        for (int i = from; i < args.size(); i++) out.add(i < needed ? "<" + args.get(i).name() + ">" : "[" + args.get(i).name() + "]");
        return String.join(" ", out);
    }

    /** Runs a line such as {@code pay Steve 50}, or tells the caller what's wrong with it. */
    public void run(Caller caller, String line) {
        var words = words(line);
        var found = find(caller, words, words.size());
        found.command.run(caller, line, words, found);
    }

    private void run(Caller caller, String line, List<Word> words, Found found) {
        var path = found.path;
        int next = found.next;
        if (!found.allowed) { deny(caller, "You don't have permission to use " + path + "."); return; }
        boolean more = next < words.size();
        if (!subs.isEmpty() && (run == null || more && args.isEmpty())) {
            if (!more || words.get(next).text.equalsIgnoreCase("help")) { help(caller, path); return; }
            var typed = words.get(next);
            var close = Words.closest(typed.text, allowed(caller).map(s -> s.name).toList());
            deny(caller, "There's no " + path + " " + (typed.text.length() > 20 ? typed.text.substring(0, 20) + "..." : typed.text) + ".", close, fix(path, words, next, next, close, line));
            return;
        }
        if (run == null) throw new IllegalStateException(path + " does nothing. Give it runs(...), opens(...) or sub(...).");
        if (caller.viewer() == null && !console) { deny(caller, "Only players can use " + path + "."); return; }

        Map<Arg<?>, Object> values = new IdentityHashMap<>();
        var call = new Call(caller, values);
        for (int i = 0; i < args.size(); i++) {
            var arg = args.get(i);
            int at = next + i;
            if (at >= words.size()) {
                if (i >= needed) break;
                var typed = path + typed(words, next);
                caller.receiver().deny(Text.of(Job.DANGER, "Add the " + arg.name() + ": ").plus(usage(typed + " " + takes(i), typed + " ")));
                return;
            }
            try { values.put(arg, arg.read(arg.rest() ? line.substring(words.get(at).start).strip() : words.get(at).text, call)); } catch (Wrong wrong) {
                deny(caller, wrong.getMessage(), wrong.instead, fix(path, words, next, at, wrong.instead, line));
                return;
            }
        }
        if (words.size() > next + args.size() && (args.isEmpty() || !args.getLast().rest())) {
            caller.receiver().deny(Text.of(Job.DANGER, "That's too many words. Use ").plus(usage((path + " " + takes(0)).strip(), path + (args.isEmpty() ? "" : " "))).plus(Job.DANGER, "."));
            return;
        }
        run.accept(call);
    }

    /** What to offer for the last word of an unfinished line, best first. */
    public List<Suggestion> suggest(Caller caller, String line) {
        var words = words(line);
        int done = line.isEmpty() || Character.isWhitespace(line.charAt(line.length() - 1)) ? words.size() : words.size() - 1;
        if (done < 1) return List.of();
        var found = find(caller, words, done);
        if (!found.allowed || caller.viewer() == null && !found.command.console && found.command.subs.isEmpty()) return List.of();
        return found.command.offers(caller, words, found.next, done, done < words.size() ? words.get(done).text.toLowerCase(Locale.ROOT) : "");
    }

    private List<Suggestion> offers(Caller caller, List<Word> words, int next, int done, String start) {
        var all = new ArrayList<Suggestion>();
        int at = done - next;
        Map<Arg<?>, Object> values = new IdentityHashMap<>();
        var call = new Call(caller, values);
        for (int i = 0; i < at && i < args.size(); i++) try { values.put(args.get(i), args.get(i).read(words.get(next + i).text, call)); } catch (Wrong wrong) { return List.of(); }
        if (at == 0) allowed(caller).forEach(s -> all.add(new Suggestion(s.name, s.about)));
        if (at < args.size()) all.addAll(args.get(at).options(call));
        var first = all.stream().filter(s -> s.word().toLowerCase(Locale.ROOT).startsWith(start));
        if (!start.isEmpty()) first = first.sorted(Comparator.comparingInt(s -> s.word().length()));        // diamond before diamond_axe
        var then = start.length() < 2 ? Stream.<Suggestion>of() : all.stream().filter(s -> s.word().toLowerCase(Locale.ROOT).contains("_" + start));
        return Stream.concat(first, then).limit(MOST).toList();
    }

    private Stream<Command> allowed(Caller caller) { return subs.stream().filter(s -> s.permission == null || caller.may(s.permission)); }

    private Found find(Caller caller, List<Word> words, int count) {
        var command = this;
        var path = "/" + name;
        boolean allowed = permission == null || caller.may(permission);
        int next = 1;
        for (; next < count; next++) {
            var typed = words.get(next).text;
            var sub = command.subs.stream().filter(s -> s.name.equalsIgnoreCase(typed) || s.aliases.stream().anyMatch(typed::equalsIgnoreCase)).findFirst();
            if (sub.isEmpty()) break;
            command = sub.get();
            path += " " + command.name;
            allowed &= command.permission == null || caller.may(command.permission);
        }
        return new Found(command, path, next, allowed);
    }

    private void help(Caller caller, String path) {
        var lines = new ArrayList<Text>();
        if (run != null) lines.addAll(line(path, this));
        allowed(caller).forEach(s -> lines.addAll(line(path + " " + s.name, s)));
        caller.receiver().tell(Text.of(Job.LABEL, about), lines);
    }

    private static List<Text> line(String path, Command command) {
        var usage = usage((path + " " + command.takes()).strip(), path + (command.takesWords() ? " " : "")).hover(Text.of(Job.LABEL, command.about), Text.of(Job.ACTION, "Click to write!"));
        var full = usage.plus(Job.LABEL, "  " + command.about);
        return Widths.of(full) > 300 ? List.of(usage, Text.of(Job.LABEL, "  " + command.about)) : List.of(full);
    }

    private static Text usage(String shown, String written) { return Text.of(Job.VALUE, shown).suggests(written); }

    private static void deny(Caller caller, String message) { caller.receiver().deny(Text.of(Job.DANGER, message)); }

    private static void deny(Caller caller, String message, String instead, String fixed) {
        if (instead == null) { deny(caller, message); return; }
        caller.receiver().deny(Text.of(Job.DANGER, message + " Did you mean ").plus(Text.of(Job.VALUE, instead).hover(Text.of(Job.VALUE, fixed), Text.of(Job.ACTION, "Click to write!")).suggests(fixed)).plus(Job.DANGER, "?"));
    }

    /** The same line with one word replaced. */
    private static String fix(String path, List<Word> words, int next, int wrong, String instead, String line) {
        if (instead == null) return null;
        var before = words.subList(next, wrong).stream().map(w -> " " + w.text).collect(Collectors.joining());
        return path + before + " " + instead + line.substring(words.get(wrong).end).stripTrailing();
    }

    private static String typed(List<Word> words, int from) { return words.stream().skip(from).map(w -> " " + w.text).collect(Collectors.joining()); }

    private static List<Word> words(String line) { return WORD.matcher(line).results().map(m -> new Word(m.group(), m.start(), m.end())).toList(); }
}
