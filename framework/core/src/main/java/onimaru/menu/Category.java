package onimaru.menu;

import onimaru.text.Shade;

/** A group of things that share a name, an icon and a color. */
public record Category(String name, Shade shade, Icon icon, String about) {
    public static Category of(String name, Shade shade, Icon icon, String about) { return new Category(name, shade, icon, about); }
}
