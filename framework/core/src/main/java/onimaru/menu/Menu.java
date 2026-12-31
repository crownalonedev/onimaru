package onimaru.menu;

import onimaru.command.Arg;
import onimaru.sound.Cue;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** A finished menu. Say what goes in it; the layout, colors, navigation and extra pages are done for you. */
public final class Menu {
    private record Page(Look look, Map<Integer, Map<Click.Kind, Consumer<Click>>> clicks, Map<Integer, Cue> cues) { }

    private static final int PER_ROW = 7;
    private final List<Page> pages;
    private final boolean live;
    private final Function<Thing, String> refuse;

    private Menu(List<Page> pages, boolean live) { this(pages, live, t -> null); }
    private Menu(List<Page> pages, boolean live, Function<Thing, String> refuse) { this.pages = List.copyOf(pages); this.live = live; this.refuse = refuse; }

    public int pages() { return pages.size(); }
    /** Whether it draws itself again every second while it's open. */
    public boolean live() { return live; }
    public Look look(int page) { return pages.get(page).look; }
    /** Why this item can't be put in, or null when it can. */
    public String refuses(Thing thing) { return refuse.apply(thing); }

    /** What a click does, or null if nothing. A button's exact kind of click wins over "any click". */
    public Consumer<Click> click(int page, int slot, Click.Kind kind) {
        var clicks = pages.get(page).clicks.getOrDefault(slot, Map.of());
        var exact = clicks.get(kind);
        return exact != null ? exact : clicks.get(Click.Kind.ANY);
    }

    /** The sound for a click there, unless the click plays one itself. Null for no sound. */
    public Cue cue(int page, int slot) { return pages.get(page).cues.get(slot); }

    /** The first menu of a plugin. */
    public static Many main(String title) { return new Many(Look.Kind.MAIN, Text.titleName(title, Shade.BLUE), Shade.BLUE); }

    /** The things inside one category. {@code parent} is the menu it belongs to, shown first in the title. */
    public static Many list(Category category, String parent) {
        return new Many(Look.Kind.LIST, Text.title(parent + " » ").plus(Text.titleName(category.name(), category.shade())), category.shade())
            .header(Button.of(category.icon()).name(category.name(), category.shade()).details(d -> d.about(category.about())));
    }

    /** One last look before something happens, such as {@code confirm("Buy", "Diamond", AQUA)}. */
    public static Confirm confirm(String verb, String what, Shade shade) { return new Confirm(Text.title(verb + " » ").plus(Text.titleName(what, shade)), verb + " " + what, shade); }

    /** A menu where players put their own items, such as to sell or repair them. What they put in is {@code viewer.things()}. Closing it gives everything back. */
    public static Put put(String title, Shade shade) { return new Put(Text.titleName(title, shade), shade); }

    /** Collects the slots of one page. */
    private static final class Sheet {
        private static final Look.Slot FILLER = new Look.Slot(Icon.glass("black"), List.of(), Look.Role.FILLER, Set.of());
        final Map<Integer, Look.Slot> slots = new TreeMap<>();
        final Map<Integer, Map<Click.Kind, Consumer<Click>>> clicks = new HashMap<>();
        final Map<Integer, Cue> cues = new HashMap<>();
        final int rows;

        Sheet(int rows, Shade shade, Button header) {
            this.rows = rows;
            var bar = new Look.Slot(Icon.glass(shade.glass()), List.of(), Look.Role.BAR, Set.of());
            for (int s = 0; s < rows * 9; s++) slots.put(s, s < 9 ? bar : FILLER);
            if (header != null) put(4, Look.Role.HEADER, header);
        }

        void put(int slot, Look.Role role, Button button) { slots.put(slot, button.look(role)); clicks.put(slot, button.clicks()); cues.put(slot, button.cue()); }

        Page finish(Look.Kind kind, Text title) { return finish(kind, title, Set.of()); }
        Page finish(Look.Kind kind, Text title, Set<Integer> open) { open.forEach(slots::remove); return new Page(new Look(kind, title, rows, slots, open), clicks, cues); }
    }

    /** A menu full of buttons. Too many for one page become more pages. */
    public static final class Many {
        private final Look.Kind kind;
        private final Text title;
        private final Shade shade;
        private final List<Button> buttons = new ArrayList<>();
        private Button header, action;
        private Screen back;
        private boolean live;

        private Many(Look.Kind kind, Text title, Shade shade) { this.kind = kind; this.title = title; this.shade = shade; }

        /** The icon in the middle of the top bar. */
        public Many header(Button button) { header = button; return this; }
        public Many item(Button button) { buttons.add(button); return this; }
        public <T> Many items(Iterable<T> things, Function<T, Button> draw) { things.forEach(t -> buttons.add(draw.apply(t))); return this; }
        public Many back(Screen screen) { back = screen; return this; }
        /** Something to do that isn't one of the things in the menu, such as "Sell Items". It stands next to Close on every page, so nobody has to search for it. */
        public Many action(Button button) { action = button; return this; }
        /** Draws the menu again every second, for countdowns and other things that change by themselves. */
        public Many live() { live = true; return this; }

        public Menu build() {
            var all = buttons.isEmpty() ? List.of(Button.of("paper").name("Nothing here yet", Job.LABEL)) : buttons;
            int most = PER_ROW * 4, count = (all.size() + most - 1) / most;
            var pages = new ArrayList<Page>();
            for (int p = 0; p < count; p++) {
                var here = all.subList(p * most, Math.min(all.size(), (p + 1) * most));
                int filled = (here.size() + PER_ROW - 1) / PER_ROW, space = kind == Look.Kind.MAIN && count == 1 && filled < 3 ? 1 : 0, rows = count > 1 ? 6 : filled + 2 + space * 2, last = (rows - 1) * 9;
                var sheet = new Sheet(rows, shade, header);
                for (int i = 0; i < here.size(); i++) {
                    int row = i / PER_ROW, inRow = Math.min(PER_ROW, here.size() - row * PER_ROW);
                    boolean centered = kind == Look.Kind.MAIN || buttons.isEmpty();
                    int column = centered && inRow % 2 == 0 ? spread(i % PER_ROW, inRow) : 1 + (centered ? (PER_ROW - inRow) / 2 : 0) + i % PER_ROW;
                    sheet.put((1 + space + row) * 9 + column, Look.Role.ITEM, here.get(i));
                }
                if (back != null) sheet.put(last + 3, Look.Role.BACK, Button.of("arrow").name("Back", Job.VALUE).onClick("to go back", c -> c.open(back)).sound(Cue.BACK));
                sheet.put(last + 4, Look.Role.CLOSE, Button.of("barrier").name("Close", Job.DANGER).onClick("to close", Click::close).sound(Cue.CLOSE));
                if (action != null) sheet.put(last + 5, Look.Role.ITEM, action);
                int page = p;                       // every page has the same title and size, so turning one doesn't need a new window
                if (p > 0) sheet.put(last, Look.Role.PAGE, Button.of("spectral_arrow").name("Previous page", Job.VALUE).details(d -> d.under("Page " + page + " of " + count)).onClick("to turn back", c -> c.viewer().turnTo(page - 1)).sound(Cue.PAGE));
                if (p < count - 1) sheet.put(last + 8, Look.Role.PAGE, Button.of("spectral_arrow").name("Next page", Job.VALUE).details(d -> d.under("Page " + (page + 2) + " of " + count)).onClick("to turn the page", c -> c.viewer().turnTo(page + 1)).sound(Cue.PAGE));
                pages.add(sheet.finish(kind, title));
            }
            return new Menu(pages, live);
        }

        /** An even number of buttons leaves the middle column empty, so both sides match. */
        private static int spread(int i, int inRow) { return 4 - inRow / 2 + i + (i >= inRow / 2 ? 1 : 0); }
    }

    /** Open slots with cancel on the left below them and go ahead on the right. */
    public static final class Put {
        private final Text title;
        private final Shade shade;
        private Button header, cancel, confirm;
        private int slots = 21;
        private Function<Thing, String> refuse = t -> null;
        private boolean live;

        private Put(Text title, Shade shade) { this.title = title; this.shade = shade; }

        public Put header(Button button) { header = button; return this; }
        /** How many slots are open: 1 to 7, 14 or 21. It's 21 without this. */
        public Put slots(int slots) {
            if (slots < 1 || slots > 21 || slots > PER_ROW && slots % PER_ROW != 0) throw new IllegalArgumentException("A menu can have 1 to 7, 14 or 21 open slots, not " + slots + ".");
            this.slots = slots;
            return this;
        }
        /** Only lets these items in. For others the player reads why not, such as "Only ores can be sold here." */
        public Put only(Predicate<Thing> fits, String why) {
            var before = refuse;
            refuse = t -> { var already = before.apply(t); return already != null ? already : fits.test(t) ? null : why; };
            return this;
        }
        /** Draws the menu again every second, for prices and other things that change by themselves. */
        public Put live() { live = true; return this; }

        /** Everything goes back to them by itself. */
        public Put cancel(String about, Consumer<Click> run) {
            cancel = Button.of("red_concrete").name("Cancel", Job.DANGER).details(d -> d.about(about)).onClick("to go back", run).sound(Cue.BACK);
            return this;
        }
        /** Going ahead. {@code what} finishes the sentence "Click ...", such as "to sell". Start with {@code c.take()}. */
        public Put confirm(String name, Consumer<Details> details, String what, Consumer<Click> run) {
            confirm = Button.of("lime_concrete").name(name, Shade.GREEN).details(details).onClick(what, run);
            return this;
        }
        /** They can't go ahead yet, and why. For an empty menu, say what to put in. */
        public Put blocked(String name, Consumer<Details> details) {
            confirm = Button.of("gray_concrete").name(name, Job.DANGER).details(details);
            return this;
        }

        public Menu build() {
            if (cancel == null || confirm == null) throw new IllegalStateException("A menu to put items in needs a cancel, and a confirm or blocked.");
            int filled = (slots + PER_ROW - 1) / PER_ROW, first = filled == 1 ? 2 : 1, rows = filled == 3 ? 6 : 5;
            var open = new TreeSet<Integer>();
            for (int i = 0; i < slots; i++) open.add((first + i / PER_ROW) * 9 + (slots >= PER_ROW ? 1 + i % PER_ROW : slots % 2 == 0 ? Many.spread(i, slots) : 1 + (PER_ROW - slots) / 2 + i));
            var sheet = new Sheet(rows, shade, header);
            sheet.put((rows - 1) * 9 + 3, Look.Role.CANCEL, cancel);
            sheet.put((rows - 1) * 9 + 5, Look.Role.CONFIRM, confirm);
            return new Menu(List.of(sheet.finish(Look.Kind.PUT, title, open)), live, refuse);
        }
    }

    /** A screen with the thing in the middle, cancel on the left and go ahead on the right. */
    public static final class Confirm {
        private final Text title;
        private final String asked;
        private final Shade shade;
        private final Map<Integer, Button> steps = new TreeMap<>();
        private Button header, item, cancel, confirm;
        private boolean live;

        private Confirm(Text title, String asked, Shade shade) { this.title = title; this.asked = asked; this.shade = shade; }

        public Confirm header(Button button) { header = button; return this; }
        public Confirm item(Button button) { item = button; return this; }
        /** Draws the menu again every second, for countdowns and other things that change by themselves. */
        public Confirm live() { live = true; return this; }

        /** Buttons that change the amount, and one to type it, always staying between 1 and {@code most}. */
        public Confirm amount(int now, int most, BiConsumer<Click, Integer> change) {
            steps.clear();
            if (most <= 1) return this;
            int[] by = {-64, -16, -1, 1, 16, 64}, slot = {19, 20, 21, 23, 24, 25};
            for (int i = 0; i < by.length; i++) {
                int step = by[i], next = Math.max(1, Math.min(most, now + step));
                steps.put(slot[i], Button.of(Icon.glass(step < 0 ? "red" : "lime").count(Math.abs(step)))
                    .name((step < 0 ? "Remove " : "Add ") + Math.abs(step), step < 0 ? Job.DANGER : Job.CONFIRM).onClick("to change", c -> change.accept(c, next)).sound(step < 0 ? Cue.LESS : Cue.MORE));
            }
            steps.put(31, Button.of("oak_sign").name("Type an Amount", Job.VALUE).details(d -> d.about(String.format(java.util.Locale.US, "From 1 to %,d.", most))).onClick("to type", c -> c.ask(Ask.of(asked, shade, Arg.whole("amount", 1, most))
                .about("How many would you like?").start(String.valueOf(now)).most(String.valueOf(most).length()).button("Continue").then((v, typed) -> change.accept(new Click(v, Click.Kind.ANY, c.page()), typed)))));
            return this;
        }

        public Confirm cancel(String about, Consumer<Click> run) {
            cancel = Button.of("red_concrete").name("Cancel", Job.DANGER).details(d -> d.about(about)).onClick("to go back", run).sound(Cue.BACK);
            return this;
        }

        /** Going ahead. {@code what} finishes the sentence "Click ...", such as "to buy". */
        public Confirm confirm(String name, Consumer<Details> details, String what, Consumer<Click> run) {
            confirm = Button.of("lime_concrete").name(name, Shade.GREEN).details(details).onClick(what, run);
            return this;
        }

        /** The player can't go ahead yet, and why. */
        public Confirm blocked(String name, Consumer<Details> details) {
            confirm = Button.of("gray_concrete").name(name, Job.DANGER).details(details);
            return this;
        }

        public Menu build() {
            if (item == null || cancel == null || confirm == null) throw new IllegalStateException("A confirm screen needs an item, a cancel and a confirm.");
            var sheet = new Sheet(5, shade, header);
            sheet.put(22, Look.Role.ITEM, item);
            steps.forEach((slot, button) -> sheet.put(slot, Look.Role.ITEM, button));
            sheet.put(39, Look.Role.CANCEL, cancel);
            sheet.put(41, Look.Role.CONFIRM, confirm);
            return new Menu(List.of(sheet.finish(Look.Kind.CONFIRM, title)), live);
        }
    }
}
