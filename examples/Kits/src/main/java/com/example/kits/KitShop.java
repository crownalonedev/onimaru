package com.example.kits;

import onimaru.menu.Details;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Who can take which kit, and when. Kits go by name, because a reload can change what's in them. Cooldowns are kept in memory, like the balances. */
public final class KitShop {
    /** One thing that stops a player, such as "You need: $300 more". */
    public record Problem(String label, String value) { }
    private record Taken(UUID player, String kit) { }

    private final Supplier<Settings> settings;
    private final Bank bank;
    private final People people;
    private final InstantSource clock;
    private final Map<Taken, Instant> takenAt = new HashMap<>();

    public KitShop(Supplier<Settings> settings, Bank bank, People people, InstantSource clock) { this.settings = settings; this.bank = bank; this.people = people; this.clock = clock; }

    public Settings settings() { return settings.get(); }
    /** The kit as it is now, or null when it's gone. */
    public Kit kit(String name) { return settings().kits().get(name); }
    public int balance(UUID player) { return bank.balance(player); }

    /** How long until the player can take this kit again, or zero. */
    public Duration cooldown(UUID player, String name) {
        var taken = takenAt.get(new Taken(player, name));
        var left = taken == null ? Duration.ZERO : Duration.between(clock.instant(), taken.plus(kit(name).cooldown()));
        return left.isNegative() ? Duration.ZERO : left;
    }

    /** Why the player can't have this kit now. Empty means it's ready. */
    public List<Problem> problems(UUID player, String name) {
        var kit = kit(name);
        if (kit == null) return List.of(new Problem("Status", "Not sold anymore"));
        if (kit.permission().isPresent() && !people.allowed(player, kit.permission().get())) return List.of(new Problem("Needs", name + " rank"));
        var found = new ArrayList<Problem>();
        var left = cooldown(player, name);
        if (!left.isZero()) found.add(new Problem("Ready in", Details.time(left)));
        int missing = kit.price() - bank.balance(player);
        if (missing > 0) found.add(new Problem("You need", Details.dollars(missing) + " more"));
        return found;
    }

    /** The same, and whether the items fit. This is what counts at the moment of taking it. */
    public List<Problem> problemsNow(UUID player, String name) {
        var found = new ArrayList<>(problems(player, name));
        if (kit(name) != null && !people.fits(player, kit(name))) found.add(new Problem("Inventory", "Make some room first"));
        return found;
    }

    /** Checks everything again, then hands over the kit. Returns what went wrong, or nothing if the player got it. */
    public List<Problem> take(UUID player, String name) {
        var problems = problemsNow(player, name);
        if (!problems.isEmpty()) return problems;
        var kit = kit(name);
        people.give(player, kit);
        bank.take(player, kit.price());
        takenAt.put(new Taken(player, name), clock.instant());
        return List.of();
    }
}
