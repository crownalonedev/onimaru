package onimaru.paper;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import onimaru.hud.Sidebar;
import onimaru.text.Text;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.List;

/** One player's sidebar. Each line is a team whose only member has an invisible name, so a line changes without the others blinking. */
final class Board {
    private final Player player;
    private Scoreboard own, before;
    private Objective objective;
    private Text title;
    private final List<Text> lines = new ArrayList<>();

    Board(Player player) { this.player = player; }

    /** Sends only the lines that changed. Null hides it and gives back the scoreboard from before. */
    void show(Items items, Sidebar sidebar) {
        if (sidebar == null) { hide(); return; }
        boolean fresh = own == null;
        if (fresh) {
            own = player.getServer().getScoreboardManager().getNewScoreboard();
            objective = own.registerNewObjective("onimaru", Criteria.DUMMY, items.text(sidebar.title()));
            try { objective.numberFormat(NumberFormat.blank()); } catch (RuntimeException pretend) { /* MockBukkit can't hide the red numbers */ }
            title = sidebar.title();
        }
        if (!sidebar.title().equals(title)) objective.displayName(items.text(title = sidebar.title()));
        int size = Math.min(Sidebar.MOST, sidebar.lines().size());
        for (int i = 0; i < size; i++) {
            var line = sidebar.lines().get(i);
            if (i < lines.size() && line.equals(lines.get(i))) continue;
            team(i).prefix(items.text(line));
            if (i < lines.size()) { lines.set(i, line); continue; }
            lines.add(line);
            objective.getScore(entry(i)).setScore(Sidebar.MOST - i);
        }
        while (lines.size() > size) { lines.removeLast(); objective.getScore(entry(lines.size())).resetScore(); }
        if (!fresh) return;
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        before = player.getScoreboard();
        player.setScoreboard(own);
    }

    /** Draws everything again next time. */
    void forget() { title = null; lines.replaceAll(l -> null); }

    /** Another plugin may have given the player its own scoreboard since. That one stays. */
    private void hide() {
        if (own == null) return;
        if (player.getScoreboard().equals(own)) player.setScoreboard(before);
        own = null;
        lines.clear();
    }

    private Team team(int line) {
        var team = own.getTeam("onimaru" + line);
        if (team == null) { team = own.registerNewTeam("onimaru" + line); team.addEntry(entry(line)); }
        return team;
    }

    /** A color code on its own takes no room. */
    private static String entry(int line) { return "§" + Integer.toHexString(line); }
}
