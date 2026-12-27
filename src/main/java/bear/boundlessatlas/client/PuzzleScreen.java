package bear.boundlessatlas.client;

import bear.boundlessatlas.BoundlessAtlas;
import bear.boundlessatlas.net.Net;
import bear.boundlessatlas.survey.ChunkRect;
import bear.boundlessatlas.survey.SheetInfo;
import bear.boundlessatlas.world.MapSheetItem;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Cut-out maps scattered on a table. Dragging one next to where it belongs makes it snap in; fitted pieces move as one
 * and can be joined into a single map. Pieces carry no coordinates here, so finding the place is up to the player.
 */
final class PuzzleScreen extends Screen {
    private static final int EDGE = 12;
    private static final int BAR = 24;
    /** How close, in GUI units, a piece has to be dropped. */
    private static final int SNAP = 9;
    private static final long FLASH_MILLIS = 450;

    /** A piece lies at its true place in the world plus an offset. Fitted pieces share the same offset. */
    private static final class Piece {
        final int slot;
        final SheetInfo sheet;
        double offsetX;
        double offsetZ;
        int group;

        Piece(int slot, SheetInfo sheet, int group) {
            this.slot = slot;
            this.sheet = sheet;
            this.group = group;
        }

        double left() {
            return sheet.rect().minX() * 16d + offsetX;
        }

        double top() {
            return sheet.rect().minZ() * 16d + offsetZ;
        }

        double width() {
            return sheet.rect().width() * 16d;
        }

        double height() {
            return sheet.rect().height() * 16d;
        }
    }

    private final BlockPos table;
    /** Drawn in order, so the last one is on top. */
    private final List<Piece> pieces = new ArrayList<>();
    private int nextGroup;
    @Nullable
    private ResourceLocation dim;
    private double centerX;
    private double centerZ;
    private int zoom = MapPainter.NATURAL;
    private boolean laidOut;
    @Nullable
    private Piece held;
    private boolean panning;
    /** The group touched last, which the join button acts on. */
    private int chosen = -1;
    private int flashing = -1;
    private long flashUntil;
    private Button joinButton;
    private Button dimensionButton;

    PuzzleScreen(BlockPos table) {
        super(Component.translatable("screen.boundless_atlas.puzzle"));
        this.table = table;
    }

    @Override
    protected void init() {
        int y = height - EDGE - 18;
        addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.scatter"), b -> scatter()).bounds(EDGE, y, 70, 18).build());
        dimensionButton = addRenderableWidget(Button.builder(Component.empty(), b -> nextDimension()).bounds(EDGE + 72, y, 90, 18).build());
        joinButton = addRenderableWidget(Button.builder(Component.translatable("button.boundless_atlas.join"), b -> join()).bounds(width - EDGE - 90, y, 90, 18).build());
        refresh();
        if (!laidOut) {
            laidOut = true;
            scatter();
        }
        updateButtons();
    }

    private Set<ResourceLocation> dimensions() {
        Set<ResourceLocation> dims = new LinkedHashSet<>();
        Inventory inventory = minecraft.player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            SheetInfo sheet = inventory.getItem(slot).get(BoundlessAtlas.SHEET.get());
            if (sheet != null) dims.add(sheet.dim());
        }
        return dims;
    }

    private void nextDimension() {
        List<ResourceLocation> dims = List.copyOf(dimensions());
        if (dims.isEmpty()) return;
        dim = dims.get((dims.indexOf(dim) + 1) % dims.size());
        pieces.clear();
        refresh();
        scatter();
    }

    /** Matches the pieces to the inventory. True if any were added or are gone. */
    private boolean refresh() {
        Set<ResourceLocation> dims = dimensions();
        if (dim == null || !dims.contains(dim)) dim = dims.isEmpty() ? null : dims.iterator().next();
        Inventory inventory = minecraft.player.getInventory();
        boolean changed = pieces.removeIf(p -> !p.sheet.equals(inventory.getItem(p.slot).get(BoundlessAtlas.SHEET.get())) || !p.sheet.dim().equals(dim));
        for (int slot = 0; slot < inventory.getContainerSize() && pieces.size() < Net.MAX_PIECES; slot++) {
            SheetInfo sheet = inventory.getItem(slot).get(BoundlessAtlas.SHEET.get());
            int at = slot;
            if (sheet == null || !sheet.dim().equals(dim) || pieces.stream().anyMatch(p -> p.slot == at)) continue;
            Piece piece = new Piece(slot, sheet, nextGroup++);
            place(piece, centerX - piece.width() / 2, centerZ - piece.height() / 2);
            pieces.add(piece);
            changed = true;
        }
        if (changed && held != null && !pieces.contains(held)) held = null;
        return changed;
    }

    private static void place(Piece piece, double left, double top) {
        piece.offsetX = left - piece.sheet.rect().minX() * 16d;
        piece.offsetZ = top - piece.sheet.rect().minZ() * 16d;
    }

    /** Lays every piece out loose, in a random order, and picks a zoom that shows them all. */
    private void scatter() {
        chosen = -1;
        if (pieces.isEmpty()) return;
        RandomSource random = RandomSource.create();
        List<Piece> order = new ArrayList<>(pieces);
        net.minecraft.Util.shuffle(order, random);
        double cell = 0;
        for (Piece piece : order) cell = Math.max(cell, Math.max(piece.width(), piece.height()));
        cell *= 1.12;
        int columns = (int) Math.ceil(Math.sqrt(order.size() * (double) mapWidth() / mapHeight()));
        int rows = (order.size() + columns - 1) / columns;
        for (int i = 0; i < order.size(); i++) {
            Piece piece = order.get(i);
            piece.group = nextGroup++;
            double x = (i % columns + 0.5) * cell + (random.nextDouble() - 0.5) * (cell - piece.width()) * 0.8;
            double z = (i / columns + 0.5) * cell + (random.nextDouble() - 0.5) * (cell - piece.height()) * 0.8;
            place(piece, x - piece.width() / 2, z - piece.height() / 2);
        }
        centerX = columns * cell / 2;
        centerZ = rows * cell / 2;
        double fit = Math.min(mapWidth() / (columns * cell), mapHeight() / (rows * cell)) * MapPainter.guiScale();
        zoom = MapPainter.ZOOM_COUNT - 1;
        while (zoom > 0 && MapPainter.pixelsPerBlock(zoom) > fit) zoom--;
        updateButtons();
    }

    private List<Piece> group(int group) {
        return pieces.stream().filter(p -> p.group == group).toList();
    }

    private void updateButtons() {
        joinButton.active = group(chosen).size() > 1;
        dimensionButton.visible = dimensions().size() > 1;
        if (dim != null) dimensionButton.setMessage(MapSheetItem.dimensionName(dim));
    }

    private void join() {
        List<Piece> group = group(chosen);
        if (group.size() < 2) return;
        PacketDistributor.sendToServer(new Net.JoinPieces(table, group.stream().map(p -> p.slot).toList()));
    }

    @Override
    public void tick() {
        if (minecraft.player == null || !minecraft.player.canInteractWithBlock(table, 4)) {
            onClose();
            return;
        }
        if (refresh()) updateButtons();
    }

    private int mapWidth() {
        return width - EDGE * 2;
    }

    private int mapHeight() {
        return height - EDGE * 2 - BAR;
    }

    private double scale() {
        return MapPainter.pixelsPerBlock(zoom) / MapPainter.guiScale();
    }

    private double screenX(double x) {
        return EDGE + mapWidth() / 2d + (x - centerX) * scale();
    }

    private double screenY(double z) {
        return EDGE + mapHeight() / 2d + (z - centerZ) * scale();
    }

    private double tableX(double mouseX) {
        return centerX + (mouseX - EDGE - mapWidth() / 2d) / scale();
    }

    private double tableZ(double mouseY) {
        return centerZ + (mouseY - EDGE - mapHeight() / 2d) / scale();
    }

    private boolean overTable(double x, double y) {
        return x >= EDGE && y >= EDGE && x < EDGE + mapWidth() && y < EDGE + mapHeight();
    }

    @Nullable
    private Piece pieceAt(double mouseX, double mouseY) {
        double x = tableX(mouseX);
        double z = tableZ(mouseY);
        for (int i = pieces.size() - 1; i >= 0; i--) {
            Piece p = pieces.get(i);
            if (x >= p.left() && z >= p.top() && x < p.left() + p.width() && z < p.top() + p.height()) return p;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (!overTable(x, y)) return false;
        held = button == 0 ? pieceAt(x, y) : null;
        if (held != null) {
            List<Piece> group = group(held.group);
            pieces.removeAll(group);
            pieces.addAll(group);
            chosen = held.group;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.2f));
        } else {
            panning = true;
        }
        updateButtons();
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (held != null) {
            for (Piece piece : group(held.group)) {
                piece.offsetX += dx / scale();
                piece.offsetZ += dy / scale();
            }
            return true;
        }
        if (panning) {
            centerX -= dx / scale();
            centerZ -= dy / scale();
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (held != null) {
            snap();
            held = null;
            updateButtons();
        }
        panning = false;
        return super.mouseReleased(x, y, button);
    }

    /** Fits the held group to whatever it was dropped beside, and then to anything that now also lines up. */
    private void snap() {
        boolean snapped = false;
        boolean again = true;
        while (again) {
            again = false;
            for (Piece mine : group(chosen)) {
                Piece near = neighbour(mine);
                if (near == null) continue;
                double offsetX = near.offsetX;
                double offsetZ = near.offsetZ;
                for (Piece piece : group(chosen)) {
                    piece.offsetX = offsetX;
                    piece.offsetZ = offsetZ;
                }
                for (Piece piece : group(near.group)) piece.group = chosen;
                snapped = true;
                again = true;
                break;
            }
        }
        if (!snapped) return;
        flashing = chosen;
        flashUntil = System.currentTimeMillis() + FLASH_MILLIS;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_FRAME_ADD_ITEM, 1f));
    }

    @Nullable
    private Piece neighbour(Piece mine) {
        double reach = SNAP / scale();
        for (Piece other : pieces) {
            if (other.group != mine.group && mine.sheet.rect().joins(other.sheet.rect())
                    && Math.abs(other.offsetX - mine.offsetX) <= reach && Math.abs(other.offsetZ - mine.offsetZ) <= reach) return other;
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0 || !overTable(x, y)) return super.mouseScrolled(x, y, scrollX, scrollY);
        double tx = tableX(x);
        double tz = tableZ(y);
        zoom = MapPainter.clampZoom(zoom + (scrollY > 0 ? 1 : -1));
        centerX += tx - tableX(x);
        centerZ += tz - tableZ(y);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (super.keyPressed(key, scan, modifiers)) return true;
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(graphics);
        MapPainter.frame(graphics, EDGE, EDGE, mapWidth(), mapHeight());
        ResourceLocation wood = ResourceLocation.withDefaultNamespace("textures/block/dark_oak_planks.png");
        graphics.blit(wood, EDGE, EDGE, 0, 0, mapWidth(), mapHeight(), 16, 16);
        graphics.fill(EDGE, EDGE, EDGE + mapWidth(), EDGE + mapHeight(), 0x50000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        graphics.enableScissor(EDGE, EDGE, EDGE + mapWidth(), EDGE + mapHeight());
        for (Piece piece : pieces) renderPiece(graphics, piece);
        graphics.disableScissor();
        Component hint = Component.translatable(pieces.isEmpty() ? "screen.boundless_atlas.puzzle_empty"
                : group(chosen).size() > 1 ? "screen.boundless_atlas.puzzle_ready" : "screen.boundless_atlas.puzzle_hint");
        graphics.fill(EDGE + 2, EDGE + 2, EDGE + font.width(hint) + 8, EDGE + 14, 0xA0000000);
        graphics.drawString(font, hint, EDGE + 5, EDGE + 4, 0xFFFFFFFF);
    }

    private void renderPiece(GuiGraphics graphics, Piece piece) {
        int x0 = (int) Math.round(screenX(piece.left()));
        int y0 = (int) Math.round(screenY(piece.top()));
        int x1 = Math.max(x0 + 1, (int) Math.round(screenX(piece.left() + piece.width())));
        int y1 = Math.max(y0 + 1, (int) Math.round(screenY(piece.top() + piece.height())));
        if (x1 < 0 || y1 < 0 || x0 > width || y0 > height) return;
        boolean lifted = held != null && held.group == piece.group;
        int shadow = lifted ? 4 : 1;
        graphics.fill(x0 + shadow, y0 + shadow, x1 + shadow, y1 + shadow, 0x60000000);
        graphics.fill(x0, y0, x1, y1, 0xFFD6BE96);
        ChunkRect rect = piece.sheet.rect();
        double pixels = MapPainter.pixelsPerBlock(zoom);
        MapPainter.paintAt(graphics, piece.sheet.survey(), piece.sheet.dim(), x0, y0, x1 - x0, y1 - y0, rect.minX() * 16d * pixels, rect.minZ() * 16d * pixels, zoom);
        boolean flash = piece.group == flashing && System.currentTimeMillis() < flashUntil;
        if (flash) graphics.fill(x0, y0, x1, y1, 0x50FFF0B0);
        // Fitted pieces lose the edge they share, so the picture closes up.
        int line = lifted || piece.group == chosen ? 0xFFFFE080 : 0xFF4A2F19;
        boolean alone = group(piece.group).size() == 1;
        if (alone || !covered(piece, 0, -1)) graphics.fill(x0, y0, x1, y0 + 1, line);
        if (alone || !covered(piece, 0, 1)) graphics.fill(x0, y1 - 1, x1, y1, line);
        if (alone || !covered(piece, -1, 0)) graphics.fill(x0, y0, x0 + 1, y1, line);
        if (alone || !covered(piece, 1, 0)) graphics.fill(x1 - 1, y0, x1, y1, line);
    }

    /** True if a fitted neighbour lies along the whole side. */
    private boolean covered(Piece piece, int dx, int dz) {
        ChunkRect r = piece.sheet.rect();
        ChunkRect side = new ChunkRect(dx > 0 ? r.maxX() + 1 : dx < 0 ? r.minX() - 1 : r.minX(), dz > 0 ? r.maxZ() + 1 : dz < 0 ? r.minZ() - 1 : r.minZ(),
                dx < 0 ? r.minX() - 1 : dx > 0 ? r.maxX() + 1 : r.maxX(), dz < 0 ? r.minZ() - 1 : dz > 0 ? r.maxZ() + 1 : r.maxZ());
        for (Piece other : pieces) {
            ChunkRect o = other.sheet.rect();
            if (other != piece && other.group == piece.group && o.contains(side.minX(), side.minZ()) && o.contains(side.maxX(), side.maxZ())) return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
