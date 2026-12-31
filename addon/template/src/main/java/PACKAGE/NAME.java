package PACKAGE;

import onimaru.command.Command;
import onimaru.paper.Onimaru;
import org.bukkit.plugin.java.JavaPlugin;

public final class NAME extends JavaPlugin {
    @Override public void onEnable() {
        var menus = new Menus();
        Onimaru.start(this).command(
            Command.of("LOWER", "Open the NAME menu.").permission("LOWER.use").opens(menus.main()));
    }
}
