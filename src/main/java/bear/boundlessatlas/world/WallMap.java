package bear.boundlessatlas.world;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.Config;
import bear.boundlessatlas.survey.SheetInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A framed map piece on a wall. Using it steps through the sizes that fit. */
public class WallMap extends HangingEntity {
    private static final int FIRST_SIZE = 3;
    private static final EntityDataAccessor<ItemStack> SHEET = SynchedEntityData.defineId(WallMap.class, EntityDataSerializers.ITEM_STACK);
    /** Length of the longer side, in blocks. */
    private static final EntityDataAccessor<Integer> SIZE = SynchedEntityData.defineId(WallMap.class, EntityDataSerializers.INT);

    public WallMap(EntityType<? extends WallMap> type, Level level) {
        super(type, level);
    }

    /** Null if not even the smallest size fits. */
    @Nullable
    static WallMap hang(Level level, BlockPos pos, Direction side, ItemStack sheet) {
        WallMap map = new WallMap(BoundlessAtlas.WALL_MAP.get(), level);
        map.pos = pos;
        map.entityData.set(SHEET, sheet);
        map.setDirection(side);
        for (int size = Math.min(FIRST_SIZE, Config.MAX_WALL_SIZE.get()); size > 0; size--) {
            map.setSize(size);
            if (map.survives()) return map;
        }
        return null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SHEET, ItemStack.EMPTY);
        builder.define(SIZE, 1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (SHEET.equals(data) || SIZE.equals(data)) recalculateBoundingBox();
    }

    private void setSize(int size) {
        entityData.set(SIZE, size);
        recalculateBoundingBox();
    }

    @Nullable
    public SheetInfo sheet() {
        return entityData.get(SHEET).get(BoundlessAtlas.SHEET.get());
    }

    public int blocksWide() {
        return side(true);
    }

    public int blocksHigh() {
        return side(false);
    }

    private int side(boolean width) {
        int size = entityData.get(SIZE);
        SheetInfo sheet = sheet();
        if (sheet == null) return size;
        int longest = Math.max(sheet.rect().width(), sheet.rect().height());
        return Math.max(1, Math.round((float) size * (width ? sheet.rect().width() : sheet.rect().height()) / longest));
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!player.mayBuild() || !level().mayInteract(player, pos)) return InteractionResult.PASS;
        int max = Config.MAX_WALL_SIZE.get();
        int before = entityData.get(SIZE);
        int step = player.isSecondaryUseActive() ? -1 : 1;
        for (int i = 1; i <= max; i++) {
            setSize(Math.floorMod(before - 1 + i * step, max) + 1);
            if (survives()) {
                if (entityData.get(SIZE) != before) playSound(SoundEvents.ITEM_FRAME_ROTATE_ITEM, 1f, 1f);
                return InteractionResult.CONSUME;
            }
        }
        setSize(before);
        return InteractionResult.CONSUME;
    }

    @Override
    protected AABB calculateBoundingBox(BlockPos pos, Direction side) {
        int width = blocksWide();
        int height = blocksHigh();
        Vec3 center = Vec3.atCenterOf(pos).relative(side, -0.46875)
                .relative(side.getCounterClockWise(), width % 2 == 0 ? 0.5 : 0).relative(Direction.UP, height % 2 == 0 ? 0.5 : 0);
        boolean alongX = side.getAxis() == Direction.Axis.Z;
        return AABB.ofSize(center, alongX ? width : 0.0625, height, alongX ? 0.0625 : width);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        ItemStack sheet = entityData.get(SHEET);
        if (!sheet.isEmpty()) tag.put("sheet", sheet.save(registryAccess()));
        tag.putInt("size", entityData.get(SIZE));
        tag.putByte("facing", (byte) direction.get2DDataValue());
        super.addAdditionalSaveData(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(SHEET, ItemStack.parseOptional(registryAccess(), tag.getCompound("sheet")));
        entityData.set(SIZE, Math.max(1, tag.getInt("size")));
        direction = Direction.from2DDataValue(tag.getByte("facing"));
        super.readAdditionalSaveData(tag);
        setDirection(direction);
    }

    @Override
    public void dropItem(@Nullable Entity by) {
        playSound(SoundEvents.PAINTING_BREAK, 1f, 1f);
        // Unlike a painting, a map cannot be replaced, so creative players get it back too.
        if (level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) spawnAtLocation(entityData.get(SHEET).copy());
    }

    @Override
    public void playPlacementSound() {
        playSound(SoundEvents.PAINTING_PLACE, 1f, 1f);
    }

    @Override
    public void moveTo(double x, double y, double z, float yRot, float xRot) {
        setPos(x, y, z);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        setPos(x, y, z);
    }

    @Override
    public Vec3 trackingPosition() {
        return Vec3.atLowerCornerOf(pos);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        return new ClientboundAddEntityPacket(this, direction.get3DDataValue(), getPos());
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDirection(Direction.from3DDataValue(packet.getData()));
    }

    @Override
    public ItemStack getPickResult() {
        return entityData.get(SHEET).copy();
    }
}
