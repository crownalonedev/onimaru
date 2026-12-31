package onimaru;

import onimaru.animation.*;
import onimaru.menu.Icon;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AnimationTest {
    static final String REVEAL = """
        {
          "format": 1,
          "length": 60,
          "moments": { "land": 12, "reveal": 30 },
          "preview": { "prize": "diamond" },
          "tracks": {
            "prize": {
              "item": "{prize}",
              "position": [
                { "at": 0, "to": [0, 3, 0] },
                { "at": "land", "to": [0, 0.5, 0], "ease": "bounce-out" }
              ],
              "rotation": [
                { "at": "land", "to": [0, 0, 0] },
                { "at": 60, "to": [0, 720, 0], "ease": "sine-in-out" }
              ],
              "scale": [
                { "at": 0, "to": 0.2 },
                { "at": 8, "to": 1, "ease": "back-out" }
              ]
            },
            "label": {
              "text": [{ "at": "reveal", "to": "<gold><b>Rare!</b></gold>" }],
              "position": [{ "at": 0, "to": [0, 1.6, 0] }]
            }
          },
          "particles": [{ "at": "land", "type": "crit", "position": [0, 0.1, 0], "count": 12, "spread": 0.3 }],
          "sounds": [{ "at": "land", "type": "block.anvil.land", "volume": 0.5, "pitch": 1.4 }]
        }
        """.replace("<gold>", "<orange>").replace("</gold>", "</orange>");

    static AnimationFiles files(String... namesAndTexts) {
        var all = new LinkedHashMap<String, String>();
        for (int i = 0; i < namesAndTexts.length; i += 2) all.put(namesAndTexts[i], namesAndTexts[i + 1]);
        return new AnimationFiles() {
            public String read(String name) { return all.get(name); }
            public List<String> names() { return List.copyOf(all.keySet()); }
        };
    }
    static Animation read(String text) { return Animation.read("test", files("test", text)); }
    static Timeline line(String text) { return read(text).fill(Map.of()); }
    static List<String> wrong(String text) { return assertThrows(AnimationMistakes.class, () -> read(text)).problems(); }
    static String moving(String keys) { return "{\"format\":1,\"tracks\":{\"a\":{\"item\":\"stone\"," + keys + "}}}"; }

    /** Writes down what a server would do, and shows what the game would show. */
    static final class Notes implements Run.Stage {
        final List<String> did = new ArrayList<>();
        final List<Fake> all = new ArrayList<>();
        final class Fake implements Run.Prop {
            final Lane lane; Pose start, to; int ticks, gone; Shown shown; boolean there = true; int ready = 0, wrongLength;
            Fake(Lane lane, Pose pose) { this.lane = lane; start = to = pose; }
            Pose now() { return ticks == 0 ? to : start.between(to, Math.min(1, (double) gone / ticks), lane.block()); }
            public void show(Shown s) { shown = s; did.add(lane.name() + (s == null ? " hides" : " shows")); }
            public void move(Pose p, int t) { start = now(); to = p; ticks = t; gone = 0; if (ready != t) wrongLength++; did.add(lane.name() + " moves " + t); }
            public void ready(int t) { ready = t; }
            public void remove() { assertTrue(there); there = false; did.add(lane.name() + " goes"); }
            public boolean there() { return there; }
        }
        public Run.Prop add(Lane lane, Pose pose) { var f = new Fake(lane, pose); all.add(f); did.add(lane.name() + " added"); return f; }
        public void burst(Burst b) { did.add(b.type()); }
        public void noise(Noise n) { did.add(n.type()); }
        void pass() { all.forEach(f -> f.gone++); }
        long left() { return all.stream().filter(f -> f.there).count(); }
    }

    @Test void readsTheApprovedExample() {
        var a = read(REVEAL);
        assertEquals(60, a.length());
        assertEquals(Set.of("prize"), a.names());
        var t = a.fill(Map.of("prize", Icon.of("emerald")));
        assertEquals(List.of("prize", "label"), t.lanes().stream().map(Lane::name).toList().reversed().reversed().stream().sorted(Comparator.reverseOrder()).toList());
        var prize = t.lanes().stream().filter(l -> l.name().equals("prize")).findFirst().orElseThrow();
        assertEquals("minecraft:emerald", ((Shown.Item) prize.shown(0)).icon().id());
        assertEquals(new Point(0, .5, 0), prize.exact(12).at());
        assertEquals(1, prize.exact(8).size().x(), 1e-9);
        var label = t.lanes().stream().filter(l -> l.name().equals("label")).findFirst().orElseThrow();
        assertNull(label.shown(29));
        assertEquals("Rare!", ((Shown.Words) label.shown(30)).lines().getFirst().plain());
        assertEquals(12, t.noises().getFirst().at());
        assertEquals(30, label.from());
        assertEquals(60, label.until());
    }

    @Test void staysOnTheCurveWithFewMessages() {
        for (var ease : Ease.named().keySet()) for (var kind : List.of("item", "block")) {
            var lane = line("{\"format\":1,\"tracks\":{\"a\":{\"" + kind + "\":\"stone\",\"position\":[{\"at\":0,\"to\":[0,0,0]},{\"at\":40,\"to\":[2,1,0],\"ease\":\"" + ease + "\"}],\"rotation\":[{\"at\":0,\"to\":[0,0,0]},{\"at\":40,\"to\":[30,720,0],\"ease\":\"" + ease + "\"}]}}}").lanes().getFirst();
            for (int t = 0; t < 40; t++) assertTrue(lane.played(t).far(lane.exact(t)) < .021, ease + " " + kind + " tick " + t + " is off by " + lane.played(t).far(lane.exact(t)));
        }
        assertEquals(List.of(new Lane.Move(5, 20, new Pose(new Point(0, 2, 0), Turn.NONE, Point.ONE))), line(moving("\"position\":[{\"at\":5,\"to\":[0,0,0]},{\"at\":25,\"to\":[0,2,0]},{\"at\":40,\"to\":[0,2,0]}]")).lanes().getFirst().moves());
        int eased = line(moving("\"position\":[{\"at\":0,\"to\":[0,0,0]},{\"at\":40,\"to\":[0,2,0],\"ease\":\"sine-in-out\"}]")).lanes().getFirst().moves().size();
        assertTrue(eased >= 4 && eased <= 12, "moves: " + eased);
    }

    @Test void jumpsAtOnce() {
        var lane = line(moving("\"position\":[{\"at\":0,\"to\":[0,0,0]},{\"at\":10,\"to\":[5,0,0],\"ease\":\"hold\"},{\"at\":20,\"to\":[5,5,0]}]")).lanes().getFirst();
        assertEquals(0, lane.moves().getFirst().ticks());
        assertEquals(10, lane.moves().getFirst().at());
        assertEquals(0, lane.played(9.9).at().x());
        assertEquals(5, lane.played(10).at().x());
        assertEquals(5, lane.played(20).at().y(), 1e-6);
    }

    @Test void combinesFiles() {
        var drop = "{\"format\":1,\"length\":20,\"tracks\":{\"gem\":{\"item\":\"diamond\",\"position\":[{\"at\":0,\"to\":[0,2,0]},{\"at\":20,\"to\":[0,1,0]}]}},\"sounds\":[{\"at\":20,\"type\":\"a.b\"}]}";
        var spin = "{\"format\":1,\"length\":10,\"tracks\":{\"gem\":{\"item\":\"diamond\",\"position\":[{\"at\":0,\"to\":[0,1,0]}],\"rotation\":[{\"at\":0,\"to\":[0,0,0]},{\"at\":10,\"to\":[0,360,0]}]}}}";
        var glow = "{\"format\":1,\"length\":5,\"particles\":[{\"at\":[0,4],\"type\":\"crit\"}],\"tracks\":{\"star\":{\"item\":\"nether_star\"}}}";
        var all = "{\"format\":1,\"sequence\":[{\"play\":\"drop\"},{\"delay\":10},{\"parallel\":[{\"play\":\"spin\",\"loop\":3},{\"play\":\"glow\"}]}]}";
        var t = Animation.read("all", files("drop", drop, "spin", spin, "glow", glow, "all", all)).fill(Map.of());
        assertEquals(60, t.length());
        assertEquals(2, t.lanes().size());
        var gem = t.lanes().getFirst();
        assertEquals("gem", gem.name());
        assertEquals(List.of(0, 60), gem.shows().stream().map(Lane.Show::at).toList());
        assertEquals(new Point(0, 1, 0), gem.played(25).at());
        assertTrue(gem.moves().stream().allMatch(m -> m.ticks() > 0), "a full turn isn't a jump");
        var star = t.lanes().getLast();
        assertEquals(30, star.from());
        assertEquals(60, star.until());
        assertEquals(List.of(30, 34), t.bursts().stream().map(Burst::at).toList());
        assertEquals(20, t.noises().getFirst().at());
    }

    @Test void explainsEveryMistakeWithItsLine() {
        assertEquals(List.of("test.json, line 3: The track a shows one thing: an \"item\", a \"block\" or a \"text\"."), wrong("{\"format\":1,\n\"tracks\":{\n\"a\":{}}}"));
        assertEquals(List.of("test.json, line 3: \"ease\" can't be \"bounce-ot\". Did you mean \"bounce-out\"?", "test.json, line 4: There's no moment called \"lnd\". Did you mean \"land\"?"),
            wrong("{\"format\":1,\"moments\":{\"land\":3},\"tracks\":{\"a\":{\"item\":\"stone\",\"position\":[{\"at\":0,\"to\":[0,0,0]},\n\n{\"at\":5,\"to\":[0,1,0],\"ease\":\"bounce-ot\"}]}},\n\"sounds\":[{\"at\":\"lnd\",\"type\":\"a.b\"}]}"));
        assertTrue(wrong("{\"format\":1,\"tracks\":{\"a\":{\"item\":\"{prize}\"}},\"length\":5}").getFirst().contains("Add \"preview\""));
        assertTrue(wrong("{\"format\":1,\"length\":5,\"tracks\":{\"a\":{\"item\":\"stone\",\"position\":[{\"at\":9,\"to\":[0,0,0]}]}}}").getFirst().contains("happens at tick 9"));
        assertTrue(wrong(moving("\"position\":[{\"at\":9,\"to\":[0,0,0]},{\"at\":9,\"to\":[0,1,0]}]")).getFirst().contains("Keys go in order"));
        assertTrue(wrong(moving("\"positon\":[]")).getFirst().contains("Did you mean \"position\"?"));
        assertTrue(wrong("{\"format\":1,\n\"tracks\":{\"a\" \"b\"}}").getFirst().startsWith("test.json, line 2: This isn't valid JSON."));
        assertTrue(wrong("{\"format\":1,\"length\":5,\"particles\":[{\"at\":0,\"type\":\"dust\"}]}").getFirst().contains("needs a \"color\""));
        assertTrue(wrong("{\"format\":2,\"length\":5,\"particles\":[{\"at\":0,\"type\":\"crit\"}]}").getFirst().contains("format 1"));
        assertTrue(wrong("{\"format\":1,\"length\":5,\"particles\":[{\"at\":2.5,\"type\":\"crit\"}]}").getFirst().contains("whole number"));
        for (var broken : List.of("", "[]", "5", "null", "{", "{\"format\":1}", "{\"format\":1,\"tracks\":[]}", "{\"format\":1,\"tracks\":{\"a\":5}}", "{\"format\":1,\"sequence\":[]}", "{\"format\":1,\"sequence\":[{}]}", "{\"format\":1,\"length\":-1,\"tracks\":{\"a\":{\"item\":\"stone\"}}}", moving("\"scale\":[{\"at\":0,\"to\":-1}]"), moving("\"position\":[{\"at\":0,\"to\":[1,2]}]"), moving("\"position\":[{\"at\":0,\"to\":[1,2,\"x\"]}]")))
            assertFalse(wrong(broken).isEmpty(), broken);
        assertEquals(List.of("a.json, line 1: \"a\" plays itself, so it would never end."), assertThrows(AnimationMistakes.class, () -> Animation.read("a", files("a", "{\"format\":1,\"sequence\":[{\"play\":\"a\"}]}"))).problems());
        assertTrue(assertThrows(AnimationMistakes.class, () -> Animation.read("a", files("a", "{\"format\":1,\"sequence\":[{\"play\":\"b\"}]}", "b", "{\"format\":1,\"parallel\":[{\"play\":\"a\"}]}"))).getMessage().contains("plays itself"));
        assertTrue(assertThrows(AnimationMistakes.class, () -> Animation.read("revel", files("reveal", REVEAL))).getMessage().contains("Did you mean \"reveal\"?"));
        var deep = "{\"format\":1,\"sequence\":[" + "{\"loop\":1000,\"sequence\":[".repeat(5) + "{\"play\":\"r\"}" + "]}".repeat(5) + "]}";
        assertTrue(assertThrows(AnimationMistakes.class, () -> Animation.read("d", files("d", deep, "r", REVEAL))).getMessage().contains("The most is"));
    }

    @Test void valuesAreChecked() {
        assertTrue(assertThrows(IllegalArgumentException.class, () -> read(REVEAL).fill(Map.of())).getMessage().contains("needs a value for {prize}"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> read(REVEAL).fill(Map.of("price", "x", "prize", "stone"))).getMessage().contains("Did you mean {prize}?"));
    }

    @Test void playsAndCleansUp() {
        var notes = new Notes();
        var ended = new ArrayList<Ending>();
        var run = new Run(read(REVEAL).fill(Map.of("prize", "diamond")), notes, false, ended::add);
        for (int i = 0; i < 200 && run.ending() == null; i++) { run.tick(); notes.pass(); }
        assertEquals(List.of(Ending.FINISHED), ended);
        assertEquals(0, notes.left());
        assertEquals(1, Collections.frequency(notes.did, "block.anvil.land"));
        assertTrue(notes.did.indexOf("prize added") < notes.did.indexOf("prize shows"));
        assertTrue(notes.all.stream().allMatch(f -> f.wrongLength == 0), "every length was announced a tick before");
        assertTrue(notes.did.size() < 60, "messages: " + notes.did.size());
        run.stop(Ending.CANCELED);
        assertEquals(1, ended.size());
    }

    @Test void neverLeavesAnything() {
        var t = read(REVEAL).fill(Map.of("prize", "diamond"));
        for (int stop = 0; stop < 65; stop++) {
            var notes = new Notes();
            var ended = new ArrayList<Ending>();
            var run = new Run(t, notes, stop % 2 == 0, ended::add);
            for (int i = 0; i < stop; i++) { run.tick(); if (i % 7 == 3) run.jump(i * 5 % 60); if (i == 9) run.pause(); if (i == 12) run.resume(); if (i == 20) run.speed(.3); }
            run.stop(Ending.CANCELED);
            assertEquals(0, notes.left());
            assertEquals(1, ended.size());
        }
    }

    @Test void slowPausedAndJumpedStaysRight() {
        var t = line(moving("\"position\":[{\"at\":0,\"to\":[0,0,0]},{\"at\":40,\"to\":[0,4,0],\"ease\":\"quad-in-out\"}]"));
        var lane = t.lanes().getFirst();
        var notes = new Notes();
        var run = new Run(t, notes, false, e -> { });
        for (int i = 0; i < 12; i++) { run.tick(); notes.pass(); }
        var it = notes.all.getFirst();
        assertEquals(lane.exact(run.now()).at().y(), it.now().at().y(), .05);
        run.speed(.25);
        for (int i = 0; i < 40; i++) { run.tick(); notes.pass(); assertEquals(lane.exact(run.now()).at().y(), it.now().at().y(), .08, "at " + run.now()); }
        run.pause();
        var held = it.now().at().y();
        for (int i = 0; i < 40; i++) { run.tick(); notes.pass(); }
        assertEquals(held, it.now().at().y(), 1e-9);
        run.jump(30);
        notes.pass();
        assertEquals(lane.exact(30).at().y(), it.now().at().y(), .02);
        assertEquals(30, run.now());
        run.speed(1);
        run.resume();
        for (int i = 0; i < 8; i++) { run.tick(); notes.pass(); }
        assertEquals(lane.exact(38).at().y(), it.now().at().y(), .05);
        run.jump(40);
        assertEquals(4, it.now().at().y(), 1e-6);
        assertNotNull(it.shown);
    }

    @Test void loopsWithoutBlinking() {
        var t = line("{\"format\":1,\"length\":20,\"tracks\":{\"a\":{\"item\":\"stone\",\"rotation\":[{\"at\":0,\"to\":[0,0,0]},{\"at\":20,\"to\":[0,360,0]}]}},\"sounds\":[{\"at\":0,\"type\":\"a.b\"}]}");
        var notes = new Notes();
        var run = new Run(t, notes, true, e -> { });
        for (int i = 0; i < 102; i++) { run.tick(); notes.pass(); }
        assertEquals(1, notes.all.size());
        assertEquals(5, Collections.frequency(notes.did, "a.b"));
        assertFalse(notes.did.contains("a hides"));
        assertNull(run.ending());
        run.stop(Ending.DISABLED);
        assertEquals(0, notes.left());
    }

    /** What a plugin fills in, such as a player's own words, can't add a line. */
    @Test void onlyTheFileStartsNewLines() {
        var text = """
            {"format":1,"length":5,"preview":{"a":"x"},"tracks":{"t":{"text":"<red>One {a}</red>\\n<b>Two</b>"}}}""";
        var words = (Shown.Words) read(text).fill(Map.of("a", "1\n2")).lanes().getFirst().shown(0);
        assertEquals(List.of("One 1 2", "Two"), words.lines().stream().map(l -> l.plain()).toList());
        assertTrue(wrong(text.replace("</red>", "").replace("Two", "Two</red>")).getFirst().contains("Every line of a text needs its own colors."));
    }

    @Test void aNameIsNeverAPath(@org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) throws Exception {
        java.nio.file.Files.createDirectory(folder.resolve("animations"));
        java.nio.file.Files.writeString(folder.resolve("animations/a.json"), "inside");
        java.nio.file.Files.writeString(folder.resolve("secret.json"), "outside");
        var files = AnimationFiles.in(folder.resolve("animations"));
        assertEquals("inside", files.read("a"));
        for (var name : List.of("../secret", folder.resolve("secret").toString(), "\\\\\\\\server\\\\share\\\\x", "")) assertNull(files.read(name), name);
    }

    @Test void saysHowFarAwayToStand() {
        java.util.function.Function<String, Double> far = track -> Animation.read("one", new AnimationFiles() {
            @Override public String read(String name) { return "{\"format\": 1, \"length\": 20, \"tracks\": {\"one\": {" + track + "}}}"; }
            @Override public List<String> names() { return List.of("one"); }
        }).fill(Map.of()).distance();
        assertEquals(3, far.apply("\"item\": \"diamond\", \"position\": [{\"at\": 0, \"to\": [0, 1, 0]}]"));
        assertEquals(9.5, far.apply("\"block\": \"stone\", \"position\": [{\"at\": 0, \"to\": [9, 1, 0]}]"));
        assertEquals(16, far.apply("\"block\": \"stone\", \"position\": [{\"at\": 0, \"to\": [0, 90, 0]}]"));
        assertEquals(5.5, far.apply("\"text\": \"<red>|</red>\", \"scale\": [{\"at\": 0, \"to\": [1, 53, 1]}], \"position\": [{\"at\": 0, \"to\": [0, 1.6, 0]}]"));   // letters are small
    }
}
