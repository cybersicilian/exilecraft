package com.cybersicilian.exile_core.ui.client.board;

import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Stands your one {@link WorldBoard} up at a time, in the world ({@link StoodBoard}), and everyone else's that the
 * server passes on ({@link BoardMirrors}). Aim with the crosshair: use picks (sneaking, the larger amount), the wheel
 * turns its rows, a hit folds it, and so does using the block again, walking off or turning away. Use its plate to
 * write a search on it ({@link BoardWriting}); a hit on the plate rubs the search out. No screen opens to pick, so you
 * can move and work the block under it meanwhile.
 */
public final class WorldBoards {
    private static final float REACH = 4.5f;
    /** Turned away this long (ticks), it folds. */
    private static final int AWAY = 50;
    /** The plate's box on the board, where a search is written. */
    private static final float PLATE_TOP = 4, PLATE_LOW = 13, PLATE_SIDE = 5;

    @Nullable private static StoodBoard up;
    private static int away;

    private WorldBoards() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener(WorldBoards::render);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WorldBoards::use);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WorldBoards::turn);
        NeoForge.EVENT_BUS.addListener((RenderHighlightEvent.Block e) -> { if (up != null && up.aimed) e.setCanceled(true); });
        BoardMirrors.init();
    }

    /** Stands a board up in place of any other; asking again for the block whose board is up folds it. */
    public static void open(WorldBoard board) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean again = up != null && !up.folding() && up.board.pos().equals(board.pos());
        fold();
        mc.options.keyUse.setDown(false);   // as opening a screen does: holding the key must not use the board at once
        if (again) return;
        up = new StoodBoard(board, mc.level, StoodBoard.facing(board.pos(), mc.player.getEyePosition()));
        away = 0;
        BoardMirrors.stood(up);
        play(SoundEvents.CHISELED_BOOKSHELF_INSERT, 0.8f);
        if (board.size() == 0) play(SoundEvents.DECORATED_POT_INSERT_FAIL, 0.6f);   // nothing on it
    }

    /** The board standing up on {@code pos}, or null. */
    @Nullable
    public static WorldBoard at(BlockPos pos) {
        return up != null && !up.folding() && up.board.pos().equals(pos) ? up.board : null;
    }

    /** Includes other readers without making their boards interactive. */
    public static boolean standingAt(BlockPos pos) {
        if (at(pos) != null) return true;
        for (StoodBoard other : BoardMirrors.all()) {
            if (!other.folding() && other.board.pos().equals(pos)) return true;
        }
        return false;
    }

    /** What hangs on the board changed in place. */
    public static void changed(WorldBoard board) {
        if (up == null || up.board != board) return;
        up.refilter();
        BoardMirrors.stood(up);
    }

    /** Folds the board that is up, if any. */
    public static void fold() {
        StoodBoard u = up;
        if (u == null || u.folding()) return;
        BoardWriting.stop();
        u.folded = Util.getMillis();
        u.aimed = u.plate = false;
        point(u, -1);
        BoardMirrors.folded();
    }

    /** Your own board while it stands, for writing on and for passing on to others. */
    @Nullable
    static StoodBoard up() { return up != null && !up.folding() ? up : null; }

    private static void point(StoodBoard u, int entry) {
        if (u.entry == entry) return;
        u.entry = entry;
        u.side = entry < 0 ? null : u.board.side(entry);
        u.board.pointed(entry);
        if (entry >= 0) play(SoundEvents.BAMBOO_WOOD_BUTTON_CLICK_ON, 0.12f);   // a light tick as the next card lifts
    }

    private static void play(SoundEvent sound, float volume) {
        if (up != null) up.level.playLocalSound(up.board.pos(), sound, SoundSource.BLOCKS, volume, 1f, false);
    }

    private static void tick() {
        StoodBoard u = up;
        BoardMirrors.tick(up());
        if (u == null) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level != u.level) {
            point(u, -1);
            up = null;
            return;
        }
        if (u.folding()) {
            if (Util.getMillis() - u.folded > StoodBoard.POP_MS) up = null;
            return;
        }
        Vec3 to = u.middle().subtract(player.getEyePosition());
        away = to.normalize().dot(player.getViewVector(1f)) < 0.25 ? away + 1 : 0;
        if (away > AWAY || to.length() > REACH + 0.5 || !player.isAlive() || mc.screen instanceof PauseScreen
                || !u.level.getBlockState(u.board.pos()).is(u.on.getBlock()) || u.board.done(u.level)) fold();
    }

    // ---- Pointing --------------------------------------------------------------------------------------------

    /** Where the crosshair meets the board, if it does and nothing nearer is in the way: a thing on it, or its plate. */
    private static void aim(StoodBoard u, Camera cam) {
        u.aimed = u.plate = false;
        int entry = -1;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null && !u.folding()) {
            Matrix4f in = u.place(cam.getPosition()).invert();
            Vector3f from = in.transformPosition(new Vector3f()), way = in.transformDirection(new Vector3f(cam.getLookVector()));
            float t = way.z < -1e-4f ? -from.z / way.z : -1;
            if (t > 0) {
                float x = (from.x + t * way.x) / WorldBoard.PX + WorldBoard.SIDE / 2f;
                float y = WorldBoard.SIDE - (from.y + t * way.y) / WorldBoard.PX;
                Vec3 at = cam.getPosition().add(new Vec3(cam.getLookVector()).scale(t));
                double far = at.distanceTo(mc.player.getEyePosition());
                HitResult hit = mc.hitResult;
                boolean hidden = hit != null && hit.getType() != HitResult.Type.MISS
                        && hit.getLocation().distanceTo(mc.player.getEyePosition()) < far - 0.1;
                if (far <= REACH && !hidden && x >= 0 && x < WorldBoard.SIDE && y >= 0 && y < WorldBoard.SIDE) {
                    u.aimed = true;
                    u.plate = y >= PLATE_TOP && y < PLATE_LOW && x >= PLATE_SIDE && x < WorldBoard.SIDE - PLATE_SIDE;
                    int place = WorldBoard.GRID.entry(x, y, u.scroll, u.count());
                    if (place >= 0) entry = u.at(place);
                } else if (far <= REACH && !hidden && u.showsPanel() && y >= 0 && y < WorldBoard.SIDE
                        && x >= u.panelX() && x < u.panelX() + WorldBoard.SIDE) {
                    u.aimed = true;   // don't place or break a block through the read-only face
                }
            }
        }
        if (!u.folding()) point(u, entry);
    }

    private static void use(InputEvent.InteractionKeyMappingTriggered e) {
        StoodBoard u = up;
        if (u == null || !u.aimed || !e.isUseItem() && !e.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        e.setCanceled(true);
        e.setSwingHand(false);
        if (e.isAttack()) {
            mc.options.keyAttack.setDown(false);   // a held hit must not go on into what stands behind
            if (u.plate && !u.typed.isEmpty()) {   // rubs the search out
                u.search("");
                play(SoundEvents.BOOK_PAGE_TURN, 0.6f);
            } else fold();
            return;
        }
        if (e.getHand() != InteractionHand.MAIN_HAND || mc.player == null) return;
        if (u.plate && u.entry < 0) {
            mc.options.keyUse.setDown(false);
            BoardWriting.start(u);
            play(SoundEvents.BOOK_PAGE_TURN, 0.5f);
            return;
        }
        if (u.entry < 0) return;
        e.setSwingHand(true);
        play(u.board.pickSound(), 0.8f);
        if (!u.board.pick(u.entry, mc.player.isShiftKeyDown())) {
            mc.options.keyUse.setDown(false);
            fold();
        }
    }

    private static void turn(InputEvent.MouseScrollingEvent e) {
        StoodBoard u = up;
        if (u == null || !u.aimed || e.getScrollDeltaY() == 0 || WorldBoard.GRID.maxScroll(u.count()) == 0) return;
        e.setCanceled(true);
        int to = WorldBoard.GRID.scrolled(u.scroll, e.getScrollDeltaY() > 0 ? -1 : 1, u.count());
        if (to == u.scroll) return;
        u.scroll = to;
        play(SoundEvents.BOOK_PAGE_TURN, 0.4f);
    }

    // ---- Drawing ---------------------------------------------------------------------------------------------

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        StoodBoard u = up;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Vec3 cam = e.getCamera().getPosition();
        boolean any = false;
        if (u != null && mc.level == u.level) {
            aim(u, e.getCamera());
            BoardDrawing.draw(u, e.getPoseStack(), buffers, cam);
            any = true;
        }
        var others = BoardMirrors.all();
        Set<StoodBoard> drawn = others.isEmpty() ? Set.of() : new HashSet<>();   // two boards on one side of one block would show through each other
        for (StoodBoard other : others) {
            if (other.level != mc.level || u != null && !u.folding() && u.board.pos().equals(other.board.pos())) continue;
            if (drawn.stream().anyMatch(d -> d.board.pos().equals(other.board.pos()) && d.facing == other.facing)) continue;
            drawn.add(other);
            BoardDrawing.draw(other, e.getPoseStack(), buffers, cam);
            any = true;
        }
        if (any) buffers.endBatch();
    }
}
