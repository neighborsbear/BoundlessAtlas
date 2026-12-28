package bear.boundlessatlas;

import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.server.ServerEvents;
import bear.boundlessatlas.survey.Death;
import bear.boundlessatlas.survey.SheetInfo;
import bear.boundlessatlas.world.MapSheetItem;
import bear.boundlessatlas.world.MapTableBlock;
import bear.boundlessatlas.world.WallMap;
import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

@Mod(BoundlessAtlas.ID)
public final class BoundlessAtlas {
    public static final String ID = "boundless_atlas";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    public static final Supplier<AttachmentType<List<Death>>> DEATHS = ATTACHMENTS.register("deaths",
            () -> AttachmentType.builder(() -> List.<Death>of()).serialize(Death.CODEC.listOf()).copyOnDeath().build());

    /** On an atlas: the personal map it holds. */
    public static final Supplier<DataComponentType<UUID>> SURVEY = COMPONENTS.registerComponentType("survey",
            b -> b.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));
    /** On atlases fresh off the cartography table: the maps to combine, once each atlas has its own. */
    public static final Supplier<DataComponentType<List<UUID>>> MERGE = COMPONENTS.registerComponentType("merge",
            b -> b.persistent(UUIDUtil.CODEC.listOf()).networkSynchronized(UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(16))));
    public static final Supplier<DataComponentType<SheetInfo>> SHEET = COMPONENTS.registerComponentType("sheet",
            b -> b.persistent(SheetInfo.CODEC).networkSynchronized(SheetInfo.STREAM_CODEC));

    public static final DeferredItem<MapSheetItem> MAP_SHEET = ITEMS.registerItem("map_sheet", MapSheetItem::new, new Item.Properties().stacksTo(16));
    public static final DeferredBlock<MapTableBlock> MAP_TABLE = BLOCKS.registerBlock("map_table", MapTableBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.CARTOGRAPHY_TABLE));
    public static final DeferredItem<BlockItem> MAP_TABLE_ITEM = ITEMS.registerSimpleBlockItem(MAP_TABLE);

    public static final Supplier<EntityType<WallMap>> WALL_MAP = ENTITIES.register("wall_map",
            () -> EntityType.Builder.<WallMap>of(WallMap::new, MobCategory.MISC).sized(0.5f, 0.5f)
                    .clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).build("wall_map"));

    public BoundlessAtlas(IEventBus bus, ModContainer container) {
        COMPONENTS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        ATTACHMENTS.register(bus);
        container.registerConfig(ModConfig.Type.COMMON, Config.COMMON);
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT);
        bus.addListener(Net::register);
        bus.addListener(BoundlessAtlas::fillTabs);
        NeoForge.EVENT_BUS.register(ServerEvents.class);
    }

    private static void fillTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(MAP_TABLE_ITEM);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
