package com.example.kits;

import onimaru.command.Command;
import onimaru.config.Config;
import onimaru.paper.Onimaru;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.InstantSource;

public final class Kits extends JavaPlugin {
    @Override public void onEnable() {
        var onimaru = Onimaru.start(this);
        var config = onimaru.config("config.yml", Settings.usual()).then(s -> onimaru.sounds(s.sounds()));
        var menus = new Menus(new KitShop(config::get, new Bank(() -> config.get().startMoney()), new ServerPeople(onimaru), InstantSource.system()));
        onimaru.command(Command.of("kits", "Pick a kit.").permission("kits.use").opens(menus.main())
            .sub(Config.command("kits.admin", config)));
    }
}
