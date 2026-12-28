package bear.boundlessatlas.world;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.server.MapActions;
import bear.boundlessatlas.survey.Layers;
import bear.boundlessatlas.survey.SheetInfo;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

/** A piece of map that was cut out or copied: read it, trade it, paste it into an atlas or hang it on a wall. */
public class MapSheetItem extends Item {
    public MapSheetItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        SheetInfo sheet = stack.get(BoundlessAtlas.SHEET.get());
        if (sheet == null) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer serverPlayer) {
            if (player.isSecondaryUseActive()) MapActions.paste(serverPlayer);
            else MapActions.openSheet(serverPlayer, sheet);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Direction side = context.getClickedFace();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (!side.getAxis().isHorizontal() || !stack.has(BoundlessAtlas.SHEET.get())) return InteractionResult.PASS;
        if (player != null && player.isSecondaryUseActive()) return InteractionResult.PASS;
        BlockPos pos = context.getClickedPos().relative(side);
        Level level = context.getLevel();
        if (player != null && !player.mayUseItemAt(pos, side, stack) || level.isOutsideBuildHeight(pos)) return InteractionResult.FAIL;
        if (level instanceof ServerLevel serverLevel) {
            WallMap map = WallMap.hang(serverLevel, pos, side, stack.copyWithCount(1));
            if (map == null) return InteractionResult.CONSUME;
            map.playPlacementSound();
            level.gameEvent(player, GameEvent.ENTITY_PLACE, map.position());
            level.addFreshEntity(map);
            stack.consume(1, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        SheetInfo sheet = stack.get(BoundlessAtlas.SHEET.get());
        if (sheet == null) return;
        lines.add(dimensionName(sheet.dim()).copy().withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.boundless_atlas.area", sheet.rect().minX() * 16, sheet.rect().minZ() * 16,
                sheet.rect().maxX() * 16 + 15, sheet.rect().maxZ() * 16 + 15).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.boundless_atlas.chunks", sheet.chunks()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.boundless_atlas.use").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("tooltip.boundless_atlas.paste").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static Component dimensionName(net.minecraft.resources.ResourceLocation dim) {
        if (Layers.isCave(dim)) return Component.translatable("dimension.boundless_atlas.cave", dimensionName(Layers.base(dim)));
        return Component.translatableWithFallback(dim.toLanguageKey("dimension"), dim.getPath().replace('_', ' '));
    }
}
