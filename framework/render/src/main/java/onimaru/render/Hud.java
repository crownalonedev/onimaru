package onimaru.render;

import onimaru.hud.Bar;
import onimaru.hud.Sidebar;
import onimaru.message.Title;
import onimaru.text.Text;

import java.util.List;

/** What a player sees while no menu is open. The title, the action bar and the sidebar may be null. */
public record Hud(List<Text> chat, Title title, Text actionBar, Sidebar sidebar, List<Bar> bars) {
    public Hud { chat = List.copyOf(chat); bars = List.copyOf(bars); }
}
