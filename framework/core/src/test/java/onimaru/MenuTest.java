package onimaru;

import onimaru.menu.*;
import onimaru.text.*;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class MenuTest {
    @Test void timesAreShort() {
        assertEquals(List.of("0s", "1s", "42s", "1m", "5m 3s", "6h", "5h 59m", "2d 1h"), java.util.stream.LongStream.of(0, 1, 42, 60, 303, 21_600, 21_599, 176_400).mapToObj(s -> Details.time(java.time.Duration.ofSeconds(s))).toList());
        assertEquals("1s", Details.time(java.time.Duration.ofMillis(3)));
    }

    static final Category ORES = Category.of("Ores & Minerals", Shade.AQUA, Icon.of("diamond"), "Buy and sell what you mine.");
    static Button thing(int i) { return Button.of("stone").name("Thing " + i, Shade.AQUA).onClick("to pick", c -> { }); }
    static List<Integer> numbers(int n) { return IntStream.range(0, n).boxed().toList(); }
    static List<Integer> slots(Look look, Look.Role role) { return look.slots().entrySet().stream().filter(e -> e.getValue().role() == role).map(Map.Entry::getKey).toList(); }

    @Test void mainMenuMatchesTheApprovedLayout() {
        var look = Menu.main("Server Shop").items(numbers(12), MenuTest::thing).build().look(0);
        assertEquals(6, look.rows());
        assertEquals(List.of(19, 20, 21, 22, 23, 24, 25, 29, 30, 31, 32, 33), slots(look, Look.Role.ITEM));
        assertEquals(List.of(49), slots(look, Look.Role.CLOSE));
        assertEquals("minecraft:blue_stained_glass_pane", look.slots().get(0).icon().id());
        assertEquals("minecraft:black_stained_glass_pane", look.slots().get(9).icon().id());
    }

    static Menu.Put put() { return Menu.put("Sell Items", Shade.GREEN).cancel("You keep them.", Click::close).blocked("Nothing to Sell", d -> d.about("Put something in.")); }

    @Test void openSlotsStayInTheMiddle() {
        assertEquals(Set.of(22), put().slots(1).build().look(0).open());
        assertEquals(Set.of(21, 23), put().slots(2).build().look(0).open());
        assertEquals(Set.of(20, 21, 23, 24), put().slots(4).build().look(0).open());
        assertEquals(Set.of(21, 22, 23), put().slots(3).build().look(0).open());
        for (int n : new int[]{1, 2, 3, 4, 5, 6, 7, 14, 21}) {
            var look = put().slots(n).build().look(0);
            assertEquals(n, look.open().size());
            assertEquals(look.rows() * 9, look.open().size() + look.slots().size(), "no empty slot that isn't open");
            assertEquals(List.of(), onimaru.check.StyleCheck.check(look, Theme.standard()), n + " slots");
        }
        for (int n : new int[]{0, 8, 22}) assertThrows(IllegalArgumentException.class, () -> put().slots(n));
        assertThrows(IllegalStateException.class, () -> Menu.put("Sell", Shade.GREEN).build());
    }

    @Test void theFirstReasonToRefuseCounts() {
        var menu = put().only(Thing::plain, "Not named.").only(t -> t.amount() > 5, "More than five.").build();
        assertNull(menu.refuses(Thing.of("diamond", 6)));
        assertEquals("More than five.", menu.refuses(Thing.of("diamond", 5)));
        assertEquals("Not named.", menu.refuses(Thing.of("diamond", 5).named("Moon")));
        assertThrows(IllegalArgumentException.class, () -> Thing.of("diamond", 0));
        assertFalse(Thing.of("diamond_sword", 1).worn(.5).plain());
        assertEquals(Thing.of("diamond_sword", 1), Thing.of("diamond_sword", 1).worn(.5).worn(0));
    }

    @Test void listMatchesTheApprovedLayout() {
        var look = Menu.list(ORES, "Shop").items(numbers(21), MenuTest::thing).back(v -> null).build().look(0);
        assertEquals(5, look.rows());
        assertEquals("Shop » Ores & Minerals", look.title().plain());
        assertEquals(10, slots(look, Look.Role.ITEM).getFirst());
        assertEquals(34, slots(look, Look.Role.ITEM).getLast());
        assertEquals(List.of(39), slots(look, Look.Role.BACK));
        assertEquals(List.of(40), slots(look, Look.Role.CLOSE));
    }

    @Test void anExtraActionStandsNextToCloseOnEveryPage() {
        var many = Menu.main("Many").action(Button.of("emerald").name("Sell Items", Shade.GREEN).onClick("to sell", Click::close));
        for (int i = 0; i < 40; i++) many.item(Button.of("stone").name("Thing " + i, Shade.GRAY));
        var menu = many.build();
        assertEquals(2, menu.pages());
        for (int p = 0; p < 2; p++) { assertEquals(Look.Role.CLOSE, menu.look(p).slots().get(49).role()); assertNotNull(menu.click(p, 50, Click.Kind.LEFT)); assertEquals("Sell Items", menu.look(p).slots().get(50).lines().getFirst().plain()); }
    }

    @Test void confirmMatchesTheApprovedLayout() {
        var look = Menu.confirm("Buy", "Diamond", Shade.AQUA).item(Button.of(Icon.of("diamond").count(16)).name("Diamond", Shade.AQUA))
            .amount(16, 64, (c, n) -> { }).cancel("Nothing will be bought.", Click::close).confirm("Confirm Purchase", d -> d.about("Check the details first."), "to buy", c -> { }).build().look(0);
        assertEquals(5, look.rows());
        assertEquals(List.of(19, 20, 21, 22, 23, 24, 25, 31), slots(look, Look.Role.ITEM));
        assertEquals(List.of(39), slots(look, Look.Role.CANCEL));
        assertEquals(List.of(41), slots(look, Look.Role.CONFIRM));
        assertEquals(64, look.slots().get(19).icon().count());
    }

    @Test void amountsStayBetweenOneAndTheMost() {
        var got = new ArrayList<Integer>();
        var menu = Menu.confirm("Buy", "Diamond", Shade.AQUA).item(thing(0)).amount(16, 64, (c, n) -> got.add(n)).cancel("", Click::close).confirm("Yes", d -> { }, "to buy", c -> { }).build();
        for (int slot : new int[]{19, 20, 21, 23, 24, 25}) menu.click(0, slot, Click.Kind.LEFT).accept(null);
        assertEquals(List.of(1, 1, 15, 17, 32, 64), got);
    }

    @Test void nothingIsLostWhenThereAreMorePages() {
        var menu = Menu.list(ORES, "Shop").items(numbers(60), MenuTest::thing).back(v -> null).build();
        assertEquals(3, menu.pages());
        var seen = new ArrayList<String>();
        for (int p = 0; p < 3; p++) for (int slot : slots(menu.look(p), Look.Role.ITEM)) seen.add(menu.look(p).slots().get(slot).lines().getFirst().plain());
        assertEquals(numbers(60).stream().map(i -> "Thing " + i).toList(), seen);
        assertEquals(1, slots(menu.look(0), Look.Role.PAGE).size());
        assertEquals(2, slots(menu.look(1), Look.Role.PAGE).size());
        assertEquals("Shop » Ores & Minerals", menu.look(1).title().plain());
    }

    @Test void anEmptyMenuStillOpensAndCloses() {
        var look = Menu.main("Shop").build().look(0);
        assertEquals("Nothing here yet", look.slots().get(slots(look, Look.Role.ITEM).getFirst()).lines().getFirst().plain());
        assertEquals(1, slots(look, Look.Role.CLOSE).size());
    }

    @Test void oneActionIsAllYellowAndSeveralAreNot() {
        var one = Menu.main("Shop").item(thing(1)).build().look(0).slots().get(22).lines().getLast();
        assertEquals("Click to pick!", one.plain());
        assertTrue(one.parts().stream().allMatch(p -> p.job() == Job.ACTION));
        var several = Menu.main("Shop").item(Button.of("stone").name("Stone", Shade.AQUA).onLeft("to buy", c -> { }).onRight("to sell", c -> { })).build().look(0).slots().get(22).lines();
        assertEquals(List.of("Left-click to buy", "Right-click to sell"), several.subList(2, 4).stream().map(Text::plain).toList());
        assertEquals(List.of(Job.ACTION, Job.LABEL), several.get(2).parts().stream().map(Text.Part::job).toList());
    }

    @Test void anExactClickWinsOverAnyClick() {
        var ran = new ArrayList<String>();
        var menu = Menu.main("Shop").item(Button.of("stone").name("Stone", Shade.AQUA).onClick("to look", c -> ran.add("any")).onShift("to sell", c -> ran.add("shift"))).build();
        menu.click(0, 22, Click.Kind.SHIFT).accept(null);
        menu.click(0, 22, Click.Kind.LEFT).accept(null);
        assertEquals(List.of("shift", "any"), ran);
        assertNull(menu.click(0, 0, Click.Kind.LEFT));
    }

    @Test void moneyReadsWell() {
        assertEquals("$1,920", Details.dollars(1920));
        assertEquals("$0.50", Details.dollars(.5));
        assertEquals("-$12.25", Details.dollars(-12.25));
        assertEquals("$0", Details.dollars(-.001));
    }

    @Test void themesChangeAJobEverywhere() {
        var text = Text.of(Job.MONEY, "$5");
        assertEquals("5CF07A", Theme.standard().color(text.parts().getFirst()).hex());
        assertEquals("FFD24A", Theme.standard().with(Job.MONEY, Color.hex("#FFD24A")).color(text.parts().getFirst()).hex());
        assertEquals("5CF07A", Theme.standard().color(text.parts().getFirst()).hex());
    }

    @Test void badNamesAreExplained() {
        assertEquals("itemsadder", Icon.of("itemsadder:shop:ruby").source());
        assertEquals("shop:ruby", Icon.of("itemsadder:shop:ruby").name());
        assertThrows(IllegalArgumentException.class, () -> Icon.of("Diamond Sword"));
        assertThrows(IllegalArgumentException.class, () -> Icon.of("diamond").count(0));
    }
}
