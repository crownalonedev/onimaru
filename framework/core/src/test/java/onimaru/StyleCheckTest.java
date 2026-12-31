package onimaru;

import onimaru.check.Problem.Rule;
import onimaru.check.StyleCheck;
import onimaru.menu.*;
import onimaru.menu.Look.Role;
import onimaru.text.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StyleCheckTest {
    @Test void grayWordsOverTheWorldAreCaught() {
        assertEquals(List.of(), StyleCheck.actionBar(Text.of(Job.VALUE, "Combat ends in ").plus(Job.DANGER, "5s"), Theme.standard()));
        assertEquals(1, StyleCheck.actionBar(Text.of(Job.LABEL, "Combat ends in ").plus(Job.VALUE, "5s"), Theme.standard()).size());
        assertEquals(0, StyleCheck.chat(Text.of(Job.LABEL, "Combat is over."), Theme.standard()).size());
    }

    static final Look GOOD = Menu.main("Shop").item(MenuTest.thing(1)).build().look(0);
    static List<Rule> rules(Look look) { return StyleCheck.check(look, Theme.standard()).stream().map(p -> p.rule()).distinct().toList(); }
    static Look with(int slot, Role role, Set<Click.Kind> clicks, Text... lines) {
        var slots = new HashMap<>(GOOD.slots());
        slots.put(slot, new Look.Slot(Icon.of("stone"), List.of(lines), role, clicks));
        return new Look(GOOD.kind(), GOOD.title(), GOOD.rows(), slots);
    }
    static final Set<Click.Kind> ANY = Set.of(Click.Kind.ANY), NONE = Set.of();
    static final Text HINT = Text.of(Job.ACTION, "Click to pick!");

    @Test void aGoodMenuHasNoProblems() { assertEquals(List.of(), rules(GOOD)); }
    @Test void everyShadeCanBeReadInBothPlaces() throws IllegalAccessException {
        for (var field : Shade.class.getFields()) {
            var shade = (Shade) field.get(null);
            var look = Menu.list(Category.of("Things", shade, Icon.of("stone"), "Things to buy."), "Shop").item(Button.of("stone").name("Stone", shade).details(d -> d.money("Buy", 5)).onClick("to buy", c -> { })).back(v -> null).build().look(0);
            assertEquals(List.of(), StyleCheck.check(look, Theme.standard()), field.getName());
        }
    }
    @Test void darkTextOnADescription() { assertEquals(List.of(Rule.HARD_TO_READ), StyleCheck.check(GOOD, Theme.standard().with(Job.ACTION, Color.hex("402040"))).stream().map(p -> p.rule()).distinct().toList()); }
    @Test void rawColor() { assertEquals(List.of(Rule.RAW_COLOR), rules(with(22, Role.ITEM, ANY, Text.custom("Stone", Color.hex("FFAAFF")), HINT))); }
    @Test void moneyWithoutAnAmount() { assertEquals(List.of(Rule.WRONG_JOB), rules(with(22, Role.ITEM, NONE, Text.of(Job.MONEY, "Free")))); }
    @Test void clickWithoutAHint() { assertEquals(List.of(Rule.NO_HINT), rules(with(22, Role.ITEM, ANY, Text.of(Job.VALUE, "Stone")))); }
    @Test void hintWithoutAClick() { assertEquals(List.of(Rule.HINT_WITHOUT_CLICK), rules(with(22, Role.ITEM, NONE, HINT))); }
    @Test void longLine() { assertEquals(List.of(Rule.LONG_LINE), rules(with(22, Role.ITEM, NONE, Text.of(Job.LABEL, "This sentence goes on and on and never thinks about the player")))); }
    @Test void longTitle() { assertEquals(List.of(Rule.LONG_TITLE), rules(Menu.main("The Official Grand Server Shop").item(MenuTest.thing(1)).build().look(0))); }
    @Test void emptyRows() {
        var slots = new HashMap<>(GOOD.slots());
        slots.put(22, GOOD.slots().get(9));
        assertEquals(List.of(Rule.EMPTY_ROWS), rules(new Look(GOOD.kind(), GOOD.title(), GOOD.rows(), slots)));
    }
    @Test void noWayBack() { assertEquals(List.of(Rule.NAVIGATION), rules(Menu.list(MenuTest.ORES, "Shop").item(MenuTest.thing(1)).build().look(0))); }
    @Test void noClose() { assertEquals(List.of(Rule.NAVIGATION), rules(with(GOOD.rows() * 9 - 5, Role.PAGE, NONE, Text.of(Job.VALUE, "Hi")))); }

    @Test void descriptionsHaveTwelveLinesAtMost() {
        java.util.function.IntFunction<List<onimaru.check.Problem>> with = values -> onimaru.check.StyleCheck.check(onimaru.menu.Menu.main("Kits").item(onimaru.menu.Button.of("bread").name("Food", onimaru.text.Shade.PINK)
            .details(d -> { d.heading("Inside"); for (int i = 0; i < values; i++) d.value("Thing " + i, i); })).build().look(0), onimaru.text.Theme.standard());
        int most = 12 - onimaru.menu.Menu.main("Kits").item(onimaru.menu.Button.of("bread").name("Food", onimaru.text.Shade.PINK).details(d -> { d.heading("Inside"); d.value("Thing", 1); })).build().look(0).slots().values().stream().mapToInt(x -> x.lines().size()).max().orElseThrow() + 1;
        assertEquals(List.of(), with.apply(most));
        assertEquals(List.of("The description of \"Food\" has 13 lines. Twelve is the most: show the best and \"and 4 more\", or open a second menu."), with.apply(most + 1).stream().map(onimaru.check.Problem::message).toList());
    }
}
