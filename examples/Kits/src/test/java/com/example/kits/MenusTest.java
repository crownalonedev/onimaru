package com.example.kits;

import onimaru.config.Config;
import onimaru.test.PretendPlayer;
import onimaru.test.Studio;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Draws every menu into build/menus and clicks through them. */
class MenusTest {
    static Studio studio;
    final PretendPlayer player = new PretendPlayer("Steve");
    final List<String> given = new ArrayList<>();
    boolean vip;
    boolean room = true;
    Instant now = Instant.EPOCH;
    Settings settings = Settings.usual();
    final Bank bank = new Bank(() -> settings.startMoney());
    final Menus menus = new Menus(new KitShop(() -> settings, bank, new People() {
        @Override public boolean allowed(UUID id, String permission) { assertEquals("kits.vip", permission); return vip; }
        @Override public boolean fits(UUID id, Kit kit) { return room; }
        @Override public void give(UUID id, Kit kit) { given.add(settings.kits().entrySet().stream().filter(e -> e.getValue() == kit).findFirst().orElseThrow().getKey()); }
    }, () -> now));

    @BeforeAll static void open() { studio = Studio.minecraft("1.21.11"); }
    @AfterAll static void close() throws Exception { studio.close(); }

    boolean says(String button, String words) { return player.details(button).toString().contains(words); }
    void cantClick(String button) { assertTrue(assertThrows(AssertionError.class, () -> player.click(button)).getMessage().contains("does nothing")); }

    @Test void looks() {
        player.open(menus.main());
        studio.shoot("main", player);
        for (var kit : settings.kits().keySet()) studio.shoot("main-" + kit.toLowerCase(), player, kit);
        studio.shoot("main-balance", player, "Your Balance");
        vip = true;
        player.refresh();
        studio.shoot("main-vip-ready", player, "VIP");
        settings.kits().forEach((name, kit) -> {
            if (kit.free()) return;
            player.open(menus.buy(name));
            studio.shoot("buy-" + name.toLowerCase(), player, name);
        });
        studio.shoot("buy-ready", player, "Buy Kit");
        studio.shoot("buy-cancel", player, "Cancel");
        player.open(menus.main());
        player.click("Starter").click("Warrior").click("Buy Kit");
        studio.shoot("main-waiting", player, "Starter");
        studio.shoot("main-too-expensive", player, "Archer");
        studio.shoot("main-waiting-and-too-expensive", player, "Warrior");
        player.open(menus.buy("Archer"));
        studio.shoot("buy-blocked", player, "Can't Buy Yet");
    }

    @Test void buyingAsksFirstThenTakesTheMoneyOnce() {
        player.open(menus.main());
        player.click("Miner");
        assertEquals("Buy » Miner", player.title());
        assertEquals(List.of(), given);
        player.click("Cancel");
        assertEquals("Kits", player.title());
        assertEquals(2_000, bank.balance(player.id()));
        player.click("Miner").click("Buy Kit");
        assertEquals(List.of("Miner"), given);
        assertEquals(1_500, bank.balance(player.id()));
        assertEquals("You bought the Miner kit for $500.", player.messages().getLast());
        assertTrue(says("Miner", "Ready in: 6h"));
        cantClick("Miner");
    }

    @Test void freeKitComesBackWhenItsCooldownEnds() {
        player.open(menus.main());
        player.click("Starter");
        assertEquals(List.of("You got the Starter kit."), player.messages());
        assertEquals(2_000, bank.balance(player.id()));
        now = now.plus(Duration.ofHours(1)).minusSeconds(1);
        player.refresh();
        assertTrue(says("Starter", "Ready in: 1s"));
        cantClick("Starter");
        now = now.plusSeconds(1);
        player.refresh();
        player.click("Starter");
        assertEquals(List.of("Starter", "Starter"), given);
    }

    @Test void vipNeedsItsPermission() {
        player.open(menus.main());
        assertTrue(says("VIP", "Needs: VIP rank"));
        cantClick("VIP");
        vip = true;
        player.refresh();
        vip = false;                                    // the rank ran out while the menu was open
        player.click("VIP");
        assertEquals(List.of(), given);
        vip = true;
        player.refresh();
        player.click("VIP");
        assertEquals(List.of("VIP"), given);
    }

    @Test void tooExpensiveSaysHowMuchIsMissing() {
        bank.take(player.id(), 1_000);
        player.open(menus.main());
        assertTrue(says("Archer", "You need: $200 more"));
        cantClick("Archer");
    }

    @Test void confirmLeftOpenChecksAgain() {
        player.open(menus.main());
        player.click("Warrior");
        bank.take(player.id(), 1_000);
        player.click("Buy Kit");
        assertEquals(List.of(), given);
        assertEquals(1_000, bank.balance(player.id()));
        assertEquals("You can't take the Warrior kit. You need: $500 more.", player.messages().getLast());
        assertTrue(says("Can't Buy Yet", "You need: $500 more"));
        cantClick("Can't Buy Yet");
    }

    @Test void aFullInventoryCostsNothing() {
        room = false;
        player.open(menus.main());
        player.click("Miner");
        assertTrue(says("Can't Buy Yet", "Inventory: Make some room first"));
        player.open(menus.main());
        player.click("Starter");
        assertEquals("You can't take the Starter kit. Inventory: Make some room first.", player.messages().getLast());
        assertEquals(List.of(), given);
        assertTrue(says("Starter", "Status: Ready"));
    }

    /** The settings with one kit changed, or taken out with null. */
    Settings with(String name, Kit kit) {
        var kits = new LinkedHashMap<>(settings.kits());
        if (kit == null) kits.remove(name); else kits.put(name, kit);
        return new Settings(settings.startMoney(), settings.sounds(), kits, settings.messages());
    }

    @Test void aReloadCountsInOpenMenus() {
        player.open(menus.main());
        player.click("Miner");
        var miner = settings.kits().get("Miner");
        settings = with("Miner", new Kit(miner.color(), miner.icon(), miner.about(), 700, miner.cooldown(), miner.permission(), miner.contents()));
        player.click("Buy Kit");
        assertEquals("You bought the Miner kit for $700.", player.messages().getLast());
        assertEquals(1_300, bank.balance(player.id()));
        player.open(menus.buy("Builder"));
        settings = with("Builder", null);
        player.click("Buy Kit");
        assertEquals("You can't take the Builder kit. Status: Not sold anymore.", player.messages().getLast());
        assertEquals("Kits", player.title());
        assertEquals(List.of("Miner"), given);
    }

    @Test void theUsualSettingsAreRight(@TempDir Path folder) {
        var config = Config.of(folder.resolve("config.yml"), Settings.usual());
        assertEquals(settings, config.get());
        assertEquals(List.of(), config.reload());
        assertEquals(settings, config.get());
        settings.kits().forEach((name, kit) -> {
            assertFalse(kit.cooldown().isZero());
            assertNotNull(Material.matchMaterial(kit.icon().id()), name);
            for (var item : kit.contents().keySet()) assertNotNull(Material.matchMaterial(item.id()), item.id());
        });
        player.open(menus.main());
        for (var name : settings.kits().keySet()) assertTrue(player.details(name).size() < 10, name);
    }
}
