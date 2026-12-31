package onimaru.sound;

import java.util.EnumMap;
import java.util.Map;

import static java.util.Map.entry;

/** Which sound each cue gets. The volumes were measured, so a click is always quieter than a purchase, in every set. */
public final class SoundSet {
    private static final SoundSet SOFT = new SoundSet(Map.ofEntries(
        entry(Cue.ANNOUNCE, Sound.of("block.note_block.harp", 0.42, 0.749).then(0, "block.note_block.harp", 0.3, 1.0).then(4, "block.note_block.bell", 0.21, 0.749).then(0, "block.note_block.harp", 0.42, 1.122)),
        entry(Cue.OPEN, Sound.of("block.barrel.open", 0.19, 1.3)),
        entry(Cue.CLICK, Sound.of("block.wooden_button.click_on", 0.62, 1.5)),
        entry(Cue.MORE, Sound.of("block.note_block.hat", 0.41, 1.26)),
        entry(Cue.LESS, Sound.of("block.note_block.hat", 0.33, 0.841)),
        entry(Cue.PAGE, Sound.of("ui.loom.select_pattern", 0.21, 1.2)),
        entry(Cue.BACK, Sound.of("block.wooden_button.click_off", 0.58, 1.1)),
        entry(Cue.CLOSE, Sound.of("block.barrel.close", 0.18, 1.3)),
        entry(Cue.SUCCESS, Sound.of("block.note_block.harp", 0.35, 1.0).then(2, "block.note_block.harp", 0.35, 1.26).then(2, "block.note_block.harp", 0.35, 1.498).then(0, "block.note_block.bell", 0.12, 0.749)),
        entry(Cue.DENY, Sound.of("block.note_block.bass", 0.99, 0.794).then(3, "block.note_block.bass", 0.99, 0.667)),
        entry(Cue.ASK, Sound.of("block.note_block.bell", 0.41, 1.0).then(3, "block.note_block.bell", 0.41, 1.335)),
        entry(Cue.TICK, Sound.of("block.note_block.hat", 0.39, 1.0)),
        entry(Cue.WIN, Sound.of("block.note_block.harp", 0.39, 0.749).then(2, "block.note_block.harp", 0.39, 1.0).then(2, "block.note_block.harp", 0.39, 1.26).then(2, "block.note_block.harp", 0.39, 1.498).then(0, "block.note_block.bell", 0.19, 1.0).then(4, "block.note_block.harp", 0.39, 1.26).then(2, "block.note_block.harp", 0.39, 1.498).then(0, "block.note_block.bell", 0.23, 1.498).then(0, "block.note_block.harp", 0.31, 2.0))));
    private static final SoundSet CRYSTAL = new SoundSet(Map.ofEntries(
        entry(Cue.ANNOUNCE, Sound.of("block.note_block.bell", 0.38, 0.749).then(3, "block.note_block.bell", 0.38, 1.122).then(0, "block.note_block.chime", 0.27, 0.561)),
        entry(Cue.OPEN, Sound.of("block.note_block.chime", 0.28, 0.749).then(2, "block.note_block.chime", 0.28, 1.122)),
        entry(Cue.CLICK, Sound.of("block.amethyst_block.hit", 0.61, 1.6)),
        entry(Cue.MORE, Sound.of("block.note_block.chime", 0.35, 1.122)),
        entry(Cue.LESS, Sound.of("block.note_block.chime", 0.32, 0.749)),
        entry(Cue.PAGE, Sound.of("block.amethyst_block.step", 0.73, 1.4)),
        entry(Cue.BACK, Sound.of("block.amethyst_block.hit", 0.54, 1.1)),
        entry(Cue.CLOSE, Sound.of("block.note_block.chime", 0.25, 1.122).then(2, "block.note_block.chime", 0.25, 0.749)),
        entry(Cue.SUCCESS, Sound.of("block.note_block.chime", 0.44, 0.749).then(2, "block.note_block.chime", 0.44, 0.944).then(2, "block.note_block.chime", 0.44, 1.122).then(2, "block.note_block.bell", 0.35, 1.498)),
        entry(Cue.DENY, Sound.of("block.note_block.iron_xylophone", 0.29, 0.595).then(3, "block.note_block.iron_xylophone", 0.29, 0.5)),
        entry(Cue.ASK, Sound.of("block.note_block.chime", 0.52, 0.841).then(3, "block.note_block.chime", 0.52, 1.26)),
        entry(Cue.TICK, Sound.of("block.amethyst_block.hit", 0.94, 2)),
        entry(Cue.WIN, Sound.of("block.note_block.chime", 0.53, 0.749).then(2, "block.note_block.chime", 0.53, 0.944).then(2, "block.note_block.chime", 0.53, 1.122).then(2, "block.note_block.bell", 0.48, 1.498).then(3, "block.note_block.chime", 0.53, 1.122).then(2, "block.note_block.bell", 0.48, 1.498).then(2, "block.note_block.bell", 0.48, 1.888))));
    private static final SoundSet SAMURAI = new SoundSet(Map.ofEntries(
        entry(Cue.ANNOUNCE, Sound.of("block.note_block.basedrum", 0.32, 0.63).then(4, "block.note_block.basedrum", 0.32, 0.63).then(2, "block.note_block.basedrum", 0.32, 0.841).then(0, "block.note_block.banjo", 0.26, 0.749).then(3, "block.note_block.banjo", 0.26, 1.0)),
        entry(Cue.OPEN, Sound.of("block.note_block.basedrum", 0.22, 0.707).then(3, "block.note_block.banjo", 0.16, 1.0)),
        entry(Cue.CLICK, Sound.of("block.bamboo_wood_button.click_on", 0.67, 1.2)),
        entry(Cue.MORE, Sound.of("block.note_block.banjo", 0.14, 1.0)),
        entry(Cue.LESS, Sound.of("block.note_block.banjo", 0.14, 0.749)),
        entry(Cue.PAGE, Sound.of("ui.loom.select_pattern", 0.19, 0.9)),
        entry(Cue.BACK, Sound.of("block.bamboo_wood_button.click_off", 0.69, 0.9)),
        entry(Cue.CLOSE, Sound.of("block.note_block.basedrum", 0.52, 0.561)),
        entry(Cue.SUCCESS, Sound.of("item.armor.equip_iron", 0.16, 1.5).then(2, "block.note_block.banjo", 0.2, 0.749).then(2, "block.note_block.banjo", 0.2, 0.794).then(2, "block.note_block.banjo", 0.2, 1.0).then(2, "block.note_block.banjo", 0.2, 1.498).then(0, "block.note_block.basedrum", 0.2, 0.794)),
        entry(Cue.DENY, Sound.of("block.note_block.basedrum", 0.37, 0.5).then(3, "block.note_block.basedrum", 0.37, 0.5).then(0, "block.note_block.banjo", 0.22, 0.53)),
        entry(Cue.ASK, Sound.of("block.note_block.banjo", 0.25, 1.0).then(3, "block.note_block.banjo", 0.25, 1.059)),
        entry(Cue.TICK, Sound.of("block.bamboo_wood_button.click_on", 0.97, 0.8)),
        entry(Cue.WIN, Sound.of("block.note_block.basedrum", 0.32, 0.63).then(3, "block.note_block.basedrum", 0.32, 0.63).then(2, "block.note_block.basedrum", 0.32, 0.841).then(1, "block.note_block.banjo", 0.26, 0.749).then(2, "block.note_block.banjo", 0.26, 0.794).then(2, "block.note_block.banjo", 0.26, 1.0).then(2, "block.note_block.banjo", 0.26, 1.122).then(3, "block.note_block.banjo", 0.29, 1.498).then(0, "block.note_block.basedrum", 0.32, 0.841).then(0, "item.armor.equip_iron", 0.16, 1.4))));
    private static final SoundSet SILENT = new SoundSet(Map.of());

    private final Map<Cue, Sound> sounds = new EnumMap<>(Cue.class);

    private SoundSet(Map<Cue, Sound> sounds) { this.sounds.putAll(sounds); }

    /** Wooden and warm. The one plugins get unless they choose. */
    public static SoundSet soft() { return SOFT; }
    /** Glassy bells. */
    public static SoundSet crystal() { return CRYSTAL; }
    /** Drums and plucked strings in a Japanese scale. */
    public static SoundSet samurai() { return SAMURAI; }
    public static SoundSet silent() { return SILENT; }

    /** The same set with one sound changed, or taken away with {@link Sound#NONE}. */
    public SoundSet with(Cue cue, Sound sound) {
        var changed = new SoundSet(sounds);
        changed.sounds.put(cue, sound);
        return changed;
    }

    public Sound sound(Cue cue) { return sounds.getOrDefault(cue, Sound.NONE); }
}
