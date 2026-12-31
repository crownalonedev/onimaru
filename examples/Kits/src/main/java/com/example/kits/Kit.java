package com.example.kits;

import onimaru.config.About;
import onimaru.config.Between;
import onimaru.menu.Icon;
import onimaru.text.Shade;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/** One kit and its rules, as they are in the config. Its name is the one it has there. */
public record Kit(
    Shade color,
    Icon icon,
    String about,
    @About("0 is free.") @Between int price,
    @About("How long until a player can take it again.") Duration cooldown,
    @About("Only players with this permission can take it.") Optional<String> permission,
    @About("What's inside, and how many of each.") @Between(least = 1, most = 64) Map<Icon, Integer> contents) {

    public boolean free() { return price == 0; }
}
