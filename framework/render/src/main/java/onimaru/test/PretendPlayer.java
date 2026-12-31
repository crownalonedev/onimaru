package onimaru.test;

import onimaru.check.Problem;
import onimaru.check.StyleCheck;
import onimaru.command.Caller;
import onimaru.command.Command;
import onimaru.command.Suggestion;
import onimaru.hud.Bar;
import onimaru.hud.Countdown;
import onimaru.hud.Sidebar;
import onimaru.menu.Ask;
import onimaru.menu.Click;
import onimaru.menu.Icon;
import onimaru.menu.Look;
import onimaru.menu.Menu;
import onimaru.menu.Screen;
import onimaru.menu.Thing;
import onimaru.menu.Viewer;
import onimaru.message.Announcement;
import onimaru.message.Receiver;
import onimaru.message.Title;
import onimaru.render.Hud;
import onimaru.sound.Cue;
import onimaru.sound.Sound;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Text;
import onimaru.text.Theme;
import onimaru.text.Touch;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** A player for tests: opens menus and clicks buttons by name, without a server. */
public final class PretendPlayer implements Viewer {
    private final UUID id = UUID.randomUUID();
    private final String name;
    private final Map<Class<?>, Object> stands = new HashMap<>();
    private final List<String> messages = new ArrayList<>();
    private final List<Text> chat = new ArrayList<>();
    private final List<String> titles = new ArrayList<>(), actionBars = new ArrayList<>();
    private final Set<Touch.Click> used = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<Function<Theme, List<Problem>>> checks = new ArrayList<>();
    private Text tag;
    private Title title;
    private Text actionBar;
    private Duration titleUntil, actionBarUntil;
    private final List<Duration> chatUntil = new ArrayList<>();
    private final List<Cue> cues = new ArrayList<>();
    private boolean played;
    private final Set<String> allowed = new HashSet<>();
    private final List<PretendPlayer> online = new ArrayList<>();
    private Function<Viewer, Sidebar> usualSidebar, ownSidebar;
    private final Map<String, Function<Viewer, Bar>> usualBars = new LinkedHashMap<>(), ownBars = new LinkedHashMap<>();
    final List<PretendGroup.Counting> counting = new ArrayList<>();
    Duration clock = Duration.ZERO;
    /** Set while a countdown does something, because that can be before or after this player's own clock. */
    Duration moment;
    private Screen screen;
    private Menu menu;
    private int page;
    private final Map<Integer, Thing> put = new TreeMap<>();
    private final List<Thing> given = new ArrayList<>();
    private final Set<String> missing = new HashSet<>();
    private boolean room = true;
    private Ask<?> ask;
    private Ask.Box box;
    private Screen back;
    private int backPage;
    private boolean moved;
    private final List<Thing> taken = new ArrayList<>();

    public PretendPlayer(String name) { this.name = name; }

    /** What {@code as(type)} gives, for menus that need the server's own player. */
    public <T> PretendPlayer with(Class<T> type, T value) { stands.put(type, value); return this; }

    /** The same tag the plugin sets, for pictures and for measuring messages. */
    public PretendPlayer tag(String name, Shade shade) { tag = Text.tag(name, shade); return this; }

    public PretendPlayer click(String button) { return click(button, Click.Kind.LEFT); }

    /** Whether their inventory has room, for {@link #fits}. It does until you say otherwise. */
    public PretendPlayer room(boolean room) { this.room = room; return this; }

    /** Items the server doesn't have, such as {@code nexo:ruby} when Nexo isn't there. */
    public PretendPlayer missing(String... items) { for (var i : items) missing.add(Icon.of(i).id()); return this; }

    /** Clicks the button with this name on the open page. Fails if it isn't there or does nothing. */
    public PretendPlayer click(String button, Click.Kind kind) {
        int slot = slot(button);
        var action = menu.click(page, slot, kind);
        var cue = menu.cue(page, slot);
        if (action == null) throw new AssertionError(kind.words() + " on \"" + button + "\" does nothing.");
        played = false;
        taken.clear();
        action.accept(new Click(this, kind, page));
        if (!played && cue != null) play(cue);
        return this;
    }

    /** Puts an item in the first open slots of the menu, as shift-clicking it does. When the menu doesn't want it, they keep it and read why above the hotbar. */
    public PretendPlayer put(Thing thing) {
        var open = look().open();
        if (open.isEmpty()) throw new AssertionError("The menu \"" + title() + "\" has no slots to put items in.");
        var why = menu.refuses(thing);
        if (why != null) { actionBar(Text.of(Job.DANGER, why)); play(Cue.DENY); given.add(thing); return this; }
        for (int left = thing.amount(); left > 0; left -= 64) {
            var slot = open.stream().filter(s -> !put.containsKey(s)).findFirst();
            var stack = thing.count(Math.min(64, left));
            if (slot.isPresent()) put.put(slot.get(), stack); else given.add(thing.count(left));
            if (slot.isEmpty()) break;
        }
        refresh();
        return this;
    }

    /** Every item this player got from a menu, or got back from one, oldest first. */
    public List<Thing> given() { return List.copyOf(given); }

    /** Types something in the box they were asked to fill in, and presses its button. After a mistake the box is still there, and {@link #mistake()} says why. */
    public PretendPlayer answer(String typed) {
        box();
        var asked = ask;
        Runnable then;
        try { then = asked.read(this, caller(), typed); } catch (IllegalArgumentException wrong) { box = asked.box(wrong.getMessage(), typed); play(Cue.DENY); return this; }
        leaveBox(then, Cue.CLICK);
        return this;
    }

    /** Leaves the server. Everything in a menu, or waiting for an answer, comes back to them. */
    public PretendPlayer leave() { ask = null; box = null; close(); return this; }

    /** Cancels the box, as Escape does too. */
    public PretendPlayer cancelAsk() {
        box();
        var asked = ask;
        leaveBox(() -> asked.canceled(this), Cue.BACK);
        return this;
    }

    private void leaveBox(Runnable then, Cue cue) {
        var from = back;
        int fromPage = backPage;
        ask = null;
        box = null;
        moved = played = false;
        taken.clear();
        then.run();
        if (!moved && from != null) { screen = from; turnTo(fromPage); }
        if (ask == null && menu == null) giveBack();
        if (!played) play(cue);
    }

    public boolean isAsked() { return ask != null; }
    /** Why the last answer was wrong, or null. */
    public String mistake() { return box().wrong() == null ? null : box.wrong().plain(); }
    /** The box as data. */
    public Ask.Box box() {
        if (ask == null) throw new AssertionError(name + " isn't asked to type anything.");
        return box;
    }

    /** Clicks a button in chat, such as {@code "Accept"} for [Accept]. The newest one counts, and each works once. */
    public PretendPlayer clickChat(String button) {
        for (var line : chat.reversed()) for (var part : line.parts()) {
            if (!part.words().equals("[" + button + "]") || part.touch() == null || !(part.touch().click() instanceof Touch.Run run)) continue;
            if (!used.add(run)) throw new AssertionError("The chat button \"" + button + "\" was used before, and works only once.");
            run.run().accept(this);
            return this;
        }
        throw new AssertionError("No chat button called \"" + button + "\". Chat says: " + messages);
    }

    /** Stands in for {@code onimaru.everyone()} in a test. */
    public static Receiver everyone(PretendPlayer... players) { return new PretendGroup(List.of(players), true); }
    /** Stands in for {@code onimaru.all(players)}, such as a team. */
    public static Receiver all(PretendPlayer... players) { return new PretendGroup(List.of(players), false); }

    /** Lets time go by for this player's screen: titles, action bars and chat that are over disappear from pictures. Countdowns go on, and finish. Your own timers don't move. */
    public PretendPlayer pass(Duration time) {
        clock = clock.plus(time);
        // One that finishes can start the next, which then also has some of this time behind it.
        for (var seen = new HashSet<PretendGroup.Counting>(); ; ) {
            var next = counting.stream().filter(c -> !seen.contains(c)).findFirst();
            if (next.isEmpty()) break;
            seen.add(next.get());
            next.get().update();
        }
        if (title != null && titleUntil.compareTo(clock) <= 0) title = null;
        if (actionBar != null && actionBarUntil.compareTo(clock) <= 0) actionBar = null;
        return this;
    }

    Duration now() { return moment != null ? moment : clock; }

    /** Gives this player permissions. Without this they have none. */
    public PretendPlayer allow(String... permissions) { allowed.addAll(List.of(permissions)); return this; }
    /** Who else is online, for commands that take a player. */
    public PretendPlayer online(PretendPlayer... others) { online.addAll(List.of(others)); return this; }

    /** Types a command and presses Enter, such as {@code type(pay, "/pay Alex 50")}. */
    public PretendPlayer type(Command command, String line) { command.run(caller(), line(command, line)); return this; }
    /** The words offered for the end of an unfinished command, such as {@code "/pay Al"}. */
    public List<String> suggestions(Command command, String line) { return command.suggest(caller(), line(command, line)).stream().map(Suggestion::word).toList(); }

    static String check(Command command, String line) {
        var first = line.split(" ", 2)[0];
        if (!first.equals("/" + command.name()) && command.aliases().stream().noneMatch(a -> first.equals("/" + a))) throw new AssertionError("\"" + line + "\" doesn't start with /" + command.name() + ".");
        return line.substring(1);
    }

    private String line(Command command, String line) {
        if (command.permission() != null && !allowed.contains(command.permission())) throw new AssertionError(name + " can't see /" + command.name() + ". Give them its permission with .allow(\"" + command.permission() + "\").");
        return check(command, line);
    }

    private Caller caller() {
        return new Caller() {
            @Override public Receiver receiver() { return PretendPlayer.this; }
            @Override public Viewer viewer() { return PretendPlayer.this; }
            @Override public boolean may(String permission) { return PretendPlayer.this.may(permission); }
            @Override public List<Viewer> players() { return Stream.concat(Stream.of(PretendPlayer.this), online.stream()).<Viewer>map(p -> p).toList(); }
        };
    }

    public boolean isOpen() { return menu != null; }
    public String title() { return look().title().plain(); }
    /** Everything this player was told in chat, oldest first and without the tag. An announcement is one message, with a new line for each of its lines. */
    public List<String> messages() { return List.copyOf(messages); }
    /** Every sound this player heard, oldest first, such as {@code [CLICK, SUCCESS]}. Your own sounds aren't in it. */
    public List<Cue> sounds() { return List.copyOf(cues); }
    /** Every title, oldest first. One with a line under it reads "Level Up / You reached level 5". */
    public List<String> titles() { return List.copyOf(titles); }
    /** Every line shown above the hotbar, oldest first. */
    public List<String> actionBars() { return List.copyOf(actionBars); }
    /** The sidebar as it is now, from top to bottom and starting with its title. Empty without one. */
    public List<String> sidebar() {
        var now = sidebarNow();
        return now == null ? List.of() : Stream.concat(Stream.of(now.title()), now.lines().stream()).map(Text::plain).toList();
    }
    /** The words of every boss bar on the screen now, from top to bottom. {@code hud(false).bars()} also has how full they are. */
    public List<String> bars() { return barsNow().stream().map(b -> b.words().plain()).toList(); }
    /** Everything on the screen now, as data. With chat open, older messages are there too. */
    public Hud hud(boolean chatOpen) { return new Hud(chatOpen ? chat : IntStream.range(0, chat.size()).filter(i -> chatUntil.get(i).compareTo(clock) > 0).mapToObj(chat::get).toList(), title, actionBar, sidebarNow(), barsNow()); }

    private Sidebar sidebarNow() { var view = ownSidebar != null ? ownSidebar : usualSidebar; return view == null ? null : view.apply(this); }
    private List<Bar> barsNow() {
        var all = new LinkedHashMap<>(usualBars);
        all.putAll(ownBars);
        return all.values().stream().map(v -> v.apply(this)).filter(Objects::nonNull).toList();
    }

    List<Problem> problems(Theme theme) {
        var sidebar = sidebarNow();
        return Stream.of(checks.stream().flatMap(c -> c.apply(theme).stream()), sidebar == null ? Stream.<Problem>empty() : StyleCheck.sidebar(sidebar, theme).stream(), StyleCheck.bars(barsNow(), theme).stream()).flatMap(s -> s).distinct().toList();
    }

    void sidebar(Function<Viewer, Sidebar> view, boolean everyone) { if (everyone) usualSidebar = view; else ownSidebar = view; }
    void clearSidebar(boolean everyone) { ownSidebar = null; if (everyone) usualSidebar = null; }
    void bar(String id, Function<Viewer, Bar> view, boolean everyone) { (everyone ? usualBars : ownBars).put(id, view); }
    void hideBar(String id, boolean everyone) {
        ownBars.remove(id);
        if (everyone) usualBars.remove(id);
        else if (usualBars.containsKey(id)) ownBars.put(id, v -> null);
    }

    /** The names of the buttons on the open page, in order. */
    public List<String> buttons() { return look().slots().values().stream().filter(s -> !s.lines().isEmpty()).map(s -> s.lines().getFirst().plain()).toList(); }
    /** The lines under a button's name. */
    public List<String> details(String button) { return look().slots().get(slot(button)).lines().stream().skip(1).map(Text::plain).toList(); }
    /** The picture of a button, for example to test that it shines when it's ready: {@code icon("Miner").glint()}. */
    public Icon icon(String button) { return look().slots().get(slot(button)).icon(); }

    /** The open page as words: every button with everything it says. */
    public String read() {
        return title() + "\n" + look().slots().entrySet().stream().filter(e -> !e.getValue().lines().isEmpty())
            .map(e -> "\n[" + e.getKey() + "] " + e.getValue().lines().stream().map(Text::plain).collect(Collectors.joining("\n    ")) + "\n").collect(Collectors.joining());
    }

    /** The open page as data. */
    public Look look() {
        if (menu == null) throw new AssertionError(name + " has no menu open.");
        return menu.look(page);
    }

    int slot(String button) {
        var found = look().slots().entrySet().stream().filter(e -> !e.getValue().lines().isEmpty() && e.getValue().lines().getFirst().plain().equals(button)).map(Map.Entry::getKey).toList();
        // The header can share its name with a button. The button is the one that's meant.
        if (found.size() > 1) found = found.stream().filter(s -> look().slots().get(s).role() != Look.Role.HEADER).toList();
        if (found.size() != 1) throw new AssertionError((found.isEmpty() ? "No button" : "More than one button") + " called \"" + button + "\" in \"" + title() + "\". There are: " + String.join(", ", buttons()));
        return found.getFirst();
    }

    @Override public UUID id() { return id; }
    @Override public String name() { return name; }
    @Override public boolean may(String permission) { return allowed.contains(permission); }
    @Override public void open(Screen next) { moved = true; ask = null; box = null; back = null; giveBack(); menu = next.draw(this); screen = next; page = 0; }
    @Override public void refresh() { if (menu != null) turnTo(page); }
    @Override public void close() { moved = true; giveBack(); menu = null; screen = null; back = null; }
    @Override public void ask(Ask<?> next) {
        if (!taken.isEmpty()) throw new AssertionError("Items were taken before asking. Ask first and take() them in then(...), or they are lost when the player leaves without answering.");
        box = next.box(null, null);
        ask = next;
        if (menu != null) { back = screen; backPage = page; }
        moved = true;
        menu = null;
        screen = null;
    }
    @Override public List<Thing> things() { return List.copyOf(put.values()); }
    @Override public List<Thing> take() { var all = things(); put.clear(); taken.addAll(all); return all; }
    @Override public void give(List<Thing> things) {
        for (var thing : things) if (missing.contains(thing.icon().id())) throw new IllegalArgumentException("The server doesn't have " + thing.icon().id() + ".");
        taken.clear();
        given.addAll(things);
    }
    @Override public boolean exists(Icon icon) { return !missing.contains(icon.id()); }
    @Override public boolean fits(List<Thing> things) { return room && things.stream().noneMatch(t -> missing.contains(t.icon().id())); }
    private void giveBack() { given.addAll(put.values()); put.clear(); }
    /** What is in the open slots, for pictures. */
    Map<Integer, Thing> put() { return Map.copyOf(put); }
    @Override public void tell(Text message) { tell(message, List.of()); }
    @Override public void tell(Text message, List<Text> under) {
        messages.add(Stream.concat(Stream.of(message), under.stream()).map(Text::plain).collect(Collectors.joining("\n")));
        var lines = new ArrayList<>(List.of(tag == null ? message : tag.plus(message)));
        under.forEach(l -> lines.add(Text.of(Job.LABEL, "  ").plus(l)));
        show(lines);
        for (var line : lines) checks.add(t -> StyleCheck.chat(line, t));
    }
    /** Chat fades after ten seconds, and comes back while a player has it open. */
    private void show(List<Text> lines) { for (var line : lines) { chat.add(line); chatUntil.add(now().plusSeconds(10)); } }
    @Override public void announce(Announcement news) {
        var lines = news.lines();
        messages.add(lines.subList(1, lines.size() - 1).stream().map(l -> l.plain().strip()).collect(Collectors.joining("\n")));
        show(lines);
        checks.add(t -> StyleCheck.announcement(news, t));
        play(Cue.ANNOUNCE);
    }
    @Override public void title(Title shown) {
        title = shown;
        titleUntil = now().plus(shown.stay()).plusMillis(500);
        titles.add(shown.words().plain() + (shown.under() == null ? "" : " / " + shown.under().plain()));
        checks.add(t -> StyleCheck.title(shown, t));
        if (shown.cue() != null) play(shown.cue());
    }
    @Override public void actionBar(Text line) { actionBar(line, Duration.ofSeconds(3)); }
    @Override public void actionBar(Text line, Duration time) {
        actionBar = line;
        actionBarUntil = now().plus(time);
        actionBars.add(line.plain());
        checks.add(t -> StyleCheck.actionBar(line, t));
    }

    @Override public void sidebar(Function<Viewer, Sidebar> view) { sidebar(view, false); }
    @Override public void clearSidebar() { clearSidebar(false); }
    @Override public void bar(String id, Function<Viewer, Bar> view) { bar(id, view, false); }
    @Override public void hideBar(String id) { hideBar(id, false); }
    /** A pretend player always sees the newest values. */
    @Override public void redraw() { }
    @Override public Countdown countdown(String id, Duration time, BiFunction<Viewer, Duration, Bar> bar, Runnable done) { return new PretendGroup(List.of(this), false).countdown(id, time, bar, done); }

    @Override public void play(Cue cue) { played = true; cues.add(cue); }
    @Override public void play(Sound sound) { played = true; }

    @Override public void turnTo(int next) {
        if (screen == null) return;
        menu = screen.draw(this);
        page = Math.max(0, Math.min(menu.pages() - 1, next));
        put.entrySet().removeIf(e -> { if (look().open().contains(e.getKey())) return false; given.add(e.getValue()); return true; });
    }

    @Override public <T> T as(Class<T> type) {
        if (!stands.containsKey(type)) throw new AssertionError("This menu asked for a " + type.getSimpleName() + ". Give the pretend player one with .with(" + type.getSimpleName() + ".class, ...).");
        return type.cast(stands.get(type));
    }
}
