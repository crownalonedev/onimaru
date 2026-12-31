package onimaru.paper;

import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import onimaru.menu.Icon;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collection;
import java.util.UUID;

/** Player heads. A skin is only an address, which every player's own game looks up. */
final class Heads {
    private Heads() { }

    /** The head for {@code head:} and {@code player:} icons. */
    static ItemStack item(Icon icon) {
        var profile = ResolvableProfile.resolvableProfile();
        if (icon.source().equals("head")) {
            var words = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + icon.name() + "\"}}}";
            // Always the same id for the same skin, or two of these heads wouldn't stack.
            profile.uuid(UUID.nameUUIDFromBytes(icon.id().getBytes(StandardCharsets.UTF_8))).addProperty(new ProfileProperty("textures", Base64.getEncoder().encodeToString(words.getBytes(StandardCharsets.UTF_8))));
        } else {
            profile.uuid(UUID.fromString(icon.name()));                             // for someone who isn't here, the players' games find the skin
            // With a name but no skin, they wouldn't look for one.
            if (worn(icon) != null) { var player = Bukkit.getPlayer(UUID.fromString(icon.name())); profile.name(player.getName()).addProperties(player.getPlayerProfile().getProperties()); }
        }
        var item = ItemStack.of(Material.PLAYER_HEAD);
        item.setData(DataComponentTypes.PROFILE, profile.build());
        return item;
    }

    /** The skin of the player whose head this is, when they are here. Null for anything else. */
    static String worn(Icon icon) {
        if (!icon.source().equals("player")) return null;
        var player = Bukkit.getPlayer(UUID.fromString(icon.name()));
        return player == null ? null : textures(player.getPlayerProfile().getProperties());
    }

    /** What a head with its own skin is called, or null for everything else. */
    static Icon icon(ItemStack item) {
        var profile = item.getType() == Material.PLAYER_HEAD ? item.getData(DataComponentTypes.PROFILE) : null;
        var value = profile == null ? null : textures(profile.properties());
        try { return value == null ? null : Icon.head(value); } catch (IllegalArgumentException strange) { return null; }
    }

    private static String textures(Collection<ProfileProperty> properties) { return properties.stream().filter(p -> p.getName().equals("textures")).findFirst().map(ProfileProperty::getValue).orElse(null); }
}
