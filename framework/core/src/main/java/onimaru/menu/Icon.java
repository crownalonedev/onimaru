package onimaru.menu;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The picture on a button, by name: {@code diamond}, or {@code nexo:ruby} for an item from another plugin. {@link #head} makes one of a player's head. */
public record Icon(String id, int count, boolean glint) {
    private static final Pattern NAME = Pattern.compile("[a-z0-9_.-]+(:[A-Za-z0-9_./-]+)+"), SKIN = Pattern.compile("[0-9a-f]{40,64}"), ADDRESS = Pattern.compile("https?://textures\\.minecraft\\.net/texture/([0-9a-f]{40,64})");

    public Icon {
        if (!NAME.matcher(id).matches()) throw new IllegalArgumentException("Not an item name: \"" + id + "\". Write it like diamond or nexo:ruby.");
        if (id.startsWith("head:") && !SKIN.matcher(id.substring(5)).matches()) throw notASkin(id.substring(5));
        if (id.startsWith("player:")) try { UUID.fromString(id.substring(7)); } catch (IllegalArgumentException wrong) { throw new IllegalArgumentException("\"" + id.substring(7) + "\" isn't the id of a player. In code, use Icon.head(viewer.id())."); }
        if (count < 1 || count > 99) throw new IllegalArgumentException("An item count must be 1 to 99, not " + count + ".");
    }

    public static Icon of(String id) { return new Icon(id.contains(":") ? id : "minecraft:" + id, 1, false); }

    /** A head with its own skin. {@code skin} is what websites with heads call "Value", the address on textures.minecraft.net, or only the last part of that. */
    public static Icon head(String skin) {
        String words = skin.strip(), id = words;
        if (!SKIN.matcher(words).matches()) {
            var found = ADDRESS.matcher(words);
            if (!found.matches()) {
                try { words = new String(Base64.getDecoder().decode(words), StandardCharsets.UTF_8); } catch (IllegalArgumentException notAValue) { throw notASkin(skin); }
                found = ADDRESS.matcher(words);
                if (!found.find(Math.max(0, words.indexOf("\"SKIN\"")))) throw notASkin(skin);          // a cape can be in there too
            }
            id = found.group(1);
        }
        return of("head:" + id);
    }

    /** The head of a player, with the skin they wear now: {@code Icon.head(viewer.id())}. */
    public static Icon head(UUID player) { return of("player:" + player); }

    private static IllegalArgumentException notASkin(String words) { return new IllegalArgumentException("\"" + words + "\" isn't a skin. Use the \"Value\" of a head from a website with heads, or an address like http://textures.minecraft.net/texture/2e10ac99…"); }

    public static Icon glass(String color) { return of(color + "_stained_glass_pane"); }

    public Icon count(int count) { return new Icon(id, count, glint); }

    /** Adds the enchanted shine. */
    public Icon shiny() { return new Icon(id, count, true); }

    /** {@code minecraft}, {@code nexo} and so on. */
    public String source() { return id.substring(0, id.indexOf(':')); }

    /** Whether it's a player's head, of someone or with its own skin. */
    public boolean isHead() { return id.startsWith("head:") || id.startsWith("player:"); }

    /** The name for people: {@code iron_pickaxe} is "Iron Pickaxe". */
    public String title() { return isHead() ? "Player Head" : Arrays.stream(name().substring(name().lastIndexOf(':') + 1).split("[_/]")).filter(w -> !w.isEmpty()).map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1)).collect(Collectors.joining(" ")); }

    /** The name without its source. */
    public String name() { return id.substring(id.indexOf(':') + 1); }
}
