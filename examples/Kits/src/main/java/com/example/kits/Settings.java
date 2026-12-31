package com.example.kits;

import onimaru.config.About;
import onimaru.config.Between;
import onimaru.menu.Icon;
import onimaru.sound.SoundSet;
import onimaru.text.Job;
import onimaru.text.Shade;
import onimaru.text.Template;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Everything in config.yml. */
@About("Settings of the Kits plugin. After a change, type /kits reload.")
public record Settings(
    @About("How much money players start with.") @Between int startMoney,
    @About("How the menus sound.") SoundSet sounds,
    @About("Every kit, in the order the menu shows them. To make one, copy another and give it a new name.\nLeave out permission if everyone can take it.") Map<String, Kit> kits,
    @About("What players are told. Words like {kit} are filled in.") Messages messages) {

    public record Messages(Template got, Template bought, Template denied) { }

    /** What the file has until the owner changes it. */
    public static Settings usual() {
        var kits = new LinkedHashMap<String, Kit>();
        kits.put("Starter", new Kit(Shade.PINK, Icon.of("bread"), "Stone tools and bread to get going.", 0, Duration.ofHours(1), Optional.empty(),
            items("stone_sword", 1, "stone_pickaxe", 1, "stone_axe", 1, "bread", 16)));
        kits.put("Miner", new Kit(Shade.AQUA, Icon.of("iron_pickaxe"), "Iron tools and light for a long dig.", 500, Duration.ofHours(6), Optional.empty(),
            items("iron_pickaxe", 1, "iron_shovel", 1, "iron_helmet", 1, "torch", 64, "cooked_beef", 16)));
        kits.put("Warrior", new Kit(Shade.RED, Icon.of("diamond_sword"), "A diamond sword and iron armor.", 1_500, Duration.ofHours(12), Optional.empty(),
            items("diamond_sword", 1, "iron_helmet", 1, "iron_chestplate", 1, "iron_leggings", 1, "iron_boots", 1, "golden_apple", 3)));
        kits.put("Archer", new Kit(Shade.GREEN, Icon.of("bow"), "A bow, a crossbow and plenty of arrows.", 1_200, Duration.ofHours(12), Optional.empty(),
            items("bow", 1, "crossbow", 1, "arrow", 64, "spectral_arrow", 16, "leather_chestplate", 1, "leather_boots", 1)));
        kits.put("Builder", new Kit(Shade.ORANGE, Icon.of("bricks"), "Blocks and lights for your next house.", 800, Duration.ofHours(6), Optional.empty(),
            items("bricks", 64, "oak_planks", 64, "stone_bricks", 64, "glass", 64, "lantern", 16, "iron_axe", 1)));
        kits.put("VIP", new Kit(Shade.PURPLE, Icon.of("golden_apple"), "Diamond tools and treats for VIPs.", 0, Duration.ofDays(1), Optional.of("kits.vip"),
            items("diamond_sword", 1, "diamond_pickaxe", 1, "diamond_axe", 1, "golden_apple", 8, "ender_pearl", 8, "experience_bottle", 32)));
        return new Settings(2_000, SoundSet.soft(), kits, new Messages(
            Template.of("You got the {kit} kit."),
            Template.of("You bought the {kit} kit for <money>{price}</money>."),
            Template.of(Job.DANGER, "You can't take the {kit} kit. {why}.")));
    }

    private static Map<Icon, Integer> items(Object... namesAndAmounts) {
        var items = new LinkedHashMap<Icon, Integer>();
        for (int i = 0; i < namesAndAmounts.length; i += 2) items.put(Icon.of((String) namesAndAmounts[i]), (Integer) namesAndAmounts[i + 1]);
        return items;
    }
}
