package com.cybersicilian.exile_core.ui.client.board;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Stands one {@link WorldBoard} up at a time, in the world, for the player who asked for it. It rises on the far side
 * of its block, facing you (or hangs on the near side when something stands on the block). Aim with the crosshair: use
 * picks (sneaking, the larger amount), the wheel turns its rows, a hit folds it, and so does using the block again,
 * walking off or turning away. No screen opens, so you can move and work the block under it meanwhile.
 */
public final class WorldBoards {
    private static final float TILT = 8, RISE = 0.1f, REACH = 4.5f;
    private static final long POP_MS = 140;
    /** Turned away this long (ticks), it folds. */
    private static final int AWAY = 50;
    /** What a lit thing is read by, however dark the room. */
    private static final int READ_LIGHT = 11;
    private static final int EDGE = 2, LEG = 7, LEG_W = 3;

    /** The board that is up: where it stands, and where you point on it. */
    private static final class Up {
        final WorldBoard board;
        final ClientLevel level;
        final BlockState on;
        final Vec3 foot;
        final float yaw;
        final boolean legs;
        final long born = Util.getMillis();
        long folded = -1;
        int scroll, away;
        boolean aimed;
        int entry = -1;

        Up(WorldBoard board, ClientLevel level, Vec3 eye) {
            this.board = board;
            this.level = level;
            BlockPos pos = board.pos(), above = pos.above();
            this.on = level.getBlockState(pos);
            Vec3 mid = Vec3.atBottomCenterOf(pos);
            Direction far = Direction.getNearest(mid.x - eye.x, 0, mid.z - eye.z);
            VoxelShape shape = on.getShape(level, pos);
            double top = shape.isEmpty() ? 1 : shape.max(Direction.Axis.Y);
            boolean room = level.getBlockState(above).getCollisionShape(level, above).isEmpty();
            this.legs = room && board.legs();
            Vec3 way = Vec3.atLowerCornerOf(far.getNormal());
            this.foot = room ? mid.add(way.scale(board.behind())).add(0, top + (legs ? RISE : 0), 0)
                    : mid.add(way.scale(-0.56)).add(0, 0.02, 0);
            this.yaw = -far.getOpposite().toYRot();
        }

        boolean folding() { return folded >= 0; }

        Vec3 middle() { return foot.add(0, 0.5, 0); }

        /** From the board's own space (its foot, y up, z toward the reader) to the world around {@code from}. */
        Matrix4f place(Vec3 from) {
            return new Matrix4f().translate((float) (foot.x - from.x), (float) (foot.y - from.y), (float) (foot.z - from.z))
                    .rotateY(yaw * Mth.DEG_TO_RAD).rotateX(-TILT * Mth.DEG_TO_RAD);
        }
    }

    @Nullable private static Up up;

    private WorldBoards() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener(WorldBoards::render);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WorldBoards::use);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WorldBoards::turn);
        NeoForge.EVENT_BUS.addListener((RenderHighlightEvent.Block e) -> { if (up != null && up.aimed) e.setCanceled(true); });
    }

    /** Stands a board up in place of any other; asking again for the block whose board is up folds it. */
    public static void open(WorldBoard board) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean again = up != null && !up.folding() && up.board.pos().equals(board.pos());
        fold();
        mc.options.keyUse.setDown(false);   // as opening a screen does: holding the key must not use the board at once
        if (again) return;
        up = new Up(board, mc.level, mc.player.getEyePosition());
        play(SoundEvents.CHISELED_BOOKSHELF_INSERT, 0.8f);
        if (board.size() == 0) play(SoundEvents.DECORATED_POT_INSERT_FAIL, 0.6f);   // nothing on it
    }

    /** The board standing up on {@code pos}, or null. */
    @Nullable
    public static WorldBoard at(BlockPos pos) {
        return up != null && !up.folding() && up.board.pos().equals(pos) ? up.board : null;
    }

    /** What hangs on the board changed in place. */
    public static void changed(WorldBoard board) {
        if (up != null && up.board == board) up.scroll = WorldBoard.GRID.scrolled(up.scroll, 0, board.size());
    }

    /** Folds the board that is up, if any. */
    public static void fold() {
        Up u = up;
        if (u == null || u.folding()) return;
        u.folded = Util.getMillis();
        u.aimed = false;
        point(u, -1);
    }

    private static void point(Up u, int entry) {
        if (u.entry == entry) return;
        u.entry = entry;
        u.board.pointed(entry);
    }

    private static void play(SoundEvent sound, float volume) {
        if (up != null) up.level.playLocalSound(up.board.pos(), sound, SoundSource.BLOCKS, volume, 1f, false);
    }

    private static void tick() {
        Up u = up;
        if (u == null) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level != u.level) {
            point(u, -1);
            up = null;
            return;
        }
        if (u.folding()) {
            if (Util.getMillis() - u.folded > POP_MS) up = null;
            return;
        }
        Vec3 to = u.middle().subtract(player.getEyePosition());
        u.away = to.normalize().dot(player.getViewVector(1f)) < 0.25 ? u.away + 1 : 0;
        if (u.away > AWAY || to.length() > REACH + 0.5 || !player.isAlive() || mc.screen instanceof PauseScreen
                || !u.level.getBlockState(u.board.pos()).is(u.on.getBlock()) || u.board.done(u.level)) fold();
    }

    // ---- Pointing --------------------------------------------------------------------------------------------

    /** Where the crosshair meets the board, if it does and nothing nearer is in the way. */
    private static void aim(Up u, Camera cam) {
        u.aimed = false;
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
                    entry = WorldBoard.GRID.entry(x, y, u.scroll, u.board.size());
                }
            }
        }
        if (!u.folding()) point(u, entry);
    }

    private static void use(InputEvent.InteractionKeyMappingTriggered e) {
        Up u = up;
        if (u == null || !u.aimed || !e.isUseItem() && !e.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        e.setCanceled(true);
        e.setSwingHand(false);
        if (e.isAttack()) {
            mc.options.keyAttack.setDown(false);   // a held hit must not go on into what stands behind
            fold();
            return;
        }
        if (e.getHand() != InteractionHand.MAIN_HAND || u.entry < 0 || mc.player == null) return;
        e.setSwingHand(true);
        play(u.board.pickSound(), 0.8f);
        if (!u.board.pick(u.entry, mc.player.isShiftKeyDown())) {
            mc.options.keyUse.setDown(false);
            fold();
        }
    }

    private static void turn(InputEvent.MouseScrollingEvent e) {
        Up u = up;
        if (u == null || !u.aimed || e.getScrollDeltaY() == 0 || WorldBoard.GRID.maxScroll(u.board.size()) == 0) return;
        e.setCanceled(true);
        int to = WorldBoard.GRID.scrolled(u.scroll, e.getScrollDeltaY() > 0 ? -1 : 1, u.board.size());
        if (to == u.scroll) return;
        u.scroll = to;
        play(SoundEvents.BOOK_PAGE_TURN, 0.4f);
    }

    // ---- Drawing ---------------------------------------------------------------------------------------------

    private static void render(RenderLevelStageEvent e) {
        Up u = up;
        if (u == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != u.level) return;
        aim(u, e.getCamera());
        long now = Util.getMillis();
        float shown = u.folding() ? 1 - (now - u.folded) / (float) POP_MS : (now - u.born) / (float) POP_MS;
        shown = Mth.clamp(shown, 0, 1);
        if (shown <= 0) return;
        Vec3 cam = e.getCamera().getPosition();
        Vec3 face = u.middle().add(Vec3.directionFromRotation(0, -u.yaw).scale(0.2));
        int world = LevelRenderer.getLightColor(u.level, BlockPos.containing(face));
        int read = LightTexture.pack(Math.max(READ_LIGHT, LightTexture.block(world)), LightTexture.sky(world));
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(u.foot.x - cam.x, u.foot.y - cam.y, u.foot.z - cam.z);
        pose.mulPose(Axis.YP.rotationDegrees(u.yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-TILT));
        float grown = 0.4f + 0.6f * shown * (2 - shown);
        pose.scale(grown * WorldBoard.PX, grown * WorldBoard.PX, grown * WorldBoard.PX);
        pose.translate(-WorldBoard.SIDE / 2f, 0, 0);
        draw(u, new BoardPainter(pose, buffers, world), read);
        pose.popPose();
        buffers.endBatch();
    }

    /** The board, what hangs on it, then its figures and its one line of words (each its own render type, in order). */
    private static void draw(Up u, BoardPainter by, int readLight) {
        WorldBoard b = u.board;
        BoardPainter read = by.by(readLight), shade = by.by(LightTexture.pack(2, 2));
        int side = WorldBoard.SIDE;
        by.piece(0, 0, 0, side, side, 0, b.look.v);
        by.bar(0, 0, 0, side, side, EDGE);
        if (u.legs) {
            for (int x : new int[]{10, side - 10 - LEG_W}) {
                by.bar(x, side, 0, LEG_W, LEG, EDGE);
                by.piece(x, side, 0, LEG_W, LEG, 72, 0);
            }
        }
        int first = u.scroll * WorldBoard.GRID.cols(), last = Math.min(b.size(), first + WorldBoard.GRID.shown());
        for (int i = first; i < last; i++) {
            float x = WorldBoard.GRID.x(i - first), y = WorldBoard.GRID.y(i - first);
            boolean at = i == u.entry;
            if (b.look.cards) {
                float g = at ? 1 : 0;   // the one pointed at is lifted off its ledge
                (b.lit(i) ? read : by).piece(x + 0.5f - g, y - g * 1.5f, at ? 3 : 0.5f, 10 + 2 * g, 9 + 2 * g, 84, 0, 10, 9, b.lit(i) ? 255 : 120);
            } else if (at) {
                read.piece(x, y, 0.4f, 11, 11, 84, 12);
            }
        }
        int most = WorldBoard.GRID.maxScroll(b.size());
        if (most > 0) read.piece(side - 3, 6 + (side - 21) * u.scroll / (float) most, 0.4f, 3, 9, 84, 26);
        if (u.entry < 0) b.head(read);
        for (int i = first; i < last; i++) {
            float x = WorldBoard.GRID.x(i - first) + 5.5f, y = WorldBoard.GRID.y(i - first) + (b.look.cards ? 4.5f : 5);
            boolean at = i == u.entry;
            (b.lit(i) ? read : shade).item(b.item(i), x, y - (at ? 0.5f : 0), at ? 4.2f : 1.2f, at ? 9 : 8);
        }
        for (int i = first; i < last; i++) {
            String figure = b.figure(i);
            if (figure.isEmpty()) continue;
            float x = WorldBoard.GRID.x(i - first), y = WorldBoard.GRID.y(i - first);
            (b.lit(i) ? read : by).text(Component.literal(figure), x + 1, y + 6, i == u.entry ? 5.2f : 2.2f, 9.5f, 4, 1, b.look.figure);
        }
        if (u.entry >= 0 && u.entry < b.size()) read.text(b.name(u.entry), 11, 5.5f, 0.4f, side - 22, 7, 0.5f, b.look.ink);
    }
}
