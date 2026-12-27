package folk.sisby.antique_atlas.reloader;
import folk.sisby.antique_atlas.TerrainTileProvider;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
public class BiomeTileProviders {
    public static BiomeTileProviders getInstance() { throw new AssertionError(); }
    public TerrainTileProvider getTileProvider(ResourceLocation id) { throw new AssertionError(); }
    public boolean hasFallbacks() { throw new AssertionError(); }
    public void registerFallbacks(Registry<Biome> biomes) { throw new AssertionError(); }
}
