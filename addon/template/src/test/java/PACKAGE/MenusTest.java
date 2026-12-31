package PACKAGE;

import onimaru.test.PretendPlayer;
import onimaru.test.Studio;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Draws every menu into build/menus and clicks through them. */
class MenusTest {
    static Studio studio;
    final PretendPlayer player = new PretendPlayer("Steve");
    final Menus menus = new Menus();

    @BeforeAll static void open() { studio = Studio.minecraft("1.21.11"); }
    @AfterAll static void close() throws Exception { studio.close(); }

    @Test void main() {
        player.open(menus.main());
        studio.shoot("main", player, "Say Hello");
        player.click("Say Hello");
        assertEquals(List.of("Hello, Steve!"), player.messages());
    }
}
