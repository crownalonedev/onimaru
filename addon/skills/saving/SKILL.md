---
name: saving
description: Use when an Onimaru plugin has to remember something about players after a restart, such as cooldowns, claimed rewards, streaks, stats, homes or bought things, or when it takes or gives money.
---

# Saving players' data

Onimaru has nothing of its own for this. What a plugin keeps only in memory is gone after every restart: a cooldown starts over, and a paid one-time thing can be bought again. If the plugin you're working on does that, tell the owner, even when they asked for something else.

| What | Where |
|---|---|
| Money | The economy the server already has, through Vault. Never a balance of your own, unless the owner asks for one |
| One small thing for each player: a cooldown, a claim, a streak | A text file with a line for each change, as below |
| Something tied to an online player or an item | Paper's `PersistentDataContainer` |
| A lot for each player, or shared by several servers | A database. Ask the owner first |

## The order that never cheats anyone

In the click, all on the main thread:

1. Check everything again: permission, cooldown, money, and `viewer.whyNot(things)` for room.
2. **Save.** If that fails, `deny` with "That couldn't be saved. Please tell the server staff." and stop.
3. Charge. If that fails, take back what was saved and stop.
4. Give.

This way a crash in between can't give anything twice, and a full inventory never costs money.

## A file with a line for each change

```java
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

/** When each player took each kit, in memory and in a file. Every time adds one line, so a crash loses nothing. */
public final class Taken {
    private final Path file;
    private final Map<UUID, Map<String, Instant>> taken = new HashMap<>();
    private final List<String> unreadable = new ArrayList<>();

    public Taken(Path file) throws IOException {
        this.file = file;
        Files.createDirectories(file.toAbsolutePath().getParent());
        if (!Files.exists(file)) return;
        for (var line : Files.readAllLines(file)) if (!line.isBlank()) try {
            var parts = line.strip().split(" ", 3);                          // the name comes last, because it can have spaces
            remember(UUID.fromString(parts[0]), parts[2], Instant.parse(parts[1]));
        } catch (RuntimeException no) { unreadable.add(line); }
        if (!unreadable.isEmpty()) Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
        var lines = new ArrayList<String>();                                 // from here on one line for each, and the newest
        taken.forEach((player, kits) -> kits.forEach((kit, when) -> lines.add(line(player, kit, when))));
        var next = file.resolveSibling(file.getFileName() + ".new");
        Files.write(next, lines);
        Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);         // never half a file
    }

    /** Null when they never took it. */
    public Instant when(UUID player, String kit) { return taken.getOrDefault(player, Map.of()).get(kit); }

    /** Lines that made no sense. The file as it was is kept with .broken behind its name. Log them. */
    public List<String> unreadable() { return List.copyOf(unreadable); }

    /** Call this before giving anything. When it throws, nothing was saved: give nothing and charge nothing. */
    public void save(UUID player, String kit, Instant when) throws IOException {
        Files.writeString(file, "\n" + line(player, kit, when) + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        remember(player, kit, when);
    }

    private void remember(UUID player, String kit, Instant when) { taken.computeIfAbsent(player, p -> new HashMap<>()).put(kit, when); }
    private static String line(UUID player, String kit, Instant when) { return player + " " + when + " " + kit; }
}
```

Make it in `onEnable` with `getDataFolder().toPath().resolve("taken.txt")`, and log `unreadable()`. If it throws, let the plugin stop: starting with nothing would give everything out again.

- **The key is the player's id and the thing.** With only the name of the thing, one player's cooldown stops everyone. Never the player's name: it can change.
- **Save when it happens**, not every few minutes or in `onDisable`: a crash runs neither.
- Never put this in `config.yml`: that file is the owner's.
- The menus get this class, or an interface with `when` and `save`, so tests can use a folder from `@TempDir`.

## Test

- After `new Taken(file)` on the same file, everything is still there.
- Two players: one takes it, and the other still can.
- A line with nonsense in it costs only that line.
- `save` throws (make a folder with the file's name): nothing given, nothing charged, and the player reads why.
