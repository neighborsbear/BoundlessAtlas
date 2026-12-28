package bear.boundlessatlas.client;

import bear.boundlessatlas.Config;
import bear.boundlessatlas.survey.Layers;
import dev.gigaherz.hudcompass.HudCompass;
import dev.gigaherz.hudcompass.icons.IIconData;
import dev.gigaherz.hudcompass.icons.IconDataSerializer;
import dev.gigaherz.hudcompass.icons.client.IconRendererRegistry;
import dev.gigaherz.hudcompass.waypoints.PointInfo;
import dev.gigaherz.hudcompass.waypoints.PointInfoType;
import dev.gigaherz.hudcompass.waypoints.PointsOfInterest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Puts places on Hud Compass. They only live on the client and are never saved or sent by it. */
final class HudCompassLink {
    /** The compass fades out what is farther than its own view distance, so far places are shown as if this near. */
    private static final double NEAR = 100;
    private static final Icons ICONS = new Icons();
    private static final PointInfoType<Point> TYPE = new PointInfoType<>(() -> new Point(null));

    static {
        IconRendererRegistry.registerRenderer(ICONS, (icon, player, textures, graphics, x, y, alpha) -> {
            if (alpha < 40) return;
            graphics.setColor(1, 1, 1, alpha / 255f);
            bear.boundlessatlas.client.Icons.middle(graphics, x, y, 0, icon.style, Config.COMPASS_ICON_SIZE.get());
            graphics.setColor(1, 1, 1, 1);
        });
    }

    private HudCompassLink() {
    }

    static void show(LocalPlayer player, List<Place> places) {
        PointsOfInterest.WorldPoints points = player.getData(HudCompass.POINTS_OF_INTEREST_ATTACHMENT).get(player.level());
        Set<Place> wanted = new HashSet<>();
        for (Place place : places) if (place.onCompass() && place.dim().equals(Layers.base(player.level().dimension().location()))) wanted.add(place);
        for (PointInfo<?> point : List.copyOf(points.getPoints())) {
            if (!(point instanceof Point ours)) continue;
            if (wanted.remove(ours.place)) ours.label(player);
            else points.removePoint(ours.getInternalId());
        }
        for (Place place : wanted) {
            Point point = new Point(place);
            point.label(player);
            points.addPoint(point);
        }
    }

    private record Icon(int style) implements IIconData<Icon> {
        @Override
        public IconDataSerializer<Icon> getSerializer() {
            return ICONS;
        }
    }

    private static final class Icons extends IconDataSerializer<Icon> {
        @Override
        public CompoundTag write(Icon data, CompoundTag tag) {
            tag.putInt("style", data.style);
            return tag;
        }

        @Override
        public Icon read(CompoundTag tag) {
            return new Icon(tag.getInt("style"));
        }

        @Override
        public void write(Icon data, FriendlyByteBuf buffer) {
            buffer.writeVarInt(data.style);
        }

        @Override
        public Icon read(FriendlyByteBuf buffer) {
            return new Icon(buffer.readVarInt());
        }
    }

    private static final class Point extends PointInfo<Point> {
        private final Place place;
        private int distance = -1;

        Point(Place place) {
            super(TYPE, true, Component.empty(), new Icon(place == null ? 0 : place.style()));
            this.place = place;
            clientPoint();
        }

        void label(Player player) {
            int now = (int) Math.sqrt(player.distanceToSqr(place.x() + 0.5, player.getY(), place.z() + 0.5));
            if (now == distance) return;
            distance = now;
            Component away = Component.translatable("screen.boundless_atlas.distance", now);
            setLabel(place.named() ? Component.empty().append(place.name()).append("  ").append(away) : away);
        }

        @Override
        public Vec3 getPosition() {
            return new Vec3(place.x() + 0.5, place.y() == null ? 64 : place.y(), place.z() + 0.5);
        }

        @Override
        public Vec3 getPosition(Player player, float partialTicks) {
            Vec3 eye = player.getPosition(partialTicks);
            Vec3 way = new Vec3(place.x() + 0.5 - eye.x, 0, place.z() + 0.5 - eye.z);
            if (way.length() > NEAR) way = way.normalize().scale(NEAR);
            return new Vec3(eye.x + way.x, place.y() == null ? eye.y : Math.clamp(place.y(), eye.y - NEAR, eye.y + NEAR), eye.z + way.z);
        }

        @Override
        public boolean displayVerticalDistance(Player player) {
            return place.y() != null;
        }

        @Override
        protected void serializeAdditional(CompoundTag tag) {
        }

        @Override
        protected void deserializeAdditional(CompoundTag tag) {
        }

        @Override
        protected void serializeAdditional(FriendlyByteBuf buffer) {
        }

        @Override
        protected void deserializeAdditional(FriendlyByteBuf buffer) {
        }
    }
}
