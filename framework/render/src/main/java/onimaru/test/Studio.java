package onimaru.test;

import onimaru.check.Problem;
import onimaru.check.StyleCheck;
import onimaru.command.Command;
import onimaru.render.GameFiles;
import onimaru.render.HudPainter;
import onimaru.render.MenuPainter;
import onimaru.render.Picture;
import onimaru.text.Theme;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Takes pictures of menus and messages, and fails when one breaks the style. Pictures go to {@code build/menus}. */
public final class Studio implements AutoCloseable {
    private final GameFiles files;
    private final MenuPainter painter;
    private final HudPainter huds;
    private final Theme theme;

    private Studio(GameFiles files, Theme theme) { this.files = files; this.theme = theme; painter = new MenuPainter(files, theme); huds = new HudPainter(files, theme); }

    /** Where {@code runServer} saves how the items of Nexo, ItemsAdder and Oraxen look. */
    private static final Path TEXTURES = Path.of("run/textures");

    /** Uses the Minecraft already installed on this computer, and the custom items of this plugin's test server. */
    public static Studio minecraft(String version) { return new Studio(GameFiles.installed(version).textures(TEXTURES), Theme.standard()); }

    /** Uses another copy of the game, for computers without the Minecraft launcher. */
    public static Studio jar(Path jar, String version) { return new Studio(GameFiles.open(jar, version).textures(TEXTURES), Theme.standard()); }

    /** Custom items from the test server of another plugin, which saved them in this folder. */
    public Studio textures(Path folder) { return new Studio(files.textures(folder), theme); }

    /** Keeps the skins of heads in this folder instead of {@code build/skins}. What is there already isn't downloaded. */
    public Studio skins(Path folder) { return new Studio(files.skins(folder), theme); }

    /** For a plugin that changes the colors. */
    public Studio theme(Theme theme) { return new Studio(files, theme); }

    /** The page the player has open. */
    public Picture shoot(String name, PretendPlayer player) { return shoot(name, player, null); }

    /** The page the player has open, with the mouse on one button so its description shows. */
    public Picture shoot(String name, PretendPlayer player, String button) {
        var look = player.look();
        var picture = painter.paint(look, button == null ? null : player.slot(button), player.put(), 3);
        return finish(name, picture, StyleCheck.check(look, theme), "The menu \"" + player.title() + "\" needs fixing");
    }

    /** The box the player is asked to type in. */
    public Picture shootAsk(String name, PretendPlayer player) {
        var box = player.box();
        return finish(name, huds.asking(box, 3), StyleCheck.box(box, theme), "The box \"" + box.title().plain() + "\" needs fixing");
    }

    /** The game as the player sees it now: chat, title and action bar. Checks everything the player was told so far. */
    public Picture shootScreen(String name, PretendPlayer player) { return shootScreen(name, player, null); }

    /** The same with chat open and the mouse on the newest words in it that say this, such as {@code "Accept"}. */
    public Picture shootScreen(String name, PretendPlayer player, String pointedAt) {
        return finish(name, huds.paint(player.hud(pointedAt != null), pointedAt, 3), player.problems(theme), "What " + player.name() + " was told needs fixing");
    }

    /** Chat open with an unfinished command in it, and what the game offers for it. */
    public Picture shootTyping(String name, PretendPlayer player, Command command, String line) {
        return finish(name, huds.typing(player.hud(true), line, player.suggestions(command, line), 3), player.problems(theme), "What " + player.name() + " was told needs fixing");
    }

    private Picture finish(String name, Picture picture, List<Problem> problems, String heading) {
        var saved = picture.save(Path.of("build/menus", name + ".png")).toAbsolutePath();
        var wrong = new ArrayList<>(picture.mistakes());
        problems.forEach(p -> wrong.add(p.toString()));
        System.out.println("Picture: " + saved);
        picture.notes().forEach(n -> System.out.println("  Note: " + n));
        if (!wrong.isEmpty()) throw new AssertionError(heading + ":\n  " + String.join("\n  ", wrong) + "\nPicture: " + saved);
        return picture;
    }

    @Override public void close() throws IOException { files.close(); }
}
