package com.example.kits;

import java.util.UUID;

/** What the kits need from the server. Tests use a simple version of it. */
public interface People {
    boolean allowed(UUID player, String permission);
    /** Whether the player has room for everything in it. */
    boolean fits(UUID player, Kit kit);
    void give(UUID player, Kit kit);
}
