package onimaru.config;

import onimaru.menu.Icon;
import onimaru.sound.SoundSet;
import onimaru.text.Color;
import onimaru.text.Shade;
import onimaru.text.Template;
import onimaru.text.Times;
import onimaru.text.Words;
import org.yaml.snakeyaml.DumperOptions.FlowStyle;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** How one type of setting is read from a file and written to it. */
abstract class Kind {
    /** Turns this part of the file into a value. {@code usual} is the plugin's own value for it, or null when the owner made something new. */
    abstract Object read(Node node, Object usual, String path, int indent, Reading in) throws Unfit;
    /** Writes the value behind a key, or behind the "-" of a list. */
    abstract void write(String before, Object value, int indent, Writing out);
    /** It is part of something in a map or list, which can be left out by itself. */
    void inEntry() { }
    /** An explanation for the file, or null. */
    String help() { return null; }

    static Kind of(Type type, Between between, String where) {
        if (type instanceof ParameterizedType p) {
            var inside = p.getActualTypeArguments();
            if (p.getRawType() == List.class) return new Many(of(inside[0], between, where));
            if (p.getRawType() == Map.class) return new Named(key(inside[0], where), of(inside[1], between, where));
            if (p.getRawType() == Optional.class) return new Maybe(of(inside[0], between, where));
        }
        if (type instanceof Class<?> c) {
            if (c.isRecord() && c != Icon.class && c != Shade.class && c != Color.class) return new Group(c, where);
            var one = One.of(c, between);
            if (one != null) return one;
        }
        throw new IllegalArgumentException("The setting " + where + " is a " + type.getTypeName() + ", which can't be in a file. Use numbers, true or false, String, Template, Duration, Icon, Shade, Color, SoundSet, an enum, a record, or a List, Map or Optional of those.");
    }

    private static One key(Type type, String where) {
        var one = type instanceof Class<?> c ? One.of(c, null) : null;
        if (one == null || !(type == String.class || type == Icon.class || ((Class<?>) type).isEnum())) throw new IllegalArgumentException("The names in the map " + where + " must be String, Icon or an enum.");
        return one;
    }

    static String quote(String words) { return "\"" + (words.length() > 40 ? words.substring(0, 40) + "..." : words) + "\""; }
    /** What counts instead of something wrong. Long texts aren't repeated. */
    String instead(Object own) {
        var shown = this instanceof One one ? one.show(own) : "";
        return shown.isEmpty() || shown.startsWith("\"") ? "the plugin's own" : shown;
    }
    static String join(String path, String name) { return path.isEmpty() ? name : path + "." + name; }

    /** One value on one line. */
    static final class One extends Kind {
        private interface Reader { Object read(String words, Object usual, Reading in); }
        private interface Show { String show(Object value); }
        private final Reader reader;
        private final Show show;
        private final String help;

        private One(Reader reader, Show show, String help) { this.reader = reader; this.show = show; this.help = help; }

        static One of(Class<?> c, Between between) {
            var range = between == null ? null : between.most() == Double.MAX_VALUE ? "At least " + plain(between.least()) + "." : plain(between.least()) + " to " + plain(between.most()) + ".";
            if (c == int.class || c == Integer.class) return new One((w, u, in) -> whole(w, between).intValueExact(), String::valueOf, range);
            if (c == long.class || c == Long.class) return new One((w, u, in) -> whole(w, between).longValueExact(), String::valueOf, range);
            if (c == double.class || c == Double.class) return new One((w, u, in) -> number(w, between).doubleValue(), v -> plain((double) v), range);
            if (c == boolean.class || c == Boolean.class) return new One((w, u, in) -> switch (w.toLowerCase(Locale.ROOT)) {
                case "true", "yes", "on" -> true;
                case "false", "no", "off" -> false;
                default -> throw new IllegalArgumentException(quote(w) + " should be true or false.");
            }, String::valueOf, null);
            if (c == String.class) return new One((w, u, in) -> w, v -> text((String) v), null);
            if (c == Template.class) return new One((w, u, in) -> u == null ? Template.loose(w) : ((Template) u).change(w), v -> text(((Template) v).words()), Template.HELP);
            if (c == Duration.class) return new One((w, u, in) -> {
                var time = Times.read(w);
                if (time == null) throw new IllegalArgumentException(quote(w) + " isn't a time. Write it like 30s, 10m, 2h or 1d.");
                return time;
            }, v -> Times.write((Duration) v), "Times look like 30s, 10m, 2h, 1d or 1d12h.");
            if (c == Shade.class) return named(Shade.named(), "color", "Colors: " + Words.or(List.copyOf(Shade.named().keySet())) + ".");
            if (c == SoundSet.class) {
                var sets = new LinkedHashMap<String, SoundSet>();
                sets.put("soft", SoundSet.soft()); sets.put("crystal", SoundSet.crystal()); sets.put("samurai", SoundSet.samurai()); sets.put("silent", SoundSet.silent());
                return named(sets, "sound set", "One of " + Words.or(List.copyOf(sets.keySet())) + ".");
            }
            if (c == Color.class) return new One((w, u, in) -> {
                if (!w.matches("#?[0-9A-Fa-f]{6}")) throw new IllegalArgumentException(quote(w) + " isn't a color. Write it like \"#FF8800\".");
                return Color.hex(w);
            }, v -> text("#" + ((Color) v).hex()), null);
            if (c == Icon.class) return new One((w, u, in) -> {
                var name = w.strip();
                // Capital letters matter in what websites with heads give.
                var icon = name.regionMatches(true, 0, "head:", 0, 5) ? Icon.head(name.substring(5)) : Icon.of(name.toLowerCase(Locale.ROOT).replace(' ', '_'));
                var problem = in.icon(icon);
                if (problem != null) throw new IllegalArgumentException(problem);
                return icon;
            }, v -> {
                var icon = (Icon) v;
                if (icon.count() != 1 || icon.glint()) throw new IllegalArgumentException("The icon " + icon.name() + " has a count or a shine, which can't be in a file. Add those in code.");
                return icon.source().equals("minecraft") ? icon.name() : text(icon.id());
            }, null);
            if (c.isEnum()) {
                var all = new LinkedHashMap<String, Object>();
                for (var e : c.getEnumConstants()) all.put(((Enum<?>) e).name().toLowerCase(Locale.ROOT), e);
                return named(all, "choice", "One of " + Words.or(List.copyOf(all.keySet())) + ".");
            }
            return null;
        }

        private static One named(Map<String, ?> all, String what, String help) {
            return new One((w, u, in) -> {
                var found = all.get(w.strip().toLowerCase(Locale.ROOT).replace(' ', '_'));
                if (found != null) return found;
                var closest = Words.closest(w, all.keySet());
                throw new IllegalArgumentException("There's no " + what + " " + quote(w) + ". " + (closest != null ? "Did you mean " + closest + "?" : "Pick " + Words.or(List.copyOf(all.keySet())) + "."));
            }, v -> all.entrySet().stream().filter(e -> e.getValue().equals(v)).map(Map.Entry::getKey).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("A " + what + " made in code can't be in a file. Use one of the ready ones.")), help);
        }

        private static BigDecimal number(String words, Between between) {
            BigDecimal number;
            try { number = new BigDecimal(words.strip().replace("_", "")); } catch (NumberFormatException no) { throw new IllegalArgumentException(quote(words) + " isn't a number." + (words.contains(",") ? " Leave out the commas." : "")); }
            if (number.precision() - number.scale() > 18) throw new IllegalArgumentException(quote(words) + " is too big.");
            if (between != null && number.doubleValue() < between.least()) throw new IllegalArgumentException(words + " is too low. It must be " + plain(between.least()) + " or more.");
            if (between != null && number.doubleValue() > between.most()) throw new IllegalArgumentException(words + " is too high. It can be " + plain(between.most()) + " at most.");
            return number;
        }

        private static BigDecimal whole(String words, Between between) {
            var number = number(words, between);
            if (number.stripTrailingZeros().scale() > 0) throw new IllegalArgumentException(words + " must be a whole number.");
            return number;
        }

        private static String plain(double number) { return BigDecimal.valueOf(number).stripTrailingZeros().toPlainString(); }

        static String text(String words) { return "\"" + words.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\t", "\\t") + "\""; }

        @Override Object read(Node node, Object usual, String path, int indent, Reading in) throws Unfit {
            if (!(node instanceof ScalarNode scalar)) throw new Unfit(node.getStartMark().getLine(), path, "This should be one value, not a list or a part with more lines.");
            return read(scalar.getValue(), node, usual, path, in);
        }

        Object read(String words, Node node, Object usual, String path, Reading in) throws Unfit {
            try { return reader.read(words, usual, in); } catch (ArithmeticException tooBig) { throw new Unfit(node.getStartMark().getLine(), path, quote(words) + " is too big."); }
            catch (IllegalArgumentException no) { throw new Unfit(node.getStartMark().getLine(), path, no.getMessage()); }
        }

        String show(Object value) { return show.show(value); }
        @Override void write(String before, Object value, int indent, Writing out) { out.line(indent, before + " " + show(value)); }
        @Override String help() { return help; }
    }

    /** Something that can be left out. */
    static final class Maybe extends Kind {
        final Kind inside;
        Maybe(Kind inside) { this.inside = inside; }
        @Override void inEntry() { inside.inEntry(); }
        @Override Object read(Node node, Object usual, String path, int indent, Reading in) throws Unfit { return Optional.of(inside.read(node, usual == null ? null : ((Optional<?>) usual).orElse(null), path, indent, in)); }
        @Override void write(String before, Object value, int indent, Writing out) { if (((Optional<?>) value).isPresent()) inside.write(before, ((Optional<?>) value).get(), indent, out); }
        @Override String help() { return inside.help(); }
    }

    static final class Many extends Kind {
        private final Kind inside;
        Many(Kind inside) { this.inside = inside; inside.inEntry(); }

        @Override Object read(Node node, Object usual, String path, int indent, Reading in) throws Unfit {
            // One value where a list belongs is a list of one.
            var nodes = node instanceof SequenceNode s ? s.getValue() : List.of(node);
            var out = new ArrayList<>();
            for (int i = 0; i < nodes.size(); i++) {
                var where = join(path, String.valueOf(i + 1));
                try {
                    if (Reading.empty(nodes.get(i))) throw new Unfit(nodes.get(i).getStartMark().getLine(), where, "This has no value.");
                    out.add(inside.read(nodes.get(i), sample(usual), where, indent + 2, in));
                } catch (Unfit no) { in.problem(no.line, no.path, no.getMessage() + " Number " + (i + 1) + " in this list is left out."); }
            }
            return Collections.unmodifiableList(out);
        }

        /** Lines of text can use the same names as the plugin's own lines, so those are put together in one. */
        private static Object sample(Object usual) {
            if (!(usual instanceof List<?> list) || list.isEmpty() || !(list.getFirst() instanceof Template first)) return null;
            var names = new StringBuilder();
            for (var line : list) for (var name : ((Template) line).names()) names.append('{').append(name).append('}');
            return first.like(names.toString());
        }

        @Override void write(String before, Object value, int indent, Writing out) {
            var all = (List<?>) value;
            out.line(indent, before + (all.isEmpty() ? " []" : ""));
            for (var one : all) inside.write("-", one, indent + 2, out);
        }
        @Override String help() { return inside.help(); }
    }

    /** Things the owner can add, rename and remove, each with a name. */
    static final class Named extends Kind {
        private final One key;
        private final Kind inside;
        Named(One key, Kind inside) { this.key = key; this.inside = inside; inside.inEntry(); }

        @Override Object read(Node node, Object usual, String path, int indent, Reading in) throws Unfit {
            if (!(node instanceof MappingNode map)) throw new Unfit(node.getStartMark().getLine(), path, "This should have lines under it, each with a name.");
            var out = new LinkedHashMap<>();
            for (var entry : map.getValue()) {
                var name = entry.getKeyNode() instanceof ScalarNode s ? s.getValue() : "?";
                var where = join(path, name);
                int line = entry.getKeyNode().getStartMark().getLine();
                Object called = null, own = null;
                try {
                    called = key.read(name, entry.getKeyNode(), null, where, in);
                    if (out.containsKey(called)) throw new Unfit(line, where, "This name is there twice.");
                    own = usual == null ? null : ((Map<?, ?>) usual).get(called);
                    if (Reading.empty(entry.getValueNode())) throw new Unfit(line, where, "This has no value.");
                    out.put(called, inside.read(entry.getValueNode(), own, where, column(map, indent) + 2, in));
                } catch (Unfit no) {
                    boolean use = own != null && inside instanceof One;            // a record of the plugin's could miss a limit the owner added
                    if (use) out.put(called, own);
                    in.problem(no.line, no.path, no.getMessage() + (use ? " Using " + inside.instead(own) + "." : " " + quote(name) + " is left out."));
                }
            }
            return Collections.unmodifiableMap(out);
        }

        @Override void write(String before, Object value, int indent, Writing out) {
            var all = (Map<?, ?>) value;
            out.line(indent, before + (all.isEmpty() ? " {}" : ""));
            all.forEach((name, one) -> inside.write(name(key.show(name)) + ":", one, indent + 2, out));
        }

        /** Only strange names need quotes. */
        private static String name(String shown) { return shown.matches("\"[A-Za-z][A-Za-z0-9_-]*( [A-Za-z0-9_-]+)*\"") && !shown.matches("(?i)\"(true|false|yes|no|on|off|null|y|n)\"") ? shown.substring(1, shown.length() - 1) : shown; }
        @Override String help() { return inside instanceof Group ? null : inside.help(); }
    }

    static int column(MappingNode map, int otherwise) { return map.getValue().isEmpty() ? otherwise : map.getValue().getFirst().getKeyNode().getStartMark().getColumn(); }

    /** A record: a fixed set of settings. */
    static final class Group extends Kind {
        private record Part(String name, RecordComponent from, Kind kind, String about) { }
        private final Class<?> type;
        private final List<Part> parts = new ArrayList<>();
        private boolean entry;

        Group(Class<?> type, String where) {
            this.type = type;
            for (var c : type.getRecordComponents()) {
                var name = c.getName().replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(Locale.ROOT);
                c.getAccessor().setAccessible(true);
                var about = c.getAnnotation(About.class);
                parts.add(new Part(name, c, Kind.of(c.getGenericType(), c.getAnnotation(Between.class), join(where, name)), about == null ? null : about.value()));
            }
        }

        @Override void inEntry() { entry = true; parts.forEach(p -> p.kind.inEntry()); }

        private static Object get(Part part, Object from) {
            try { return part.from.getAccessor().invoke(from); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }

        @Override Object read(Node node, Object usual, String path, int indent, Reading in) throws Unfit {
            int line = node == null ? 0 : node.getStartMark().getLine();
            boolean nothing = node == null || Reading.empty(node);
            if (!nothing && !(node instanceof MappingNode)) throw new Unfit(line, path, "This should have lines under it: " + Words.or(parts.stream().map(Part::name).toList()).replace(" or ", " and ") + ".", true);
            var map = nothing ? null : (MappingNode) node;
            var found = new LinkedHashMap<String, NodeTuple>();
            if (map != null) for (var entry : map.getValue()) {
                var name = entry.getKeyNode() instanceof ScalarNode s ? s.getValue() : "?";
                if (found.putIfAbsent(name, entry) != null) in.problem(entry.getKeyNode().getStartMark().getLine(), join(path, name), "This is there twice. Only the first one counts.");
            }
            var values = new Object[parts.size()];
            var missing = new ArrayList<Part>();
            var without = new ArrayList<Part>();               // left out on purpose, or misspelled
            for (int i = 0; i < values.length; i++) {
                var part = parts.get(i);
                var entry = found.remove(part.name);
                var own = usual == null ? null : get(part, usual);
                if (entry == null) {
                    if (part.kind instanceof Maybe) { values[i] = Optional.empty(); without.add(part); }
                    else { values[i] = own; missing.add(part); }
                    continue;
                }
                values[i] = read(part, entry, own, join(path, part.name), map == null ? indent : column(map, indent), in);
            }
            for (var name : found.keySet()) {
                int at = found.get(name).getKeyNode().getStartMark().getLine();
                var closest = Words.closest(name, Stream.concat(missing.stream(), without.stream()).map(Part::name).toList());
                // It may be a limit the owner wanted, such as a permission. Without it this could allow more than they meant.
                var limits = without.stream().filter(p -> closest == null ? entry : p.name.equals(closest)).toList();
                if (!limits.isEmpty()) {
                    var message = "There's no setting with this name. " + (closest != null ? "Did you mean " + closest + "?" : "What can be here too: " + String.join(", ", limits.stream().map(Part::name).toList()) + ".");
                    for (var limit : limits) {
                        var own = usual == null ? null : (Optional<?>) get(limit, usual);
                        if (own == null || own.isEmpty()) throw new Unfit(at, join(path, name), message, true);
                        values[parts.indexOf(limit)] = own;
                        without.remove(limit);
                        message += " Until then " + limit.name + " is the plugin's own.";
                    }
                    in.problem(at, join(path, name), message);
                    continue;
                }
                var meant = missing.stream().filter(p -> usual != null && p.name.equals(closest)).findFirst();
                meant.ifPresent(missing::remove);             // it's there, only misspelled
                in.problem(at, join(path, name), "There's no setting with this name." + (closest != null ? " Did you mean " + closest + "?" : "") + meant.map(p -> " Until then " + closest + " is " + p.kind.instead(get(p, usual)) + ".").orElse(""));
            }
            if (usual == null && !missing.isEmpty()) throw new Unfit(line, path, "It needs " + Words.or(missing.stream().map(Part::name).toList()).replace(" or ", " and ") + ".");
            boolean room = map != null ? map.getFlowStyle() != FlowStyle.FLOW : !(node instanceof ScalarNode s) || s.getValue().isEmpty();     // not after {…} or ~
            if (!missing.isEmpty() && room) add(missing, usual, map, node, path, indent, in);
            return make(values, line, path);
        }

        private Object read(Part part, NodeTuple entry, Object own, String path, int column, Reading in) throws Unfit {
            var node = entry.getValueNode();
            try {
                if (Reading.empty(node) && !(part.kind instanceof Group && own != null)) {
                    throw new Unfit(entry.getKeyNode().getStartMark().getLine(), path, "This has no value." + (part.kind instanceof Maybe ? " Remove the line if you don't need it." : ""));
                }
                return part.kind.read(node, own, path, column + 2, in);
            } catch (Unfit no) {
                if (own == null || no.closed) throw no;
                if (own.equals(Optional.empty())) throw new Unfit(no.line, no.path, no.getMessage(), true);
                in.problem(no.line, no.path, no.getMessage() + " Using " + part.kind.instead(own) + ".");
                return own;
            }
        }

        private void add(List<Part> missing, Object usual, MappingNode map, Node node, String path, int indent, Reading in) {
            int column = map == null ? indent : column(map, indent), line = map != null ? in.after(map) : node == null ? Integer.MAX_VALUE : node.getStartMark().getLine() + 1;
            var out = in.writing();
            for (var part : missing) { if (path.isEmpty()) out.line(0, ""); write(part, usual, column, out); }
            in.add(line, out.toString());
        }

        private Object make(Object[] values, int line, String path) throws Unfit {
            try {
                var constructor = type.getDeclaredConstructor(Arrays.stream(type.getRecordComponents()).map(RecordComponent::getType).toArray(Class<?>[]::new));
                constructor.setAccessible(true);
                return constructor.newInstance(values);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof IllegalArgumentException no) throw new Unfit(line, path, no.getMessage(), true);     // the plugin's own record would lose what the owner did set
                throw new IllegalStateException(e.getCause());
            } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }

        private static void write(Part part, Object from, int indent, Writing out) {
            var value = get(part, from);
            if (value == null) throw new IllegalArgumentException("The setting " + part.name + " has no value of its own. Give it one, or make it an Optional.");
            if (value.equals(Optional.empty())) return;
            out.comment(indent, part.about).comment(indent, part.kind.help());
            part.kind.write(part.name + ":", value, indent, out);
        }

        @Override void write(String before, Object value, int indent, Writing out) {
            if (before.equals("-")) {                   // the first line of a list's part stands behind its dash
                out.line(indent, "-");
                for (var part : parts) write(part, value, indent + 2, out);
                return;
            }
            out.line(indent, before);
            for (var part : parts) write(part, value, indent + 2, out);
        }

        /** The whole file. */
        void write(Object value, Writing out) {
            var about = type.getAnnotation(About.class);
            if (about != null) out.comment(0, about.value());
            for (var part : parts) { out.line(0, ""); write(part, value, 0, out); }
        }
    }
}
