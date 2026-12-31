package onimaru.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Writes settings as text, with comments that explain each thing only the first time. */
final class Writing {
    private static final int WIDE = 100;
    private final StringBuilder out = new StringBuilder();
    private final Set<String> explained;

    Writing(Set<String> explained) { this.explained = explained; }

    Writing line(int indent, String words) { out.append(" ".repeat(words.isEmpty() ? 0 : indent)).append(words).append('\n'); return this; }

    /** A comment, unless the file already has it. */
    Writing comment(int indent, String words) {
        if (words == null || words.isBlank()) return this;
        for (var paragraph : words.strip().split("\n")) {
            var lines = wrap(paragraph.strip(), WIDE - indent);
            if (explained.contains(lines.getFirst())) continue;
            explained.add(lines.getFirst());
            lines.forEach(l -> line(indent, "# " + l));
        }
        return this;
    }

    private static List<String> wrap(String words, int room) {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (var word : words.split(" ")) {
            if (!line.isEmpty() && line.length() + word.length() >= room) { lines.add(line.toString()); line.setLength(0); }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    @Override public String toString() { return out.toString(); }
}
