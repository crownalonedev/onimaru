package com.example.kits;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntSupplier;

/** Everyone's money, in whole dollars. Kept in memory, so a restart puts everyone back to the start. */
public final class Bank {
    private final IntSupplier start;
    private final Map<UUID, Integer> balances = new HashMap<>();

    /** {@code start} is what someone has before they spend anything. */
    public Bank(IntSupplier start) { this.start = start; }

    public int balance(UUID player) { return balances.getOrDefault(player, start.getAsInt()); }

    public void take(UUID player, int amount) {
        if (amount < 0 || amount > balance(player)) throw new IllegalArgumentException("Can't take $" + amount + " from a balance of $" + balance(player) + ".");
        balances.put(player, balance(player) - amount);
    }
}
