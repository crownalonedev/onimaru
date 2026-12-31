package onimaru.text;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** Finds the word someone meant. */
public final class Words {
    private Words() { }

    /** The most similar word, or null when none is close. A word that only one of them starts with counts as close. */
    public static String closest(String typed, Collection<String> words) {
        var low = typed.toLowerCase(Locale.ROOT);
        if (low.length() >= 2) {
            var starts = words.stream().filter(w -> w.toLowerCase(Locale.ROOT).startsWith(low)).limit(2).toList();
            if (starts.size() == 1) return starts.getFirst();
        }
        String best = null;
        int least = Math.max(1, Math.min(3, typed.length() / 3)) + 1;
        for (var word : words) {
            if (Math.abs(word.length() - typed.length()) >= least) continue;
            int mistakes = mistakes(low, word.toLowerCase(Locale.ROOT));
            if (mistakes < least) { least = mistakes; best = word; }
        }
        return best;
    }

    /** How many letters are missing, extra, wrong or swapped. */
    private static int mistakes(String a, String b) {
        var before = new int[b.length() + 1];
        var last = new int[b.length() + 1];
        var now = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) last[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            now[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                now[j] = Math.min(Math.min(now[j - 1], last[j]) + 1, last[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) now[j] = Math.min(now[j], before[j - 2] + 1);
            }
            var spare = before; before = last; last = now; now = spare;
        }
        return last[b.length()];
    }

    /** "red, blue or green". */
    public static String or(List<String> words) {
        return words.size() == 1 ? words.getFirst() : String.join(", ", words.subList(0, words.size() - 1)) + " or " + words.getLast();
    }
}
