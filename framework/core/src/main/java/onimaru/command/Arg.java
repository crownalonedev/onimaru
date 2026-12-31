package onimaru.command;

import onimaru.menu.Details;
import onimaru.menu.Viewer;
import onimaru.text.Times;
import onimaru.text.Words;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

/** One thing a player types after a command. Keep it in a variable: {@code c.get(amount)} gives what was typed, already checked. */
public final class Arg<T> {
    private interface Reader<T> { T read(String typed, Call soFar) throws Wrong; }

    private static final Pattern NUMBER = Pattern.compile("(-?)\\$?(\\d{1,3}(?:,\\d{3})+|\\d{1,15})?(\\.\\d{1,15})?([kmb]?)");

    private final String name;
    private final Reader<T> reader;
    private final Function<Call, List<Suggestion>> options;
    private final boolean rest;
    private final String none;

    private Arg(String name, Reader<T> reader, Function<Call, List<Suggestion>> options, boolean rest) { this(name, reader, options, rest, null); }

    private Arg(String name, Reader<T> reader, Function<Call, List<Suggestion>> options, boolean rest, String none) {
        if (!name.matches("[a-z][a-z ]*")) throw new IllegalArgumentException("\"" + name + "\" can't name an argument. Players read it, so use a plain word such as amount.");
        this.name = name;
        this.reader = reader;
        this.options = options;
        this.rest = rest;
        this.none = none;
    }

    /** Someone who is online. */
    public static Arg<Viewer> player(String name) { return player(name, true); }
    /** Someone who is online, but not the one typing. */
    public static Arg<Viewer> otherPlayer(String name) { return player(name, false); }

    private static Arg<Viewer> player(String name, boolean self) {
        Function<Call, List<Viewer>> all = c -> c.players().stream().filter(p -> self || c.fromConsole() || !p.id().equals(c.viewer().id())).toList();
        return new Arg<>(name, (typed, call) -> {
            for (var p : all.apply(call)) if (p.name().equalsIgnoreCase(typed)) return p;
            if (!self && !call.fromConsole() && call.viewer().name().equalsIgnoreCase(typed)) throw new Wrong("You can't pick yourself.", null);
            throw new Wrong(quote(typed) + " isn't online.", Words.closest(typed, all.apply(call).stream().map(Viewer::name).toList()));
        }, c -> all.apply(c).stream().map(p -> new Suggestion(p.name(), "")).toList(), false);
    }

    /** A whole number. Players can also type 1,000 or 5k. */
    public static Arg<Integer> whole(String name, int least, int most) {
        return new Arg<>(name, (typed, call) -> {
            var number = number(name, typed, least, most);
            if (number.stripTrailingZeros().scale() > 0) throw new Wrong("The " + name + " must be a whole number.", null);
            return number.intValueExact();
        }, c -> numbers(least, most), false);
    }

    /** An amount of money, with cents. Players can also type $1,000 or 2.5k. */
    public static Arg<Double> money(String name, double least, double most) {
        return new Arg<>(name, (typed, call) -> number(name, typed, least, most).setScale(2, RoundingMode.DOWN).doubleValue(), c -> numbers((long) Math.ceil(least), (long) most), false);
    }

    private static BigDecimal number(String name, String typed, double least, double most) throws Wrong {
        var m = NUMBER.matcher(typed.toLowerCase(Locale.ROOT));
        if (!m.matches() || m.group(2) == null && m.group(3) == null) throw new Wrong(quote(typed) + " isn't a number.", null);
        var number = new BigDecimal(m.group(1) + (m.group(2) == null ? "0" : m.group(2).replace(",", "")) + (m.group(3) == null ? "" : m.group(3)))
            .scaleByPowerOfTen(switch (m.group(4)) { case "k" -> 3; case "m" -> 6; case "b" -> 9; default -> 0; });
        if (number.compareTo(BigDecimal.valueOf(least)) < 0) throw new Wrong("The " + name + " must be " + show(least) + " or more.", null);
        if (number.compareTo(BigDecimal.valueOf(most)) > 0) throw new Wrong("The " + name + " can be " + show(most) + " at most.", null);
        return number;
    }

    private static List<Suggestion> numbers(long least, long most) {
        var about = most >= Integer.MAX_VALUE ? show(least) + " or more" : show(least) + " to " + show(most);
        var out = new ArrayList<Suggestion>();
        out.add(new Suggestion(String.valueOf(least), about));
        for (long n = 10; n <= most && out.size() < 4; n *= 10) if (n > least) out.add(new Suggestion(String.valueOf(n), about));
        return out;
    }

    private static String show(double number) { return new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(number); }

    /** A length of time, such as 10m, 2h or 1d12h. */
    public static Arg<Duration> time(String name, Duration most) {
        return new Arg<>(name, (typed, call) -> {
            var time = Times.read(typed);
            if (time == null) throw new Wrong(quote(typed) + " isn't a time. Write it like 10m, 2h or 1d.", null);
            if (time.isZero()) throw new Wrong("The " + name + " must be longer than that.", null);
            if (time.compareTo(most) > 0) throw new Wrong("The " + name + " can be " + Details.time(most) + " at most.", null);
            return time;
        }, c -> List.of(new Suggestion("30s", "30 seconds"), new Suggestion("10m", "10 minutes"), new Suggestion("1h", "1 hour"), new Suggestion("1d", "1 day")), false);
    }

    /** One of a few things, such as a kit. Names with spaces are typed with _ instead. The collection is read again each time. */
    public static <T> Arg<T> choice(String name, Collection<T> things, Function<T, String> called) { return choice(name, c -> things, called); }
    public static Arg<String> choice(String name, String... words) { return choice(name, List.of(words), w -> w); }

    /** One of a list that depends on who types, such as {@code c -> homes.of(c.viewer().id())}, or on what was typed before it, such as {@code c -> homes.of(c.get(owner).id())}. */
    public static <T> Arg<T> choice(String name, Function<Call, ? extends Collection<T>> things, Function<T, String> called) {
        return new Arg<>(name, (typed, call) -> {
            var all = things.apply(call);
            var one = typed.length() > 256 ? typed : oneWord(typed);         // in a box people type the spaces
            for (var thing : all) if (oneWord(called.apply(thing)).equals(one)) return thing;
            if (all.isEmpty()) throw new Wrong(null, null);
            var words = all.stream().map(t -> oneWord(called.apply(t))).toList();
            var closest = Words.closest(typed, words);
            throw new Wrong("There's no " + quote(typed) + "." + (closest != null ? "" : words.size() <= 5 ? " Pick " + Words.or(words) + "." : " Press Tab to see every " + name + "."), closest);
        }, c -> things.apply(c).stream().map(t -> { var full = called.apply(t); return new Suggestion(oneWord(full), full.contains(" ") ? full : ""); }).toList(), false);
    }

    /** Someone can type a whole book, and it shouldn't come back at them. */
    static String quote(String typed) { return "\"" + (typed.length() > 20 ? typed.substring(0, 20) + "..." : typed) + "\""; }

    private static String oneWord(String name) { return name.strip().replaceAll("\\s+", "_").toLowerCase(Locale.ROOT); }

    /** Any one word, such as the name of someone who may be offline. */
    public static Arg<String> word(String name) { return new Arg<>(name, (typed, call) -> typed, c -> List.of(), false); }
    /** Everything up to the end, with spaces. Always the last one. */
    public static Arg<String> text(String name) { return new Arg<>(name, (typed, call) -> typed, c -> List.of(), true); }

    /** Offers these words while typing. Others are still fine, unlike with {@code choice}. */
    public Arg<T> suggest(Function<Call, ? extends Collection<String>> words) {
        return new Arg<>(name, reader, c -> words.apply(c).stream().map(w -> new Suggestion(w, "")).toList(), rest, none);
    }

    /** What to say when a {@code choice} has nothing to pick from, such as "You have no homes. Use /sethome first." */
    public Arg<T> ifNone(String message) { return new Arg<>(name, reader, options, rest, message); }

    /** What players call it, such as "amount". */
    public String name() { return name; }

    /** Reads something typed outside a command, such as in a box. The message of the exception is for the player. */
    public T read(String typed, Caller caller) {
        try { return read(typed, new Call(caller, Map.of())); } catch (Wrong wrong) { throw new IllegalArgumentException(wrong.getMessage() + (wrong.instead == null ? "" : " Did you mean " + wrong.instead + "?")); }
    }

    boolean rest() { return rest; }
    List<Suggestion> options(Call soFar) { return options.apply(soFar); }
    T read(String typed, Call soFar) throws Wrong {
        try { return reader.read(typed, soFar); } catch (Wrong wrong) {
            if (wrong.getMessage() != null) throw wrong;
            throw new Wrong(none != null ? none : "There's no " + name + " to pick yet.", null);
        }
    }
}
