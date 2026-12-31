package com.example.kits;

import onimaru.menu.Thing;
import onimaru.menu.Viewer;
import onimaru.paper.Onimaru;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** The real server's side of the kits. */
record ServerPeople(Onimaru onimaru) implements People {
    @Override public boolean allowed(UUID player, String permission) { return viewer(player).may(permission); }
    @Override public boolean fits(UUID player, Kit kit) { return viewer(player).fits(things(kit)); }
    @Override public void give(UUID player, Kit kit) { viewer(player).give(things(kit)); }

    private static List<Thing> things(Kit kit) { return kit.contents().entrySet().stream().map(e -> Thing.of(e.getKey(), e.getValue())).toList(); }
    private Viewer viewer(UUID id) { return onimaru.viewer(Objects.requireNonNull(Bukkit.getPlayer(id), "That player isn't online.")); }
}
