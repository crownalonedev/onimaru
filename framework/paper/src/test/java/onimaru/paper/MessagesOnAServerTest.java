package onimaru.paper;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import onimaru.message.*;
import onimaru.sound.Cue;
import onimaru.text.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MessagesOnAServerTest {
    ServerMock server;
    PlayerMock steve, alex;
    Onimaru onimaru;

    @BeforeEach void start() { server = MockBukkit.mock(); steve = server.addPlayer(); alex = server.addPlayer(); onimaru = Onimaru.start(MockBukkit.createMockPlugin()); }
    @AfterEach void stop() { MockBukkit.unmock(); }

    static String words(Component c) { return c == null ? null : PlainTextComponentSerializer.plainText().serialize(c); }

    @Test void theTagGoesInFront() {
        onimaru.viewer(steve).tell(Text.of(Job.LABEL, "Hello"));
        onimaru.tag("Shop", Shade.ORANGE);
        onimaru.viewer(steve).tell(Text.of(Job.LABEL, "Hello"));
        assertEquals("Hello", words(steve.nextComponentMessage()));
        assertEquals("Shop » Hello", words(steve.nextComponentMessage()));
        assertNull(alex.nextComponentMessage());
    }

    @Test void everyoneMeansWhoeverIsOnlineThen() {
        var everyone = onimaru.everyone();
        var late = server.addPlayer();
        everyone.success(Text.of(Job.LABEL, "Hi"));
        for (var p : List.of(steve, alex, late)) {
            assertEquals("Hi", words(p.nextComponentMessage()));
            assertFalse(p.getHeardSounds().isEmpty());
        }
        onimaru.all(List.of(alex)).tell(Text.of(Job.LABEL, "Team"));
        assertNull(steve.nextComponentMessage());
        assertEquals("Team", words(alex.nextComponentMessage()));
    }

    @Test void anAnnouncementIsOneMessage() {
        onimaru.tag("Shop", Shade.ORANGE).everyone().announce(Announcement.of("Event", Shade.PINK).line("It starts now."));
        var said = words(steve.nextComponentMessage());
        assertEquals(4, said.split("\n").length);
        assertFalse(said.contains("Shop"));
        assertNull(steve.nextComponentMessage());
    }

    @Test void titles() {
        var shown = new ArrayList<net.kyori.adventure.title.Title>();
        var kim = new PlayerMock(server, "Kim") { @Override public void showTitle(net.kyori.adventure.title.Title title) { shown.add(title); } };
        server.addPlayer(kim);
        onimaru.viewer(kim).title(Title.of("Level Up", Shade.GREEN).under("Level 5").sound(Cue.SUCCESS));
        assertEquals(1, shown.size());
        assertEquals("Level Up", words(shown.getFirst().title()));
        assertEquals("Level 5", words(shown.getFirst().subtitle()));
        assertEquals(Duration.ofMillis(2500), shown.getFirst().times().stay());
        assertFalse(kim.getHeardSounds().isEmpty());
    }

    @Test void wordsKeepTheirHoverAndClick() {
        var made = onimaru.component(Text.of(Job.VALUE, "play.example.com").copies("play.example.com"));
        var part = made.children().isEmpty() ? made : made.children().getFirst();
        assertEquals(net.kyori.adventure.text.event.ClickEvent.Action.COPY_TO_CLIPBOARD, part.clickEvent().action());
        assertNotNull(part.hoverEvent());
        assertThrows(IllegalArgumentException.class, () -> Text.link("Site", "javascript:alert(1)"));
    }

    @Test void soundsAreAttachedToThePlayerSoTheyStayInTheMiddle() {
        var attached = new ArrayList<net.kyori.adventure.sound.Sound>();
        var kim = new PlayerMock(server, "Kim") {
            @Override public void playSound(net.kyori.adventure.sound.Sound sound, net.kyori.adventure.sound.Sound.Emitter on) { if (on == net.kyori.adventure.sound.Sound.Emitter.self()) attached.add(sound); }
        };
        server.addPlayer(kim);
        onimaru.viewer(kim).play(Cue.SUCCESS);
        server.getScheduler().performTicks(20);
        assertEquals(onimaru.sounds().sound(Cue.SUCCESS).notes().size(), attached.size());
        assertTrue(attached.stream().allMatch(s -> s.source() == net.kyori.adventure.sound.Sound.Source.UI));
        assertTrue(kim.getHeardSounds().isEmpty());
    }

    @Test void anActionBarStaysAndThenGoes() {
        onimaru.viewer(steve).actionBar(Text.of(Job.VALUE, "Wait"), Duration.ofSeconds(5));
        server.getScheduler().performTicks(200);
        var seen = new ArrayList<String>();
        for (Component c; (c = steve.nextActionBar()) != null; ) seen.add(words(c));
        assertEquals("", seen.removeLast());
        assertEquals(Set.of("Wait"), Set.copyOf(seen));
        assertTrue(seen.size() >= 3);
        assertTrue(onimaru.bars().isEmpty());
    }

    @Test void aNewActionBarStopsTheOldOne() {
        onimaru.viewer(steve).actionBar(Text.of(Job.VALUE, "Old"), Duration.ofSeconds(10));
        onimaru.viewer(steve).actionBar(Text.of(Job.VALUE, "New"));
        server.getScheduler().performTicks(300);
        var seen = new ArrayList<String>();
        for (Component c; (c = steve.nextActionBar()) != null; ) seen.add(words(c));
        assertEquals(List.of("Old", "New"), seen);
    }

    @Test void aPlayersNameCantBreakAMessage() { assertEquals("abc d", Text.of(Job.VALUE, "a§bc\nd").plain()); }
}
