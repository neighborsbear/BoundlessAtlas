package bear.boundlessatlas;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    static final ModConfigSpec COMMON;
    static final ModConfigSpec CLIENT;

    public static final ModConfigSpec.IntValue PAPER_PER_REGION;
    public static final ModConfigSpec.IntValue FREE_PAGES;
    public static final ModConfigSpec.IntValue RADIUS;
    public static final ModConfigSpec.IntValue CHUNKS_PER_TICK;
    public static final ModConfigSpec.IntValue REFRESH_SECONDS;
    public static final ModConfigSpec.IntValue MAX_WALL_SIZE;
    public static final ModConfigSpec.BooleanValue CAVES;

    public static final ModConfigSpec.BooleanValue MINIMAP;
    public static final ModConfigSpec.IntValue MINIMAP_SIZE;
    public static final ModConfigSpec.EnumValue<Corner> MINIMAP_CORNER;
    public static final ModConfigSpec.IntValue MINIMAP_ZOOM;
    public static final ModConfigSpec.BooleanValue MINIMAP_COORDINATES;
    public static final ModConfigSpec.EnumValue<Style> STYLE;
    public static final ModConfigSpec.EnumValue<Shape> MINIMAP_SHAPE;
    public static final ModConfigSpec.BooleanValue MINIMAP_ROTATE;
    public static final ModConfigSpec.IntValue MINIMAP_X;
    public static final ModConfigSpec.IntValue MINIMAP_Y;
    public static final ModConfigSpec.BooleanValue MINIMAP_DIRECTIONS;
    public static final ModConfigSpec.BooleanValue MINIMAP_BIOME;
    public static final ModConfigSpec.BooleanValue MINIMAP_TIME;
    public static final ModConfigSpec.IntValue BEAM_DISTANCE;
    public static final ModConfigSpec.BooleanValue GRID;
    public static final ModConfigSpec.BooleanValue SLIMES;
    public static final ModConfigSpec.BooleanValue TRAIL;
    public static final ModConfigSpec.BooleanValue CLAIMS;
    public static final ModConfigSpec.BooleanValue PARTY;
    public static final ModConfigSpec.BooleanValue DEATHS;
    public static final ModConfigSpec.BooleanValue WAYSTONES;
    public static final ModConfigSpec.BooleanValue HOSTILES;
    public static final ModConfigSpec.BooleanValue ANIMALS;
    public static final ModConfigSpec.BooleanValue PLAYERS;
    public static final ModConfigSpec.BooleanValue ITEMS;
    public static final ModConfigSpec.BooleanValue HEIGHTS;
    public static final ModConfigSpec.IntValue MAP_ICON_SIZE;
    public static final ModConfigSpec.IntValue MINIMAP_ICON_SIZE;
    public static final ModConfigSpec.IntValue WORLD_ICON_SIZE;
    public static final ModConfigSpec.IntValue COMPASS_ICON_SIZE;
    public static final ModConfigSpec.IntValue MAP_MOB_SIZE;
    public static final ModConfigSpec.IntValue MINIMAP_MOB_SIZE;
    public static final ModConfigSpec.IntValue ARROW_SIZE;
    public static final ModConfigSpec.IntValue MOB_REACH;
    public static final ModConfigSpec.BooleanValue CAVE_VIEW;
    public static final ModConfigSpec.BooleanValue LIGHT;

    public enum Corner {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
    }

    public enum Shape {
        SQUARE, CIRCLE
    }

    public enum Style {
        COLOR, SEPIA, DRAWN
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        PAPER_PER_REGION = b.comment("Paper used to draw 128x128 chunks (16384), as much as the largest vanilla map shows. It is taken bit by bit while the atlas grows").defineInRange("paper_per_16384_chunks", 12, 0, 4096);
        FREE_PAGES = b.comment("Pages a new atlas already has").defineInRange("free_pages", 4, 0, 1024);
        RADIUS = b.comment("How far around the player, in chunks, the land is drawn").defineInRange("draw_radius", 7, 1, 32);
        CHUNKS_PER_TICK = b.comment("Most chunks drawn per player and tick").defineInRange("chunks_per_tick", 3, 1, 32);
        REFRESH_SECONDS = b.comment("Seconds before land that is already drawn is looked at again").defineInRange("refresh_seconds", 60, 5, 86400);
        MAX_WALL_SIZE = b.comment("Longest side of a map on a wall, in blocks").defineInRange("max_wall_size", 16, 1, 32);
        CAVES = b.comment("Whether caves are drawn on a map of their own while someone is in them").define("caves", true);
        COMMON = b.build();

        b = new ModConfigSpec.Builder();
        MINIMAP = b.define("minimap", true);
        MINIMAP_SIZE = b.defineInRange("minimap_size", 96, 48, 256);
        MINIMAP_CORNER = b.defineEnum("minimap_corner", Corner.TOP_RIGHT);
        MINIMAP_ZOOM = b.comment("Step in the zoom list, from the whole world to the closest view").defineInRange("minimap_zoom", 9, 0, 13);
        MINIMAP_COORDINATES = b.define("minimap_coordinates", true);
        STYLE = b.comment("DRAWN uses the pictures of Antique Atlas if that mod is installed").defineEnum("style", Style.COLOR);
        MINIMAP_SHAPE = b.defineEnum("minimap_shape", Shape.SQUARE);
        MINIMAP_ROTATE = b.comment("Whether the minimap turns with the player instead of keeping north up").define("minimap_rotate", false);
        MINIMAP_X = b.comment("Moves the minimap away from its corner").defineInRange("minimap_x", 0, 0, 4096);
        MINIMAP_Y = b.defineInRange("minimap_y", 0, 0, 4096);
        MINIMAP_DIRECTIONS = b.define("minimap_directions", true);
        MINIMAP_BIOME = b.define("minimap_biome", true);
        MINIMAP_TIME = b.define("minimap_time", false);
        BEAM_DISTANCE = b.comment("How near, in blocks, marked places shine in the world; 0 turns it off").defineInRange("beam_distance", 256, 0, 10000);
        GRID = b.define("show_grid", false);
        SLIMES = b.comment("Only in singleplayer, because it needs the seed").define("show_slime_chunks", false);
        TRAIL = b.define("show_trail", false);
        CLAIMS = b.define("show_claims", true);
        PARTY = b.define("show_party", true);
        DEATHS = b.define("show_deaths", true);
        WAYSTONES = b.define("show_waystones", true);
        HOSTILES = b.define("show_hostiles", true);
        ANIMALS = b.define("show_animals", true);
        PLAYERS = b.define("show_players", true);
        ITEMS = b.define("show_items", false);
        HEIGHTS = b.comment("Small numbers for how far above or below a creature is").define("show_heights", true);
        b.comment("Sizes in GUI units. Pictures are only enlarged by whole numbers, so each takes the nearest size at which its pixels stay sharp");
        MAP_ICON_SIZE = b.defineInRange("map_icon_size", 8, 1, 64);
        MINIMAP_ICON_SIZE = b.defineInRange("minimap_icon_size", 8, 1, 64);
        WORLD_ICON_SIZE = b.defineInRange("world_icon_size", 8, 1, 64);
        COMPASS_ICON_SIZE = b.defineInRange("compass_icon_size", 8, 1, 64);
        MAP_MOB_SIZE = b.defineInRange("map_mob_size", 8, 1, 64);
        MINIMAP_MOB_SIZE = b.defineInRange("minimap_mob_size", 8, 1, 64);
        ARROW_SIZE = b.defineInRange("arrow_size", 8, 1, 64);
        MOB_REACH = b.comment("Creatures farther above or below than this many blocks are left out").defineInRange("mob_reach", 32, 1, 4096);
        CAVE_VIEW = b.comment("Whether the map switches to caves by itself underground").define("cave_view", true);
        LIGHT = b.comment("Marks places dark enough for monsters around the player").define("light_overlay", false);
        CLIENT = b.build();
    }

    private Config() {
    }
}
