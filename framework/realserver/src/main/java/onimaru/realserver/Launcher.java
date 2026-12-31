package onimaru.realserver;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;

/** Starts a server of its own next to the demo server, twice: the first one ends in a crash, and the second one looks at what that left behind. */
public final class Launcher {
    private Launcher() { }

    public static void main(String... args) throws IOException, InterruptedException {
        Path files = Path.of(args[0]), plugin = Path.of(args[1]), run = Path.of(args[2]);
        var server = files.resolve("versions/1.21.11/paper-1.21.11.jar");
        // Only you can accept Minecraft's EULA. This uses the file from the demo server, where you did.
        if (!Files.isRegularFile(server) || !Files.isRegularFile(files.resolve("eula.txt")) || !Files.readString(files.resolve("eula.txt")).contains("eula=true")) stop("Start the demo server once with start-server.cmd first, and accept the EULA there.");
        for (var old : List.of("world", "plugins", "result.txt")) delete(run.resolve(old));
        Files.createDirectories(run.resolve("plugins"));
        Files.copy(files.resolve("eula.txt"), run.resolve("eula.txt"), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(plugin, run.resolve("plugins/test.jar"));
        Files.writeString(run.resolve("server.properties"), """
            server-ip=127.0.0.1
            server-port=25598
            online-mode=false
            level-type=minecraft\\:flat
            generate-structures=false
            spawn-monsters=false
            view-distance=4
            simulation-distance=4
            pause-when-empty-seconds=-1
            """);
        Files.writeString(run.resolve("bukkit.yml"), "settings:\n  allow-end: false\n  shutdown-message: Done\n");
        var path = new ArrayList<String>(List.of(server.toString()));
        // That folder also has the libraries of other plugins, so this takes the server's own list.
        try (var jars = Files.list(Path.of(args[3]))) {
            var newest = jars.filter(p -> p.toString().endsWith(".jar")).max(Comparator.comparingLong(p -> p.toFile().lastModified())).orElseThrow();
            try (var zip = new ZipFile(newest.toFile()); var list = zip.getInputStream(zip.getEntry("META-INF/libraries.list"))) {
                for (var line : new String(list.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) path.add(files.resolve("libraries").resolve(line.split("\t")[2]).toString());
            }
        }
        for (var part : List.of("play", "after")) {
            var argfile = run.resolve("classpath.txt");
            Files.writeString(argfile, "-cp \"" + String.join(File.pathSeparator, path).replace('\\', '/') + "\"");
            var process = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "-Xmx2G", "-Dpart=" + part, "@classpath.txt", "org.bukkit.craftbukkit.Main", "--nogui").directory(run.toFile())
                .redirectErrorStream(true).redirectOutput(run.resolve(part + ".log").toFile()).start();
            process.getOutputStream().close();
            if (!process.waitFor(5, TimeUnit.MINUTES)) { process.destroyForcibly(); stop("The server took more than 5 minutes. See " + run.resolve(part + ".log")); }
        }
        var result = Files.isRegularFile(run.resolve("result.txt")) ? Files.readAllLines(run.resolve("result.txt")) : List.<String>of();
        result.forEach(System.out::println);
        if (result.isEmpty() || !result.getLast().equals("END") || result.stream().anyMatch(l -> l.startsWith("FAILED"))) stop("Something failed. The whole logs are in " + run);
    }

    private static void stop(String why) { System.err.println(why); System.exit(1); }

    private static void delete(Path path) throws IOException {
        if (!Files.exists(path)) return;
        try (var all = Files.walk(path)) { for (var p : all.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
    }
}
