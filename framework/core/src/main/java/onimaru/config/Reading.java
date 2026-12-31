package onimaru.config;

import onimaru.menu.Icon;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;
import org.yaml.snakeyaml.nodes.Tag;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/** One time that a file is read: what was wrong, and what should be added to it. */
final class Reading {
    private final String file;
    private final List<String> lines;
    private final Function<Icon, String> icons;
    private final List<String> problems = new ArrayList<>();
    /** New lines, by the line they go in front of. */
    private final TreeMap<Integer, StringBuilder> added = new TreeMap<>();
    private final Set<String> explained = new HashSet<>();

    Reading(String file, List<String> lines, Function<Icon, String> icons) {
        this.file = file;
        this.lines = lines;
        this.icons = icons;
        for (var line : lines) if (line.strip().startsWith("# ")) explained.add(line.strip().substring(2));
    }

    void problem(int line, String path, String message) { problems.add(file + ", line " + (line + 1) + (path.isEmpty() ? "" : " (" + path + ")") + ": " + message); }
    List<String> problems() { return problems; }

    /** Why the server doesn't have this item, or null. */
    String icon(Icon icon) { return icons.apply(icon); }

    Writing writing() { return new Writing(explained); }
    void add(int line, String text) { added.computeIfAbsent(Math.min(line, lines.size()), l -> new StringBuilder()).append(text); }
    boolean adds() { return !added.isEmpty(); }

    /** The file with the new lines in it, and nothing else changed. */
    List<String> whole() {
        var out = new ArrayList<String>();
        for (int i = 0; i <= lines.size(); i++) {
            if (added.containsKey(i)) out.addAll(added.get(i).toString().lines().toList());
            if (i < lines.size()) out.add(lines.get(i));
        }
        return out;
    }

    static boolean empty(Node node) { return node instanceof ScalarNode s && s.getTag().equals(Tag.NULL); }

    /** The first line after this value. */
    int after(Node node) {
        return switch (node) {
            case MappingNode m when m.getFlowStyle() != org.yaml.snakeyaml.DumperOptions.FlowStyle.FLOW && !m.getValue().isEmpty() -> {
                var last = m.getValue().getLast();
                yield Math.max(after(last.getKeyNode()), after(last.getValueNode()));
            }
            case SequenceNode s when s.getFlowStyle() != org.yaml.snakeyaml.DumperOptions.FlowStyle.FLOW && !s.getValue().isEmpty() -> after(s.getValue().getLast());
            case ScalarNode s when !s.isPlain() && s.getScalarStyle().getChar() != null && "|>".indexOf(s.getScalarStyle().getChar()) >= 0 -> {
                var end = s.getEndMark();                           // the start of what comes next, or the end of the file
                yield end.getLine() < lines.size() && !lines.get(end.getLine()).isBlank() && end.getColumn() >= lines.get(end.getLine()).length() ? end.getLine() + 1 : end.getLine();
            }
            default -> node.getEndMark().getLine() + 1;
        };
    }
}
