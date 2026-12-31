package onimaru.demo;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.*;

/** Buying and selling with a real inventory. */
class DemoOnAServerTest {
    ServerMock server;
    @BeforeEach void start() { server = MockBukkit.mock(); }
    @AfterEach void stop() { MockBukkit.unmock(); }

    @Test void itemsReallyMove() {
        var player = server.addPlayer();
        var shop = new Shop(new PlayerBag(server, player.getUniqueId()));
        var diamond = ShopPicturesTest.diamond();
        assertTrue(shop.buy(diamond, 80));
        assertEquals(80, shop.owned(diamond));
        assertTrue(player.getInventory().contains(Material.DIAMOND, 80));
        assertEquals(80, shop.sell(diamond, 200));
        assertFalse(player.getInventory().contains(Material.DIAMOND));
    }

    @Test void aFullInventoryIsNoticed() {
        var player = server.addPlayer();
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Material.DIRT, 64));
        var shop = new Shop(new PlayerBag(server, player.getUniqueId()));
        assertFalse(shop.buy(ShopPicturesTest.diamond(), 1));
        player.getInventory().setItem(3, new ItemStack(Material.DIAMOND, 60));
        assertTrue(shop.fits(ShopPicturesTest.diamond(), 4));
        assertFalse(shop.fits(ShopPicturesTest.diamond(), 5));
    }

    @Test void everythingForSaleExists() {
        for (var section : Shop.SECTIONS) for (var item : section.items()) assertNotNull(Material.matchMaterial(item.id()), item.id());
    }
}
