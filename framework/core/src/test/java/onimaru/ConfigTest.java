package onimaru;

import onimaru.config.About;
import onimaru.config.Between;
import onimaru.config.Config;
import onimaru.menu.Icon;
import onimaru.sound.Cue;
import onimaru.sound.SoundSet;
import onimaru.text.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.time.Duration;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ConfigTest {
    public record Kit(Shade color, Icon icon, @Between int price, Duration cooldown, Optional<String> permission, Map<Icon, Integer> contents) { }
    public record Messages(Template bought, List<Template> welcome) { }
    @About("Settings of the Kits plugin. After a change, type /kits reload.")
    public record Settings(
        @About("What players start with.") @Between(least = 0, most = 1_000_000) int startMoney,
        double tax, boolean broadcast, SoundSet sounds, Cue cue, Color glow,
        @About("Every kit. Add your own by copying one.") Map<String, Kit> kits,
        List<String> worlds, Messages messages) { }

    static Settings usual() {
        var kits = new LinkedHashMap<String, Kit>();
        kits.put("Starter", new Kit(Shade.PINK, Icon.of("bread"), 0, Duration.ofHours(1), Optional.empty(), items("stone_sword", 1, "bread", 16)));
        kits.put("VIP Plus", new Kit(Shade.PURPLE, Icon.of("golden_apple"), 500, Duration.ofDays(1).plusHours(12), Optional.of("kits.vip"), items("diamond_sword", 1)));
        return new Settings(2_000, .5, true, SoundSet.soft(), Cue.WIN, Color.hex("FF8800"), kits, List.of("world", "nether: 2"),
            new Messages(Template.of("You bought <aqua>{kit}</aqua> for <money>{price}</money>."), List.of(Template.of("Hello, <value>{player}</value>!"), Template.of("It's \"open\" now."))));
    }

    static Map<Icon, Integer> items(Object... all) {
        var out = new LinkedHashMap<Icon, Integer>();
        for (int i = 0; i < all.length; i += 2) out.put(Icon.of((String) all[i]), (Integer) all[i + 1]);
        return out;
    }

    @TempDir Path folder;
    Path file() { return folder.resolve("plugin/config.yml"); }
    Config<Settings> config() { return Config.of(file(), usual()); }
    String text() throws Exception { return Files.readString(file()); }
    /** The usual file with one thing changed. */
    Config<Settings> with(String from, String to) throws Exception {
        config();
        assertTrue(text().contains(from), from);
        Files.writeString(file(), text().replace(from, to));
        return config();
    }

    @Test void makesAFilePeopleCanRead() throws Exception {
        var config = config();
        assertEquals("""
            # Settings of the Kits plugin. After a change, type /kits reload.

            # What players start with.
            # 0 to 1000000.
            start-money: 2000

            tax: 0.5

            broadcast: true

            # One of soft, crystal, samurai or silent.
            sounds: soft
            """, text().substring(0, text().indexOf("\n# One of open")).stripTrailing() + "\n");
        assertTrue(text().contains("""
            # Every kit. Add your own by copying one.
            kits:
              Starter:
                # Colors: red, orange, brown, green, cyan, aqua, blue, purple, magenta, pink, white, silver or
                # gray.
                color: pink
                icon: bread
                # At least 0.
                price: 0
                # Times look like 30s, 10m, 2h, 1d or 1d12h.
                cooldown: 1h
                contents:
                  stone_sword: 1
                  bread: 16
              VIP Plus:
                color: purple
                icon: golden_apple
                price: 500
                cooldown: 1d12h
                permission: "kits.vip"
                contents:
                  diamond_sword: 1
            """), text());
        assertEquals(List.of(), config.problems());
        assertEquals(usual(), config().get());
        assertEquals(List.of(), config().problems());
        assertEquals(config.text(), text());
    }

    @Test void readsWhatTheOwnerWrote() throws Exception {
        var s = with("start-money: 2000", "start-money: 5_000  # more").get();
        assertEquals(5_000, s.startMoney());
        s = with("  Starter:", "  Miner: {color: Aqua, icon: Iron Pickaxe, price: 5, cooldown: 90s, contents: {torch: 64}}\n  Starter:").get();
        assertEquals(List.of("Miner", "Starter", "VIP Plus"), List.copyOf(s.kits().keySet()));
        assertEquals(new Kit(Shade.AQUA, Icon.of("iron_pickaxe"), 5, Duration.ofSeconds(90), Optional.empty(), items("torch", 64)), s.kits().get("Miner"));
        assertEquals(List.of(), config().problems());
    }

    @Test void explainsEachMistakeAndKeepsTheRest() throws Exception {
        config();
        Files.writeString(file(), text().replace("start-money: 2000", "start-money: lots").replace("tax: 0.5", "tax: 1,5").replace("broadcast: true", "brodcast: false")
            .replace("sounds: soft", "sounds: sfot").replace("color: pink", "color: pnk").replace("price: 500", "price: -5").replace("cooldown: 1h", "cooldown: soon").replace("{price}", "{prize}"));
        var config = config();
        var words = String.join("\n", config.problems());
        assertEquals(8, config.problems().size(), words);
        assertTrue(words.contains("config.yml, line 5 (start-money): \"lots\" isn't a number. Using 2000."), words);
        assertTrue(words.contains("(tax): \"1,5\" isn't a number. Leave out the commas. Using 0.5."), words);
        assertTrue(words.contains("(brodcast): There's no setting with this name. Did you mean broadcast? Until then broadcast is true."), words);
        assertTrue(words.contains("(sounds): There's no sound set \"sfot\". Did you mean soft? Using soft."), words);
        assertTrue(words.contains("(kits.Starter.color): There's no color \"pnk\". Did you mean pink? Using pink."), words);
        assertTrue(words.contains("(kits.VIP Plus.price): -5 is too low. It must be 0 or more. Using 500."), words);
        assertTrue(words.contains("(kits.Starter.cooldown): \"soon\" isn't a time. Write it like 30s, 10m, 2h or 1d. Using 1h."), words);
        assertTrue(words.contains("(messages.bought): {prize} isn't known here. Did you mean {price}? Using the plugin's own."), words);
        assertEquals(usual(), config.get());
        assertFalse(text().contains("\nbroadcast"), "a misspelled setting isn't added again");
    }

    @Test void aBrokenKitOfTheOwnersIsLeftOut() throws Exception {
        var config = with("  Starter:", "  Broken:\n    price: 5\n  Worse: 7\n  Empty:\n  Starter:");
        assertEquals(List.of("Starter", "VIP Plus"), List.copyOf(config.get().kits().keySet()));
        assertEquals(3, config.problems().size());
        assertTrue(config.problems().getFirst().endsWith("(kits.Broken): It needs color, icon, cooldown and contents. \"Broken\" is left out."), config.problems().getFirst());
        assertTrue(config.problems().get(2).contains("This has no value"), config.problems().get(2));
    }

    @Test void aBrokenPermissionNeverOpensAKit() throws Exception {
        var start = "  Starter:\n";
        for (var line : List.of("permision: a.b", "Permission: a.b", "permission:", "permission: ~", "permission: [a.b, c.d]", "rank: a.b")) {
            // the plugin's own Starter has no permission, so it must not come back
            var config = with(start, start + "    " + line + "\n");
            assertEquals(List.of("VIP Plus"), List.copyOf(config.get().kits().keySet()), line);
            assertEquals(1, config.problems().size(), line);
            assertTrue(config.problems().getFirst().endsWith("\"Starter\" is left out."), config.problems().getFirst());
            // a kit of the owner's
            Files.writeString(file(), config.text().replace(start, "  Mine: {color: red, icon: bread, price: 1, cooldown: 1h, contents: {}, " + (line.endsWith(":") ? line + " ~" : line) + "}\n" + start));
            assertEquals(List.of("Starter", "VIP Plus"), List.copyOf(config().get().kits().keySet()), line);
            // one that has a permission already keeps it
            Files.writeString(file(), config.text().replace("permission: \"kits.vip\"", line));
            assertEquals(Optional.of("kits.vip"), config().get().kits().get("VIP Plus").permission(), line);
            Files.delete(file());
        }
        assertEquals(Optional.empty(), with("    permission: \"kits.vip\"\n", "").get().kits().get("VIP Plus").permission(), "taking the line out is a choice");
        assertEquals(List.of(), config().problems());
    }

    @Test void aBrokenCopyNeverStopsAReload() throws Exception {
        var config = with("start-money: 2000", "start-money: 7");
        var good = folder.resolve("plugin/last-good/config.yml");
        Files.write(good, new byte[] {(byte) 0xE9});
        Files.writeString(file(), text().replace("start-money: 7", "start-money: 8"));
        assertEquals(List.of(), config.reload());
        assertEquals(8, config.get().startMoney());
        assertEquals(text(), Files.readString(good));
        Files.delete(good);
        Files.createDirectories(good.resolve("in the way"));
        Files.writeString(file(), text().replace("start-money: 8", "start-money: 9"));
        assertTrue(config.reload().getFirst().contains("last-good couldn't be saved"));
        assertEquals(9, config.get().startMoney());
    }

    public record Gate(Optional<String> permission) { }
    @Test void aBrokenPermissionOutsideAMapKeepsTheOldSettings() throws Exception {
        var gate = Config.of(file(), new Gate(Optional.empty()));
        Files.writeString(file(), "permission: a.b");
        assertEquals(List.of(), gate.reload());
        Files.writeString(file(), "permision: a.b");
        assertTrue(gate.reload().getFirst().contains("Did you mean permission?"), gate.problems().toString());
        assertEquals(Optional.of("a.b"), gate.get().permission());
        var restarted = Config.of(file(), new Gate(Optional.empty()));
        assertEquals(Optional.of("a.b"), restarted.get().permission());
        assertEquals(1, restarted.problems().size());
        Files.delete(folder.resolve("plugin/last-good/config.yml"));
        assertThrows(IllegalStateException.class, () -> Config.of(file(), new Gate(Optional.empty())));
    }

    public record Limits(int low, int high, Optional<String> permission) { public Limits { if (low > high) throw new IllegalArgumentException("low can't be more than high."); } }
    public record Holder(Limits limits, int other) { }
    @Test void aRefusedPartNeverLosesTheOwnersLimit() throws Exception {
        var usual = new Holder(new Limits(1, 2, Optional.empty()), 1);
        var config = Config.of(file(), usual);
        Files.writeString(file(), "limits:\n  low: 1\n  high: 2\n  permission: a.b\nother: 1");
        assertEquals(List.of(), config.reload());
        Files.writeString(file(), "limits:\n  low: 9\n  high: 2\n  permission: a.b\nother: 5");
        assertTrue(config.reload().getFirst().contains("low can't be more than high."));
        assertEquals(1, config.get().other());
        Files.writeString(file(), "limits: 7\nother: 5");
        assertTrue(config.reload().getFirst().contains("This should have lines under it"), config.problems().toString());
        assertEquals(Optional.of("a.b"), config.get().limits().permission());
        assertEquals(Optional.of("a.b"), Config.of(file(), usual).get().limits().permission());
    }

    @Test void aWrongAmountUsesThePluginsOwn() throws Exception {
        var config = with("bread: 16", "bread: many");
        assertEquals(usual(), config.get());
        assertTrue(config.problems().getFirst().endsWith("(kits.Starter.contents.bread): \"many\" isn't a number. Using 16."), config.problems().getFirst());
        config = with("bread: many", "bread: 16\n      cake: many");
        assertEquals(usual(), config.get());
        assertTrue(config.problems().getFirst().endsWith("\"cake\" is left out."), config.problems().getFirst());
    }

    @Test void serverItemsAreChecked() throws Exception {
        with("bread: 16", "braed: 16");
        var config = Config.of(file(), usual(), i -> i.name().equals("braed") ? "Minecraft has no item called braed." : null, c -> { });
        assertEquals(items("stone_sword", 1), config.get().kits().get("Starter").contents());
        assertTrue(config.problems().getFirst().endsWith("(kits.Starter.contents.braed): Minecraft has no item called braed. \"braed\" is left out."));
    }

    @Test void aFileThatCantBeReadChangesNothing() throws Exception {
        var config = with("start-money: 2000", "start-money: 7");
        for (var bad : List.of("start-money: \"7", "start-money: 5\n\ttax: 3", "a: b: c", "- 1\n- 2", "just words", "kits: [1, 2\ntax: 3")) {
            Files.writeString(file(), bad);
            assertEquals(1, config.reload().size(), bad);
            assertTrue(config.problems().getFirst().endsWith("Until then the old settings stay."), config.problems().getFirst());
            assertEquals(7, config.get().startMoney());
            assertEquals(bad, text());
        }
        Files.write(file(), new byte[] {'a', ':', ' ', (byte) 0xE9});
        assertTrue(config.reload().getFirst().contains("UTF-8"));
        // after a restart
        assertEquals(7, config().get().startMoney());
        assertEquals(1, config().problems().size());
        Files.delete(folder.resolve("plugin/last-good/config.yml"));
        assertTrue(assertThrows(IllegalStateException.class, this::config).getMessage().contains("can't start. Fix the file"));
        Files.delete(file());
        assertEquals(usual(), config().get());
    }

    @Test void newSettingsAreAddedAndNothingElseChanges() throws Exception {
        for (var line : List.of("\n", "\r\n")) {
            var old = String.join(line, "# my own words", "tax: 0.25   # low", "", "messages:", "    # hi", "    bought: 'Yours: {kit}'", "", "kits:", "  Starter:", "    price: 3", "    color: red", "# the end", "");
            Files.createDirectories(file().getParent());
            Files.writeString(file(), old);
            var config = config();
            assertEquals(List.of(), config.problems());
            assertEquals(.25, config.get().tax());
            assertEquals("Yours: Miner", config.get().messages().bought().fill("kit", "Miner", "price", "$1").plain());
            assertEquals(new Kit(Shade.RED, Icon.of("bread"), 3, Duration.ofHours(1), Optional.empty(), items("stone_sword", 1, "bread", 16)), config.get().kits().get("Starter"));
            assertEquals(1, config.get().kits().size(), "a kit the owner removed stays away");
            var now = text();
            var left = new ArrayDeque<>(Arrays.asList(old.split(line)));
            for (var l : now.split(line)) if (!left.isEmpty() && l.equals(left.peek())) left.poll();
            assertTrue(left.isEmpty(), now);
            assertTrue(now.contains("start-money: 2000") && now.contains("    welcome:") && now.contains("    icon: bread"), now);
            var value = config.get();
            assertEquals(value, config().get());
            assertEquals(now, text(), "only added once");
        }
    }

    @Test void oddFilesStillGetNewSettings() throws Exception {
        Files.createDirectories(file().getParent());
        for (var old : List.of("", "# only this", "messages:", "messages:\n# end", "messages: ~\ntax: 1", "\uFEFFtax: 1", "tax: 1\nworlds: |\n  one\n  two", "worlds: |\n  one\n\ntax: 1\n", "worlds:\n- a\n- b", "worlds: >\n  one\n# c\ntax: 1", "messages:\n  bought: >-\n    a\n    b\ntax: 1", "messages:\n  welcome:\n  - a\n  - b\ntax: 1", "messages: {bought: a}", "'tax': 1", "kits: {}", "worlds: |+\n  one\n\n\ntax: 1", "# a\n---\ntax: 1")) {
            Files.writeString(file(), old);
            var config = config();
            assertEquals(0, config.problems().size(), old + "\n" + config.problems());
            var before = config.get();
            var saved = text();
            assertTrue(saved.contains("start-money: 2000"), old + "\n=>\n" + saved);
            assertEquals(before, config().get(), saved);
            assertEquals(saved, text());
        }
    }

    @Test void aFileThatCantBeAddedToStaysAsItIs() throws Exception {
        Files.createDirectories(file().getParent());
        var old = "tax: 1\nworlds: |+\n  one\n\n";            // these empty lines are part of the text
        Files.writeString(file(), old);
        var config = config();
        assertEquals(List.of("config.yml: New settings couldn't be added to the file. The plugin uses its own values for them."), config.problems());
        assertEquals(1, config.get().tax());
        assertEquals(old, text());
    }

    @Test void anyLeftOutPartsComeBack() throws Exception {
        var whole = config().text().lines().toList();
        var random = new Random(5);
        for (int i = 0; i < 400; i++) {
            var some = new ArrayList<String>();
            for (var line : whole) if (random.nextInt(6) > 0) some.add(line);
            Files.writeString(file(), String.join("\n", some));
            var config = config();
            if (config.problems().stream().anyMatch(p -> p.contains("can't be read"))) continue;
            assertTrue(config.problems().stream().noneMatch(p -> p.contains("couldn't be added")), config.problems() + "\n" + String.join("\n", some));
            var value = config.get();
            var again = config();
            assertEquals(value, again.get());
            var left = new ArrayDeque<>(some);
            for (var l : text().split("\n", -1)) if (!left.isEmpty() && l.equals(left.peek())) left.poll();
            assertTrue(left.isEmpty(), "a line of the owner's is gone: " + left.peek());
        }
    }

    @Test void thenRunsNowAndAfterEachReload() throws Exception {
        var seen = new ArrayList<Integer>();
        var config = config().then(s -> seen.add(s.startMoney()));
        Files.writeString(file(), text().replace("start-money: 2000", "start-money: 9"));
        assertEquals(List.of(), config.reload());
        assertEquals(List.of(2_000, 9), seen);
    }

    record Odd(Thread thread) { }
    record Unset(String name) { }
    record Checked(int low, int high) { Checked { if (low > high) throw new IllegalArgumentException("low can't be more than high."); } }
    @Test void mistakesInCodeShowAtOnce() throws Exception {
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Config.of(file(), new Odd(null))).getMessage().contains("thread is a java.lang.Thread"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Config.of(file(), new Unset(null))).getMessage().contains("name has no value"));
        var checked = Config.of(file(), new Checked(1, 2));
        Files.writeString(file(), "low: 3\nhigh: 2");
        assertTrue(checked.reload().getFirst().contains("can't be used: low can't be more than high."));
        assertEquals(1, checked.get().low());
    }

    static String look(Text text) { return String.join("|", text.parts().stream().map(p -> p.words() + ":" + p.job() + (p.shade() == null ? "" : ":" + p.shade().glass()) + (p.bold() ? ":bold" : "")).toList()); }

    @Test void templates() {
        assertEquals("You got :LABEL|Miner:NAME:light_blue:bold|, :LABEL|free:MONEY|!:LABEL", look(Template.of("You got <aqua><b>{kit}</b></aqua>, <money>{price}</money>!").fill("kit", "Miner", "price", "free")));
        assertEquals("Hi :LABEL|<red>&cBob</red> {x}:VALUE", look(Template.of("Hi <value>{who}").fill("who", "<red>&cBob</red> {x}")), "a player's words are never read as colors");
        assertEquals("a:NAME:red:bold|b:HEADING:red", look(Template.of("<RED>{t}b</red>").fill("t", Text.name("a", Shade.RED))));
        assertEquals("No :DANGER|x:CUSTOM", look(Template.of(Job.DANGER, "No <#FF8800>x</#ff8800>").fill()));
        assertEquals("1 < 2 <3:LABEL", look(Template.of("1 < 2 <3").fill()));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Template.of("<rde>x")).getMessage().contains("Did you mean <red>?"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Template.of("&cHello")).getMessage().contains("not &c"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Template.of("x</red>")).getMessage().contains("never started"));
        assertThrows(IllegalArgumentException.class, () -> Template.of("{a}").fill());
        assertEquals("{a}", Template.loose("{a}").fill().plain());
        assertEquals("You can use {a}.", "You can use " + Template.of("{a}").change("{a}").words() + ".");
    }

    @Test void times() {
        for (var t : List.of("0s", "30s", "1h", "1d12h30s", "90m")) assertEquals(Times.read(t), Times.read(Times.write(Times.read(t))));
        assertEquals(Duration.ofHours(36), Times.read("1d 12H"));
        for (var t : List.of("", "5", "h", "1.5h", "-1h", "1h".repeat(50_000))) assertNull(Times.read(t));
    }

    @Test void headsWithASkinInAFile() throws Exception {
        for (var written : List.of(HeadTest.SKIN, HeadTest.ADDRESS, HeadTest.VALUE)) {
            var config = with("icon: bread", "icon: \"head:" + written + "\"");
            assertEquals(List.of(), config.problems(), written);
            assertEquals("head:" + HeadTest.SKIN, config.get().kits().get("Starter").icon().id());
            Files.delete(file());
        }
        assertTrue(with("icon: bread", "icon: \"head:Notch\"").problems().getFirst().contains("isn't a skin"));
    }

    public record Day(Icon icon, int amount) { }
    public record Week(List<Day> days) { }

    /** The rest moves up, so the owner has to read that a whole entry is gone, not only the word that was wrong. */
    @Test void aMistakeInAListNamesWhatIsLeftOut() throws Exception {
        var file = java.nio.file.Files.createTempDirectory("week").resolve("week.yml");
        Files.writeString(file, "days:\n  - icon: bread\n    amount: 1\n  - icon: bread\n    amount: two\n  - icon: bread\n    amount: 3\n");
        var config = Config.of(file, new Week(List.of(new Day(Icon.of("bread"), 1))));
        assertEquals(1, config.problems().size());
        assertTrue(config.problems().getFirst().toString().endsWith("Number 2 in this list is left out."), config.problems().toString());
        assertEquals(List.of(1, 3), config.get().days().stream().map(Day::amount).toList());
    }
}
