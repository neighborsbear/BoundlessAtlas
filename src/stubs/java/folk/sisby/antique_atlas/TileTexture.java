package folk.sisby.antique_atlas;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
public record TileTexture(ResourceLocation id, boolean innerBorder, Set<TileTexture> tilesTo, Set<TileTexture> tilesToHorizontal, Set<TileTexture> tilesToVertical) {}
