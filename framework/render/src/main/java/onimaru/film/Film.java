package onimaru.film;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import onimaru.animation.Animation;
import onimaru.animation.AnimationFiles;
import onimaru.animation.AnimationMistakes;
import onimaru.animation.Timeline;
import onimaru.render.GameFiles;
import onimaru.render.GameSounds;
import onimaru.render.Shapes;
import onimaru.text.Theme;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Looks at the animations of a plugin without starting Minecraft.
 * <pre>
 *   view                    opens the viewer in the browser, until it's stopped
 *   serve                   the same without opening a browser
 *   shoot reveal            saves build/animations/reveal.png and reveal.txt
 *   shoot reveal 0,12,30    the same for chosen ticks, up to 16
 *   shoot reveal item=stone the same with something else filled in than the preview
 *   shoot all               every animation
 *   check reveal            only the numbers
 * </pre>
 * It ends with 1 when it couldn't do its work, such as a mistake in a file.
 */
public final class Film implements AutoCloseable {
    private static final String VERSION = "1.21.11";
    private static final int PORT = 4174, CELL = 260, MOST = 8;

    private final AnimationFiles files;
    private final Path folder;
    private final GameFiles game;
    private final Shapes shapes;
    private final GameSounds sounds;
    /** Filled in instead of the preview. */
    private final Map<String, String> instead = new HashMap<>();
    private HttpServer server;
    private volatile CompletableFuture<String> waiting;

    private Film(Path folder, GameFiles game, Theme theme) {
        this.folder = folder;
        this.game = game;
        files = AnimationFiles.in(folder);
        shapes = new Shapes(game, theme);
        sounds = GameSounds.installed(game.version());
    }

    /** The animations in a folder, with the Minecraft on this computer and the custom items of the plugin's test server. */
    public static Film of(Path folder) { return new Film(folder, GameFiles.installed(VERSION).textures(Path.of("run/textures")), Theme.standard()); }

    public static void main(String... args) throws Exception {
        int code = 0;
        var what = args.length == 0 ? "view" : args[0];
        try (var film = of(Path.of(System.getProperty("animations", "src/main/resources/animations")))) {
            switch (what) {
                case "view", "serve" -> film.view(what.equals("view"));
                case "shoot", "check" -> {
                    if (args.length < 2) throw new IllegalArgumentException("Say which one: " + what + " <name>, or " + what + " all. There is " + film.files.names() + ".");
                    var ticks = Arrays.stream(args).skip(2).filter(a -> !a.contains("=")).findFirst().map(a -> Arrays.stream(a.split(",")).map(t -> Integer.parseInt(t.strip())).toList()).orElse(null);
                    Arrays.stream(args).skip(2).filter(a -> a.contains("=")).forEach(a -> film.instead.put(a.substring(0, a.indexOf('=')), a.substring(a.indexOf('=') + 1)));
                    for (var name : args[1].equals("all") ? film.files.names() : List.of(args[1])) {
                        try {
                            var review = film.review(name);
                            if (what.equals("shoot")) { var picture = film.shoot(name, ticks); System.out.println("Picture: " + picture.toAbsolutePath()); }
                            System.out.println(review.text(film.timeline(name)));
                        } catch (AnimationMistakes mistakes) { mistakes.problems().forEach(System.err::println); code = 1; }
                    }
                }
                default -> throw new IllegalArgumentException("Use view, serve, shoot <name> [ticks] [name=value] or check <name>.");
            }
        } catch (NumberFormatException e) { System.err.println("Ticks are numbers with commas, like 0,12,30."); code = 1;
        } catch (IllegalArgumentException | IllegalStateException e) { System.err.println(e.getMessage()); code = 1; }
        System.exit(code);                                                  // the little web server would keep it running
    }

    /** With the example values from the file filled in. */
    public Timeline timeline(String name) { var animation = Animation.read(name, files); var values = new HashMap<>(animation.preview()); values.putAll(instead); return animation.fill(values); }

    public Review review(String name) { return Review.of(timeline(name), shapes, sounds); }

    public List<String> names() { return files.names(); }

    /** The first and last tick with something in it, the texts, the moments, then the keys and sounds that are furthest from those, up to eight. */
    static List<Integer> ticks(Timeline timeline) {
        int first = 0, last = timeline.length() - 1;
        while (first < last && !seen(timeline, first)) first++;
        while (last > first && !seen(timeline, last)) last--;
        var out = new TreeSet<>(List.of(first, last));
        int near = Math.max(1, timeline.length() / 40);
        // Every text once it can be read, then the moments.
        for (var lane : timeline.lanes().stream().filter(l -> l.text()).limit(3).toList()) { var read = settled(lane); if (read.isPresent()) add(out, read.getAsInt(), near, first, last); }
        for (var beat : timeline.beats()) if (out.size() < MOST) add(out, beat.at(), near, first, last);
        var keys = new TreeSet<Integer>();
        timeline.noises().forEach(n -> keys.add(n.at()));
        timeline.lanes().forEach(l -> l.keys().stream().filter(k -> l.shown(k) != null && Review.size(l.played(k)) > .1).forEach(keys::add));
        while (out.size() < MOST) {
            var best = keys.stream().max(Comparator.comparingInt(k -> out.stream().mapToInt(o -> Math.abs(o - k)).min().orElse(0)));
            if (best.isEmpty() || !add(out, best.get(), Math.max(near, timeline.length() / 16), first, last)) break;
        }
        // Then the middle of the longest gaps.
        while (out.size() < MOST) {
            int from = first, wide = 0;
            for (int tick : out) { var next = out.higher(tick); if (next != null && next - tick > wide) { wide = next - tick; from = tick; } }
            if (wide < Math.max(2, timeline.length() / 8)) break;
            out.add(from + wide / 2);
        }
        return List.copyOf(out);
    }

    private static boolean add(TreeSet<Integer> to, int tick, int near, int first, int last) { return tick > first && tick < last && to.stream().allMatch(o -> Math.abs(o - tick) >= near) && to.add(tick); }

    /** The first tick it's nearly as big as it gets. */
    private static java.util.OptionalInt settled(onimaru.animation.Lane lane) {
        double most = java.util.stream.IntStream.range(lane.from(), lane.until()).filter(t -> lane.shown(t) != null).mapToDouble(t -> Review.size(lane.exact(t))).max().orElse(0);
        return java.util.stream.IntStream.range(lane.from(), lane.until()).filter(t -> lane.shown(t) != null && lane.keys().contains(t) && Review.size(lane.exact(t)) > most * .85).findFirst();
    }

    private static boolean seen(Timeline timeline, int tick) { return timeline.lanes().stream().anyMatch(l -> l.shown(tick) != null && Review.size(l.played(tick)) > .1); }

    /** Saves one picture with these ticks from the front, the side and the top, and the numbers next to it. Null picks the ticks. */
    public Path shoot(String name, List<Integer> ticks) {
        var timeline = timeline(name);
        if (ticks == null) ticks = ticks(timeline);
        for (int tick : ticks) if (tick < 0 || tick > timeline.length()) throw new IllegalArgumentException(name + " has ticks 0 to " + timeline.length() + ", not " + tick + ".");
        if (ticks.isEmpty() || ticks.size() > 16) throw new IllegalArgumentException("Pick 1 to 16 ticks for one picture.");
        ticks = ticks.stream().map(t -> Math.min(t, timeline.length() - 1)).distinct().sorted().toList();
        try {
            start(0);
            waiting = new CompletableFuture<>();
            var profile = Files.createTempDirectory("onimaru-browser");
            var address = "http://127.0.0.1:" + server.getAddress().getPort() + "/?shoot=" + name + "&cell=" + CELL + "&ticks=" + String.join(",", ticks.stream().map(String::valueOf).toList());
            var browser = new ProcessBuilder(browser(), "--headless=new", "--enable-unsafe-swiftshader", "--no-first-run", "--no-default-browser-check", "--disable-extensions", "--user-data-dir=" + profile, address)
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            try {
                var answer = waiting.get(60, TimeUnit.SECONDS);
                if (!answer.startsWith("data:image/png;base64,")) throw new IllegalStateException("The picture couldn't be made: " + answer);
                var out = Path.of("build/animations", name + ".png");
                Files.createDirectories(out.getParent());
                Files.write(out, Base64.getDecoder().decode(answer.substring(answer.indexOf(',') + 1)));
                Files.writeString(out.resolveSibling(name + ".txt"), Review.of(timeline, shapes, sounds).text(timeline));
                return out;
            } catch (TimeoutException slow) { throw new IllegalStateException("The browser didn't answer in a minute, so there's no picture. The numbers still work: check " + name + "."); }
            finally {
                browser.descendants().forEach(ProcessHandle::destroyForcibly);
                browser.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
                delete(profile);
            }
        } catch (IOException e) { throw new IllegalStateException("The picture couldn't be made: " + e.getMessage());
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) { throw new IllegalStateException(e); }
    }

    private static void delete(Path folder) {
        try (var all = Files.walk(folder)) { all.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete); } catch (IOException stillUsed) { folder.toFile().deleteOnExit(); }
    }

    /** Edge or Chrome, whichever is there. */
    private static String browser() {
        var places = new ArrayList<String>();
        if (System.getenv("ONIMARU_BROWSER") != null) places.add(System.getenv("ONIMARU_BROWSER"));
        for (var root : new String[]{System.getenv("ProgramFiles(x86)"), System.getenv("ProgramFiles"), System.getenv("LOCALAPPDATA")}) if (root != null) { places.add(root + "/Microsoft/Edge/Application/msedge.exe"); places.add(root + "/Google/Chrome/Application/chrome.exe"); }
        places.addAll(List.of("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome", "/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge", "/usr/bin/google-chrome", "/usr/bin/chromium", "/usr/bin/chromium-browser", "/usr/bin/microsoft-edge"));
        return places.stream().filter(p -> new File(p).canExecute()).findFirst().orElseThrow(() -> new IllegalStateException("A picture needs Edge or Chrome, and neither was found. Set ONIMARU_BROWSER to where one is."));
    }

    private void view(boolean open) throws IOException, InterruptedException {
        start(PORT);
        var address = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
        System.out.println("The viewer is at " + address + "\nChanged files show up by themselves. Press Ctrl+C to stop it.");
        if (open && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) try { Desktop.getDesktop().browse(URI.create(address)); } catch (IOException | UnsupportedOperationException noBrowser) { /* the address is in the console */ }
        Thread.currentThread().join();
    }

    /* ---------- the little web server, only for this computer ---------- */
    private void start(int port) throws IOException {
        if (server != null) return;
        var here = InetAddress.getByName("127.0.0.1");
        try { server = HttpServer.create(new InetSocketAddress(here, port), 0); } catch (BindException taken) { server = HttpServer.create(new InetSocketAddress(here, 0), 0); }
        server.setExecutor(Executors.newFixedThreadPool(4, run -> { var t = new Thread(run); t.setDaemon(true); return t; }));
        server.createContext("/", this::answer);
        server.start();
    }

    private void answer(HttpExchange call) throws IOException {
        try (call) {
            // Other pages in the browser can't ask it for anything.
            var host = call.getRequestHeaders().getFirst("Host");
            var origin = call.getRequestHeaders().getFirst("Origin");
            var from = call.getRequestHeaders().getFirst("Sec-Fetch-Site");
            if (host == null || !host.matches("(127\\.0\\.0\\.1|localhost):" + server.getAddress().getPort()) || origin != null && !origin.equals("http://" + host) || from != null && !from.equals("same-origin") && !from.equals("none")) { send(call, 403, "text/plain", new byte[0]); return; }
            var path = call.getRequestURI().getPath();
            var asked = new HashMap<String, String>();
            if (call.getRequestURI().getRawQuery() != null) for (var pair : call.getRequestURI().getRawQuery().split("&")) { int is = pair.indexOf('='); if (is > 0) asked.put(pair.substring(0, is), URLDecoder.decode(pair.substring(is + 1), StandardCharsets.UTF_8)); }
            switch (path) {
                case "/list" -> json(call, list());
                case "/scene" -> json(call, scene(asked.getOrDefault("name", "")));
                case "/sound" -> {
                    var file = sounds.recording(asked.getOrDefault("type", ""));
                    if (file.isEmpty()) send(call, 404, "text/plain", new byte[0]); else send(call, 200, "audio/ogg", Files.readAllBytes(file.get()));
                }
                case "/picture" -> { var picture = new String(call.getRequestBody().readAllBytes(), StandardCharsets.UTF_8); send(call, 200, "text/plain", new byte[0]); if (waiting != null) waiting.complete(picture); }
                default -> {
                    var name = path.equals("/") ? "/index.html" : path;
                    if (name.contains("..")) { send(call, 404, "text/plain", new byte[0]); return; }
                    try (var in = Film.class.getResourceAsStream("/onimaru/viewer" + name)) {
                        if (in == null) { send(call, 404, "text/plain", new byte[0]); return; }
                        send(call, 200, name.endsWith(".html") ? "text/html; charset=utf-8" : name.endsWith(".js") ? "text/javascript; charset=utf-8" : name.endsWith(".css") ? "text/css; charset=utf-8" : "text/plain", in.readAllBytes());
                    }
                }
            }
        }
    }

    private static void send(HttpExchange call, int code, String type, byte[] bytes) throws IOException {
        call.getResponseHeaders().set("Content-Type", type);
        call.getResponseHeaders().set("Cache-Control", "no-store");
        call.sendResponseHeaders(code, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) call.getResponseBody().write(bytes);
    }

    private static void json(HttpExchange call, JsonObject object) throws IOException { send(call, 200, "application/json; charset=utf-8", object.toString().getBytes(StandardCharsets.UTF_8)); }

    private JsonObject list() {
        var names = new JsonArray();
        long stamp = 0;
        for (var name : files.names()) { names.add(name); stamp = stamp * 31 + folder.resolve(name + ".json").toFile().lastModified(); }
        var out = new JsonObject();
        out.add("names", names);
        out.addProperty("stamp", stamp + "," + names.size());
        return out;
    }

    /** One at a time, because the pictures of the game are kept in memory. */
    private synchronized JsonObject scene(String name) {
        try { var timeline = timeline(name); return Scene.of(timeline, shapes, Review.of(timeline, shapes, sounds)); } catch (RuntimeException wrong) {
            var problems = new JsonArray();
            (wrong instanceof AnimationMistakes m ? m.problems() : List.of(String.valueOf(wrong))).forEach(problems::add);
            var out = new JsonObject();
            out.add("problems", problems);
            return out;
        }
    }

    @Override public void close() throws IOException { if (server != null) server.stop(0); game.close(); }
}
