package pepjebs.mapatlases;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.tags.TagKey;
public class MapAtlasesMod {
    public static Supplier<Item> MAP_ATLAS;
    public static TagKey<DimensionType> NON_TRACKED_DIMENSIONS;
}
