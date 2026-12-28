package bear.boundlessatlas.client;

import bear.boundlessatlas.survey.Death;
import bear.boundlessatlas.survey.Pin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

/**
 * Anything worth finding again, wherever it comes from.
 *
 * @param y      null if only the spot on the map is known
 * @param beacon whether it shines in the world
 * @param pin    the marker behind it, if it is one
 * @param death  the death behind it, if it is one
 */
record Place(ResourceLocation dim, int x, @Nullable Integer y, int z, int style, Component name, boolean beacon, @Nullable Pin pin, @Nullable Death death) {
    static final int TOMB = Pin.FIRST_ICON + 11;
    static final int WAYSTONE = Pin.FIRST_ICON + 15;
    private static final int[] ICON_COLORS = {0xE05A3A, 0xE04848, 0xC8D2DC, 0xF0F0F0, 0xFFD94A, 0x5AD8F0, 0xC8C8C8, 0xDCE6F0, 0xF4F0E0, 0xD2A064, 0xB05AF0,
            0xE8E8F0, 0xF0DCA0, 0xFF5A78, 0xFFFFFF, 0x6AE8F0};

    static Place of(Pin pin) {
        boolean art = pin.style() == Pin.ART;
        return new Place(pin.dim(), pin.x(), null, pin.z(), art ? Icons.art(pin.art()) : pin.style(), art && pin.name().isEmpty() ? artName(pin.art()) : Component.literal(pin.name()),
                pin.beacon() && pin.style() != Pin.CLUE, pin, null);
    }

    static Component artName(String art) {
        String path = art.substring(art.indexOf(':') + 1);
        return Component.translatableWithFallback("place.boundless_atlas." + path, path.replace('_', ' '));
    }

    static Place of(Death death, boolean last) {
        return new Place(death.dim(), death.pos().getX(), death.pos().getY(), death.pos().getZ(), TOMB, Component.translatable("screen.boundless_atlas.died_here"),
                last && !death.reached(), null, death);
    }

    boolean onCompass() {
        return beacon || style == WAYSTONE;
    }

    boolean named() {
        return !name.getString().isEmpty();
    }

    /** RGB. */
    int color() {
        if (style >= Icons.FIRST_ART) return 0xF0B840;
        return style < Pin.CLUE ? DyeColor.byId(style).getTextureDiffuseColor() & 0xFFFFFF : style == Pin.CLUE ? 0xFF4040 : ICON_COLORS[style - Pin.FIRST_ICON];
    }
}
