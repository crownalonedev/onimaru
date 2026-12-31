package onimaru.demo;

import onimaru.menu.Category;
import onimaru.menu.Icon;
import onimaru.menu.Thing;
import onimaru.text.Shade;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What the shop sells, and what one player has. A real plugin keeps this in a config, as examples/Kits does, and in an economy plugin. */
public final class Shop {
    public record Item(String id, String name, double buy, double sell) {
        public Icon icon() { return Icon.of(id); }
    }
    public record Section(Category category, List<Item> items, List<Item> topSellers) { }

    public static final List<Section> SECTIONS = read();

    /** Where a player's things are kept. */
    public interface Bag {
        int count(Item item);
        /** How many more would fit. */
        int room(Item item);
        void add(Item item, int amount);
        void take(Item item, int amount);
    }

    private final Bag bag;
    private double balance = 12_450;

    public Shop(Bag bag) { this.bag = bag; }

    public double balance() { return balance; }
    public int owned(Item item) { return bag.count(item); }
    public boolean fits(Item item, int amount) { return bag.room(item) >= amount; }

    public void give(double amount) { balance += amount; }

    public boolean buy(Item item, int amount) {
        double total = item.buy * amount;
        if (amount < 1 || total > balance || !fits(item, amount)) return false;
        balance -= total;
        bag.add(item, amount);
        return true;
    }

    /** What the shop pays for these. Everything it doesn't buy counts as nothing. */
    public static double worth(List<Thing> things) { return things.stream().mapToDouble(t -> find(t).map(i -> i.sell * t.amount()).orElse(0.0)).sum(); }
    public static Optional<Item> find(Thing thing) { return SECTIONS.stream().flatMap(s -> s.items().stream()).filter(i -> i.icon().equals(thing.icon())).findFirst(); }

    /** Sells up to this many and returns how many were sold. */
    public int sell(Item item, int amount) {
        int sold = Math.min(amount, owned(item));
        if (sold < 1) return 0;
        bag.take(item, sold);
        balance += item.sell * sold;
        return sold;
    }

    private static List<Section> read() {
        var sections = new ArrayList<Section>();
        for (var block : STOCK.strip().split("(?m)^# ")) {
            if (block.isBlank()) continue;
            var lines = block.strip().split("\\n");
            var head = lines[0].split(" \\| ");
            var items = new ArrayList<Item>();
            for (int i = 1; i < lines.length; i++) { var f = lines[i].split(" \\| "); items.add(new Item(f[0], f[1], Double.parseDouble(f[2]), Double.parseDouble(f[3]))); }
            var top = List.of(head[4].split(" ")).stream().map(id -> items.stream().filter(i -> i.id.equals(id)).findFirst().orElseThrow()).toList();
            sections.add(new Section(Category.of(head[0], shade(head[1]), Icon.of(head[2]), head[3]), List.copyOf(items), top));
        }
        return List.copyOf(sections);
    }

    private static Shade shade(String name) {
        return switch (name) {
            case "ORANGE" -> Shade.ORANGE; case "BROWN" -> Shade.BROWN; case "PINK" -> Shade.PINK; case "GRAY" -> Shade.GRAY;
            case "RED" -> Shade.RED; case "CYAN" -> Shade.CYAN; case "AQUA" -> Shade.AQUA; case "BLUE" -> Shade.BLUE;
            case "MAGENTA" -> Shade.MAGENTA; case "PURPLE" -> Shade.PURPLE; case "SILVER" -> Shade.SILVER; default -> Shade.WHITE;
        };
    }

    private static final String STOCK = """
        # Blocks | ORANGE | grass_block | Everything you build with. | stone cobblestone dirt
        stone | Stone | 4 | 1
        cobblestone | Cobblestone | 2 | 1
        dirt | Dirt | 1 | 1
        sand | Sand | 3 | 1
        oak_log | Oak Log | 8 | 3
        oak_planks | Oak Planks | 3 | 1
        bricks | Bricks | 12 | 4
        # Farming | BROWN | wheat | Crops, fresh from the field. | wheat carrot potato
        wheat | Wheat | 6 | 2
        carrot | Carrot | 5 | 2
        potato | Potato | 5 | 2
        beetroot | Beetroot | 6 | 2
        sugar_cane | Sugar Cane | 7 | 3
        melon_slice | Melon Slice | 3 | 1
        pumpkin | Pumpkin | 14 | 5
        # Food | PINK | cooked_beef | Never go mining hungry. | bread cooked_beef cooked_chicken
        bread | Bread | 10 | 3
        cooked_beef | Steak | 18 | 6
        cooked_chicken | Cooked Chicken | 14 | 5
        cooked_salmon | Cooked Salmon | 15 | 5
        golden_carrot | Golden Carrot | 45 | 15
        apple | Apple | 8 | 3
        pumpkin_pie | Pumpkin Pie | 20 | 7
        # Mob Drops | GRAY | blaze_powder | Loot without the fight. | bone string gunpowder
        bone | Bone | 8 | 3
        string | String | 9 | 3
        gunpowder | Gunpowder | 16 | 6
        spider_eye | Spider Eye | 12 | 4
        slime_ball | Slimeball | 24 | 8
        blaze_rod | Blaze Rod | 60 | 20
        rotten_flesh | Rotten Flesh | 3 | 1
        # Redstone | RED | redstone | Parts for clever machines. | redstone repeater comparator
        redstone | Redstone Dust | 10 | 3
        repeater | Repeater | 35 | 12
        comparator | Comparator | 50 | 17
        hopper | Hopper | 120 | 40
        redstone_lamp | Redstone Lamp | 55 | 18
        rail | Rail | 9 | 3
        redstone_torch | Redstone Torch | 12 | 4
        # Tools | CYAN | diamond_pickaxe | Get the job done faster. | iron_pickaxe diamond_pickaxe diamond_axe
        iron_pickaxe | Iron Pickaxe | 130 | 40
        diamond_pickaxe | Diamond Pickaxe | 420 | 140
        diamond_axe | Diamond Axe | 420 | 140
        diamond_shovel | Diamond Shovel | 160 | 50
        diamond_sword | Diamond Sword | 290 | 95
        shears | Shears | 70 | 20
        bucket | Bucket | 95 | 30
        # Ores & Minerals | AQUA | diamond | Buy and sell what you mine. | diamond emerald gold_ingot
        coal | Coal | 8 | 3
        raw_copper | Raw Copper | 10 | 3
        raw_iron | Raw Iron | 18 | 6
        raw_gold | Raw Gold | 26 | 9
        redstone | Redstone Dust | 10 | 3
        lapis_lazuli | Lapis Lazuli | 14 | 5
        diamond | Diamond | 120 | 40
        quartz | Nether Quartz | 16 | 5
        copper_ingot | Copper Ingot | 12 | 4
        iron_ingot | Iron Ingot | 22 | 7
        gold_ingot | Gold Ingot | 30 | 10
        amethyst_shard | Amethyst Shard | 20 | 7
        netherite_ingot | Netherite Ingot | 2400 | 800
        emerald | Emerald | 95 | 32
        coal_block | Block of Coal | 72 | 27
        copper_block | Block of Copper | 108 | 36
        iron_block | Block of Iron | 198 | 63
        gold_block | Block of Gold | 270 | 90
        redstone_block | Block of Redstone | 90 | 27
        lapis_block | Block of Lapis | 126 | 45
        diamond_block | Block of Diamond | 1080 | 360
        # Raiding | BLUE | tnt | Knock before you enter. | tnt arrow golden_apple
        tnt | TNT | 85 | 28
        arrow | Arrow | 5 | 1
        golden_apple | Golden Apple | 260 | 85
        flint_and_steel | Flint and Steel | 40 | 12
        fire_charge | Fire Charge | 32 | 10
        cobweb | Cobweb | 45 | 15
        gunpowder | Gunpowder | 16 | 6
        # Rare Blocks | MAGENTA | obsidian | Hard to find, easy to buy. | obsidian crying_obsidian glowstone
        obsidian | Obsidian | 70 | 23
        crying_obsidian | Crying Obsidian | 110 | 36
        glowstone | Glowstone | 48 | 16
        sea_lantern | Sea Lantern | 65 | 21
        sponge | Sponge | 340 | 110
        ancient_debris | Ancient Debris | 1900 | 630
        netherite_block | Block of Netherite | 21600 | 7200
        # Enchanting | PURPLE | enchanted_book | A little magic for your gear. | experience_bottle lapis_lazuli book
        experience_bottle | Bottle o' Enchanting | 55 | 18
        lapis_lazuli | Lapis Lazuli | 14 | 5
        book | Book | 15 | 5
        bookshelf | Bookshelf | 60 | 20
        writable_book | Book and Quill | 25 | 8
        amethyst_shard | Amethyst Shard | 20 | 7
        enchanted_book | Enchanted Book | 480 | 160
        # Travel | SILVER | ender_pearl | Get there in one piece. | ender_pearl oak_boat minecart
        ender_pearl | Ender Pearl | 38 | 12
        oak_boat | Oak Boat | 20 | 6
        minecart | Minecart | 110 | 36
        saddle | Saddle | 220 | 70
        lead | Lead | 34 | 11
        name_tag | Name Tag | 150 | 50
        firework_rocket | Firework Rocket | 28 | 9
        # Decoration | WHITE | painting | Make your base feel like home. | painting item_frame flower_pot
        painting | Painting | 18 | 6
        item_frame | Item Frame | 22 | 7
        flower_pot | Flower Pot | 12 | 4
        lantern | Lantern | 26 | 8
        candle | Candle | 16 | 5
        armor_stand | Armor Stand | 48 | 16
        oak_sign | Oak Sign | 10 | 3
        """;
}
