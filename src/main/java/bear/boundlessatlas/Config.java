package bear.boundlessatlas;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    static final ModConfigSpec COMMON;
    static final ModConfigSpec CLIENT;

    public static final ModConfigSpec.IntValue PAPER_PER_PAGE;
    public static final ModConfigSpec.IntValue FREE_PAGES;
    public static final ModConfigSpec.IntValue RADIUS;
    public static final ModConfigSpec.IntValue CHUNKS_PER_TICK;
    public static final ModConfigSpec.IntValue REFRESH_SECONDS;
    public static final ModConfigSpec.IntValue MAX_WALL_SIZE;

    public static final ModConfigSpec.BooleanValue MINIMAP;
    public static final ModConfigSpec.IntValue MINIMAP_SIZE;
    public static final ModConfigSpec.EnumValue<Corner> MINIMAP_CORNER;
    public static final ModConfigSpec.IntValue MINIMAP_ZOOM;
    public static final ModConfigSpec.BooleanValue MINIMAP_COORDINATES;
    public static final ModConfigSpec.EnumValue<Style> STYLE;

    public enum Corner {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
    }

    public enum Style {
        COLOR, SEPIA, DRAWN
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        PAPER_PER_PAGE = b.comment("Paper used to extend an atlas by one page of 16x16 chunks").defineInRange("paper_per_page", 1, 0, 64);
        FREE_PAGES = b.comment("Pages a new atlas already has").defineInRange("free_pages", 4, 0, 1024);
        RADIUS = b.comment("How far around the player, in chunks, the land is drawn").defineInRange("draw_radius", 7, 1, 32);
        CHUNKS_PER_TICK = b.comment("Most chunks drawn per player and tick").defineInRange("chunks_per_tick", 3, 1, 32);
        REFRESH_SECONDS = b.comment("Seconds before land that is already drawn is looked at again").defineInRange("refresh_seconds", 60, 5, 86400);
        MAX_WALL_SIZE = b.comment("Longest side of a map on a wall, in blocks").defineInRange("max_wall_size", 16, 1, 32);
        COMMON = b.build();

        b = new ModConfigSpec.Builder();
        MINIMAP = b.define("minimap", true);
        MINIMAP_SIZE = b.defineInRange("minimap_size", 96, 48, 256);
        MINIMAP_CORNER = b.defineEnum("minimap_corner", Corner.TOP_RIGHT);
        MINIMAP_ZOOM = b.comment("Step in the zoom list, from the whole world to the closest view").defineInRange("minimap_zoom", 9, 0, 13);
        MINIMAP_COORDINATES = b.define("minimap_coordinates", true);
        STYLE = b.comment("DRAWN uses the pictures of Antique Atlas if that mod is installed").defineEnum("style", Style.COLOR);
        CLIENT = b.build();
    }

    private Config() {
    }
}
