package onimaru.menu;

/** Something that can be opened. It is drawn again each time, so what it shows is always up to date. */
@FunctionalInterface
public interface Screen {
    Menu draw(Viewer viewer);
}
