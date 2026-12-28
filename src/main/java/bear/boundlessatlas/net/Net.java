package bear.boundlessatlas.net;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.server.Deaths;
import bear.boundlessatlas.server.MapActions;
import bear.boundlessatlas.server.SurveySync;
import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.ChunkShot;
import bear.boundlessatlas.survey.Death;
import bear.boundlessatlas.survey.Pin;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Net {
    /** Asks for the terrain kinds of a region instead of its picture. */
    public static final int KINDS_LEVEL = -1;
    public static final int MAX_REQUESTS = 64;
    public static final int MAX_PIECES = 36;

    /** Set by the client; stays unused on a dedicated server. */
    public static Consumer<CustomPacketPayload> clientHandler = p -> {
    };

    public enum View {
        ATLAS, LECTERN, SHEET
    }

    public record ChunkEntry(int cx, int cz, ChunkShot shot) {
    }

    public record DimEntry(ResourceLocation dim, ChunkRect bounds, int chunks) {
    }

    public record TileRef(ResourceLocation dim, int level, int x, int z) {
    }

    // To the client

    /** @param people how many players drew this map */
    public record SurveyMeta(UUID survey, int people, List<DimEntry> dims, List<Pin> pins) implements CustomPacketPayload {
        static final Type<SurveyMeta> TYPE = named("meta");

        static SurveyMeta read(RegistryFriendlyByteBuf buf) {
            return new SurveyMeta(buf.readUUID(), buf.readVarInt(),
                    buf.readList(b -> new DimEntry(b.readResourceLocation(), ChunkRect.STREAM_CODEC.decode(b), b.readVarInt())),
                    readList(buf, Pin::read));
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(survey);
            buf.writeVarInt(people);
            buf.writeCollection(dims, (b, d) -> {
                b.writeResourceLocation(d.dim);
                ChunkRect.STREAM_CODEC.encode(b, d.bounds);
                b.writeVarInt(d.chunks);
            });
            writeList(buf, pins, Pin::write);
        }

        @Override
        public Type<SurveyMeta> type() {
            return TYPE;
        }
    }

    public record OpenMap(UUID survey, View view, ResourceLocation dim) implements CustomPacketPayload {
        static final Type<OpenMap> TYPE = named("open");

        static OpenMap read(RegistryFriendlyByteBuf buf) {
            return new OpenMap(buf.readUUID(), buf.readEnum(View.class), buf.readResourceLocation());
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(survey);
            buf.writeEnum(view);
            buf.writeResourceLocation(dim);
        }

        @Override
        public Type<OpenMap> type() {
            return TYPE;
        }
    }

    /** @param data deflated; empty if nothing is drawn there */
    public record TileData(UUID survey, TileRef tile, byte[] data) implements CustomPacketPayload {
        static final Type<TileData> TYPE = named("tile");

        static TileData read(RegistryFriendlyByteBuf buf) {
            return new TileData(buf.readUUID(), readRef(buf), buf.readByteArray(1 << 19));
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(survey);
            writeRef(buf, tile);
            buf.writeByteArray(data);
        }

        @Override
        public Type<TileData> type() {
            return TYPE;
        }
    }

    public record ChunksDrawn(UUID survey, ResourceLocation dim, List<ChunkEntry> chunks) implements CustomPacketPayload {
        static final Type<ChunksDrawn> TYPE = named("chunks");

        static ChunksDrawn read(RegistryFriendlyByteBuf buf) {
            return new ChunksDrawn(buf.readUUID(), buf.readResourceLocation(),
                    readList(buf, b -> new ChunkEntry(b.readInt(), b.readInt(), ChunkShot.read(b))));
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(survey);
            buf.writeResourceLocation(dim);
            writeList(buf, chunks, (c, b) -> {
                b.writeInt(c.cx);
                b.writeInt(c.cz);
                c.shot.write(b);
            });
        }

        @Override
        public Type<ChunksDrawn> type() {
            return TYPE;
        }
    }

    /** Everything the client knows about this map's terrain is out of date. */
    public record Redrawn(UUID survey) implements CustomPacketPayload {
        static final Type<Redrawn> TYPE = named("redrawn");

        static Redrawn read(RegistryFriendlyByteBuf buf) {
            return new Redrawn(buf.readUUID());
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(survey);
        }

        @Override
        public Type<Redrawn> type() {
            return TYPE;
        }
    }

    /** Where the player died, oldest first. */
    public record DeathList(List<Death> deaths) implements CustomPacketPayload {
        static final Type<DeathList> TYPE = named("deaths");

        static DeathList read(RegistryFriendlyByteBuf buf) {
            return new DeathList(readList(buf, Death::read));
        }

        void write(RegistryFriendlyByteBuf buf) {
            writeList(buf, deaths, Death::write);
        }

        @Override
        public Type<DeathList> type() {
            return TYPE;
        }
    }

    // To the server

    public record ForgetDeath(long time) implements CustomPacketPayload {
        static final Type<ForgetDeath> TYPE = named("forget_death");

        static ForgetDeath read(RegistryFriendlyByteBuf buf) {
            return new ForgetDeath(buf.readLong());
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeLong(time);
        }

        @Override
        public Type<ForgetDeath> type() {
            return TYPE;
        }
    }

    /** Asks to be moved to a place on the map. Needs the permission the vanilla teleport command needs. */
    public record Travel(ResourceLocation dim, int x, Optional<Integer> y, int z) implements CustomPacketPayload {
        static final Type<Travel> TYPE = named("travel");

        static Travel read(RegistryFriendlyByteBuf buf) {
            return new Travel(buf.readResourceLocation(), buf.readInt(), buf.readOptional(FriendlyByteBuf::readInt), buf.readInt());
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeResourceLocation(dim);
            buf.writeInt(x);
            buf.writeOptional(y, FriendlyByteBuf::writeInt);
            buf.writeInt(z);
        }

        @Override
        public Type<Travel> type() {
            return TYPE;
        }
    }

    /** Offers a marked place to everyone in the chat. */
    public record SharePin(Pin pin) implements CustomPacketPayload {
        static final Type<SharePin> TYPE = named("share");

        static SharePin read(RegistryFriendlyByteBuf buf) {
            return new SharePin(Pin.read(buf));
        }

        void write(RegistryFriendlyByteBuf buf) {
            pin.write(buf);
        }

        @Override
        public Type<SharePin> type() {
            return TYPE;
        }
    }

    public record RequestTiles(UUID survey, List<TileRef> tiles) implements CustomPacketPayload {
        static final Type<RequestTiles> TYPE = named("request_tiles");

        static RequestTiles read(RegistryFriendlyByteBuf buf) {
            return new RequestTiles(buf.readUUID(), readList(buf, Net::readRef));
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(survey);
            writeList(buf, tiles, (t, b) -> writeRef(b, t));
        }

        @Override
        public Type<RequestTiles> type() {
            return TYPE;
        }
    }

    /** Cuts an area out of the atlas in use, or copies it. */
    public record CutArea(ResourceLocation dim, ChunkRect rect, boolean copy) implements CustomPacketPayload {
        static final Type<CutArea> TYPE = named("cut");

        static CutArea read(RegistryFriendlyByteBuf buf) {
            return new CutArea(buf.readResourceLocation(), ChunkRect.STREAM_CODEC.decode(buf), buf.readBoolean());
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeResourceLocation(dim);
            ChunkRect.STREAM_CODEC.encode(buf, rect);
            buf.writeBoolean(copy);
        }

        @Override
        public Type<CutArea> type() {
            return TYPE;
        }
    }

    public record EditPin(Pin pin, boolean remove) implements CustomPacketPayload {
        static final Type<EditPin> TYPE = named("pin");

        static EditPin read(RegistryFriendlyByteBuf buf) {
            return new EditPin(Pin.read(buf), buf.readBoolean());
        }

        void write(RegistryFriendlyByteBuf buf) {
            pin.write(buf);
            buf.writeBoolean(remove);
        }

        @Override
        public Type<EditPin> type() {
            return TYPE;
        }
    }

    /** Joins fitted pieces, given by inventory slot. */
    public record JoinPieces(BlockPos table, List<Integer> slots) implements CustomPacketPayload {
        static final Type<JoinPieces> TYPE = named("join");

        static JoinPieces read(RegistryFriendlyByteBuf buf) {
            return new JoinPieces(buf.readBlockPos(), readList(buf, RegistryFriendlyByteBuf::readVarInt));
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(table);
            writeList(buf, slots, (s, b) -> b.writeVarInt(s));
        }

        @Override
        public Type<JoinPieces> type() {
            return TYPE;
        }
    }

    /** Draws the held sheet into the atlas in use. */
    public record PasteSheet() implements CustomPacketPayload {
        static final Type<PasteSheet> TYPE = named("paste");

        @Override
        public Type<PasteSheet> type() {
            return TYPE;
        }
    }

    private Net() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("2");
        toClient(r, SurveyMeta.TYPE, SurveyMeta::write, SurveyMeta::read);
        toClient(r, OpenMap.TYPE, OpenMap::write, OpenMap::read);
        toClient(r, TileData.TYPE, TileData::write, TileData::read);
        toClient(r, ChunksDrawn.TYPE, ChunksDrawn::write, ChunksDrawn::read);
        toClient(r, Redrawn.TYPE, Redrawn::write, Redrawn::read);
        toClient(r, DeathList.TYPE, DeathList::write, DeathList::read);
        toServer(r, ForgetDeath.TYPE, ForgetDeath::write, ForgetDeath::read, Deaths::forget);
        toServer(r, Travel.TYPE, Travel::write, Travel::read, MapActions::travel);
        toServer(r, SharePin.TYPE, SharePin::write, SharePin::read, MapActions::share);
        toServer(r, RequestTiles.TYPE, RequestTiles::write, RequestTiles::read, SurveySync::request);
        toServer(r, CutArea.TYPE, CutArea::write, CutArea::read, MapActions::cut);
        toServer(r, EditPin.TYPE, EditPin::write, EditPin::read, MapActions::editPin);
        toServer(r, JoinPieces.TYPE, JoinPieces::write, JoinPieces::read, MapActions::join);
        toServer(r, PasteSheet.TYPE, (p, b) -> {
        }, b -> new PasteSheet(), (p, player) -> MapActions.paste(player));
    }

    private static <T extends CustomPacketPayload> void toClient(PayloadRegistrar r, CustomPacketPayload.Type<T> type,
                                                                 BiConsumer<T, RegistryFriendlyByteBuf> write, java.util.function.Function<RegistryFriendlyByteBuf, T> read) {
        r.playToClient(type, StreamCodec.of((b, p) -> write.accept(p, b), read::apply), (p, context) -> clientHandler.accept(p));
    }

    private static <T extends CustomPacketPayload> void toServer(PayloadRegistrar r, CustomPacketPayload.Type<T> type,
                                                                 BiConsumer<T, RegistryFriendlyByteBuf> write, java.util.function.Function<RegistryFriendlyByteBuf, T> read,
                                                                 BiConsumer<T, ServerPlayer> handler) {
        r.playToServer(type, StreamCodec.of((b, p) -> write.accept(p, b), read::apply), (p, context) -> {
            if (context.player() instanceof ServerPlayer player) handler.accept(p, player);
        });
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> named(String name) {
        return new CustomPacketPayload.Type<>(BoundlessAtlas.id(name));
    }

    private static <T> List<T> readList(RegistryFriendlyByteBuf buf, java.util.function.Function<RegistryFriendlyByteBuf, T> read) {
        int size = buf.readVarInt();
        if (size < 0 || size > buf.readableBytes()) throw new io.netty.handler.codec.DecoderException("Bad list size " + size);
        List<T> list = new java.util.ArrayList<>(size);
        for (int i = 0; i < size; i++) list.add(read.apply(buf));
        return list;
    }

    private static <T> void writeList(RegistryFriendlyByteBuf buf, List<T> list, BiConsumer<T, RegistryFriendlyByteBuf> write) {
        buf.writeVarInt(list.size());
        for (T value : list) write.accept(value, buf);
    }

    private static TileRef readRef(RegistryFriendlyByteBuf buf) {
        return new TileRef(buf.readResourceLocation(), buf.readByte(), buf.readInt(), buf.readInt());
    }

    private static void writeRef(RegistryFriendlyByteBuf buf, TileRef tile) {
        buf.writeResourceLocation(tile.dim);
        buf.writeByte(tile.level);
        buf.writeInt(tile.x);
        buf.writeInt(tile.z);
    }
}
