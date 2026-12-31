package onimaru.render;

import onimaru.message.Announcement;
import onimaru.text.*;
import org.junit.jupiter.api.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChatTest {
    static GameFiles files;
    static GameFont font;
    static HudPainter painter;

    @BeforeAll static void open() { files = GameFiles.installed("1.21.11"); font = new GameFont(files); painter = new HudPainter(files, Theme.standard()); }
    @AfterAll static void close() throws Exception { files.close(); }

    /** Announcements are centered with these widths, so a wrong one shows. */
    @Test void widthsMatchTheGame() {
        var wrong = new StringBuilder();
        for (int c : (" !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~»«•✔✘★☆❤⚠→←◆").codePoints().toArray()) {
            var letter = Text.of(Job.LABEL, Character.toString(c));
            if (Widths.of(letter) != font.width(letter)) wrong.append(Character.toString(c)).append(" is ").append(font.width(letter)).append(", not ").append(Widths.of(letter)).append("; ");
        }
        assertEquals("", wrong.toString());
    }

    @Test void longMessagesBreakAtSpaces() {
        var line = Text.of(Job.LABEL, "You bought ").plus(Text.name("a very special diamond sword", Shade.AQUA)).plus(Job.LABEL, " for a price that is far too long to fit on one line of chat");
        var lines = painter.wrap(line);
        assertEquals(2, lines.size());
        assertTrue(lines.get(1).plain().startsWith(" "));
        assertEquals(line.plain(), lines.get(0).plain() + lines.get(1).plain());
        for (var l : lines) assertTrue(font.width(l) <= 320);
    }

    @Test void aWordWithoutSpacesStillBreaks() {
        var lines = painter.wrap(Text.of(Job.LABEL, "w".repeat(200)));
        assertTrue(lines.size() > 1);
        for (var l : lines) assertTrue(font.width(l) <= 320);
    }

    @Test void announcementsAreCentered() {
        for (var line : Announcement.of("Double Coins", Shade.GREEN).line("All shops pay double for the next hour.").lines()) {
            var words = line.plain();
            if (words.isBlank()) { assertEquals(Announcement.WIDTH, font.width(line)); continue; }
            int left = (words.length() - words.stripLeading().length()) * 4, right = Announcement.WIDTH - font.width(line);
            assertTrue(Math.abs(left - right) <= 4, words + ": " + left + " and " + right);
            assertEquals(1, painter.wrap(line).size());
        }
    }
}
