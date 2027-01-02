package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;

import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.form.RetrofitPlans;
import com.cybersicilian.exile_core.multiblock.form.MountBook;
import com.cybersicilian.exile_core.multiblock.form.FrameDrawings;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket;
import com.cybersicilian.exile_core.multiblock.form.MachineFrame;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A private guide until the player explicitly orders construction at the displayed site. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class FrameProjection {
    private record Site(BlockPos at, Direction facing) {}
    private record Ghost(BlockPos pos, char key, boolean blocked) {}
    private static FrameDiagram diagram;
    private static LedgerBlueprints.Matcher matcher;
    private static ClientLevel world;
    private static Site fixed, last;
    private static final List<Ghost> gaps = new ArrayList<>();
    private record Mount(BlockPos at, Direction face, FittingRoute.Mark mark, boolean blocked) {}
    private static final List<Mount> fittings = new ArrayList<>();
    private static int tick, shown;
    private static boolean ordering;
    private static int sequence, pending;
    private static long expires;
    private static ResourceLocation lastFrame;
    private static Component outcome;
    private static String mark;

    static void receipt(LedgerCtx c, FrameGuide frame) {
        if (outcome == null || !frame.id().equals(lastFrame)) return;
        int right = c.rx() + LedgerCtx.w(), width = c.font().width(mark);
        c.right(mark, right, c.top() + 2, LedgerScreen.BRASS_DARK);
        c.hot().add(right - width - 3, c.top(), width + 4, 12, null, List.of(outcome));
    }

    private static void sound(SoundEvent event, float pitch) {
        var player = Minecraft.getInstance().player;
        if (world == null || player == null) return;
        BlockPos pos = fixed == null ? player.blockPosition() : fixed.at;
        world.playLocalSound(pos, event, SoundSource.BLOCKS, 0.6f, pitch, false);
    }

    private FrameProjection() {}

    static boolean active() { return diagram != null; }

    static boolean available() {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(ConstructionOrders.Request.TYPE)
                && connection.hasChannel(ConstructionOrders.Reply.TYPE);
    }

    static boolean waiting() { return pending != 0; }

    static boolean pinned(FrameGuide f) {
        return fixed != null && diagram != null && f.id().equals(diagram.frame.id())
                && (f == diagram.frame || ConstructionOrders.layout(f) == diagram.layout);
    }

    static void build(FrameDiagram plan) {
        if (waiting() || !available()) return;
        if (pinned(plan.frame)) {
            diagram = plan;
            last = null;
            Minecraft mc = Minecraft.getInstance();
            LedgerScreen.lastSpread = LedgerScreen.Spread.MULTIBLOCKS;
            mc.setScreen(null);
            dispatch(mc);
        } else {
            begin(plan);
            ordering = true;
        }
    }

    private static void dispatch(Minecraft mc) {
        if (!available() || world == null || world != mc.level || fixed == null || waiting()) return;
        pending = ++sequence;
        expires = net.minecraft.Util.getMillis() + 15000L;
        ConstructionOrders.onReply = FrameProjection::answer;
        BlockPos anchor = RetrofitPlans.is(diagram.frame.id())
                ? fixed.at.offset(RetrofitPlans.offset(diagram.frame,fixed.facing)) : fixed.at;
        PacketDistributor.sendToServer(new ConstructionOrders.Request(pending, diagram.frame.id(),
                GlobalPos.of(world.dimension(), anchor), fixed.facing, ConstructionOrders.layout(diagram.frame)));
        sound(SoundEvents.TRIPWIRE_CLICK_ON, 1.2f);
    }

    private static void answer(ConstructionOrders.Reply reply) {
        if (reply.ticket() != pending || !waiting()) return;
        if (reply.status() == ConstructionOrders.Status.WORKING) {
            expires = net.minecraft.Util.getMillis() + 15000L;
            lastFrame = diagram.frame.id();
            mark = "… " + reply.jobs();
            outcome = tr("frames.sending");
            return;
        }
        pending = 0;
        ordering = false;
        boolean accepted = reply.status() == ConstructionOrders.Status.QUEUED || reply.status() == ConstructionOrders.Status.NOTHING;
        String status = reply.status().name().toLowerCase(Locale.ROOT);
        if (reply.jobs() > 0 && reply.skipped() > 0) status = "partial";
        lastFrame = diagram.frame.id();
        outcome = tr("frames.order." + status, reply.jobs(), reply.skipped());
        mark = accepted ? (reply.skipped() > 0 ? "! " : "✓ ") + reply.jobs() : "!";
        sound(accepted ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.NOTE_BLOCK_BASEDRUM.value(), accepted ? 1.5f : .7f);
        if (accepted && diagram.fittings != null && !diagram.fittings.marks().isEmpty()) {
            last = null;  // Keep guiding the fittings after drones finish the body.
        } else if (accepted || reply.status() == ConstructionOrders.Status.STALE) clear();
    }

    static void begin(FrameDiagram plan) {
        Minecraft mc = Minecraft.getInstance();
        clear();
        world = mc.level;
        diagram = plan;
        matcher = LedgerClient.blueprints == null ? null : LedgerClient.blueprints.bind(plan.frame.id());
        LedgerScreen.lastSpread = LedgerScreen.Spread.MULTIBLOCKS;
        mc.setScreen(null);
    }

    static void clear() {
        diagram = null;
        matcher = null;
        world = null;
        last = fixed = null;
        gaps.clear(); fittings.clear();
        tick = shown = pending = 0;
        ordering = false;
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        clear();
        if (LedgerClient.blueprints != null) LedgerClient.blueprints.reset();
        MultiblocksPage.focus(null);
        lastFrame = null;
        outcome = null;
    }

    private static Site aim(Minecraft mc) {
        if (mc.player == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos p = hit.getBlockPos();
        if (RetrofitPlans.is(diagram.frame.id())) {
            if (!world.isLoaded(p)) return null;
            Direction facing = RetrofitPlans.facing(diagram.frame,world.getBlockState(p),hit.getDirection().getOpposite());
            return facing == null ? null : new Site(p.subtract(RetrofitPlans.offset(diagram.frame,facing)), facing);
        }
        if (!world.getBlockState(p).canBeReplaced()) p = p.relative(hit.getDirection());
        return new Site(p, mc.player.getDirection());
    }

    /** Use the bound journal key so placement never also uses an item, hits a block or opens a container. */
    static boolean confirm(Minecraft mc) {
        if (waiting()) return false;
        if (!active() || fixed != null || mc.player == null) return false;
        if (world == null || world != mc.level || mc.player.isShiftKeyDown()) {
            sound(SoundEvents.BOOK_PAGE_TURN, .7f);
            clear();
        } else if ((fixed = aim(mc)) != null) {
            last = null;
            if (ordering) dispatch(mc);
            else sound(SoundEvents.TRIPWIRE_CLICK_ON, 1.4f);
        } else sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), .65f);
        return true;
    }

    @SubscribeEvent
    static void update(ClientTickEvent.Post e) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || world == null || mc.level != world) { clear(); return; }
        if (waiting()) {
            if (net.minecraft.Util.getMillis() >= expires) {
                lastFrame = diagram.frame.id();
                outcome = tr("frames.timeout");
                mark = "!";
                sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), .7f);
                clear();
            }
            return;
        }
        if (mc.screen != null) return;
        tick++;
        Site site = fixed == null ? aim(mc) : fixed;
        if (site == null || !site.at.closerToCenterThan(mc.player.position(), 64 + diagram.frame.width() + diagram.frame.depth())) {
            last = null;
            gaps.clear(); fittings.clear();
            return;
        }
        if (site.equals(last) && tick % 5 != 0) return;
        last = site;
        gaps.clear(); fittings.clear();
        FrameGuide f = diagram.frame;
        if (RetrofitPlans.is(f.id())) {
            var anchor = site.at.offset(RetrofitPlans.offset(f,site.facing));
            if (!world.isLoaded(anchor) || RetrofitPlans.facing(f,world.getBlockState(anchor),site.facing) != site.facing) {
                if (fixed != null) { sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), .65f); clear(); }
                return;
            }
        }
        // Only inspect the nearby window of a large structure. Distant or unloaded cells never
        // count as finished. Rotate the player into the plan's axes using the shared placement transform.
        BlockPos origin = f.position(site.at, site.facing, 0, 0, 0);
        BlockPos relative = mc.player.blockPosition().subtract(origin);
        BlockPos dx = f.position(site.at, site.facing, 1, 0, 0).subtract(origin);
        BlockPos dz = f.position(site.at, site.facing, 0, 0, 1).subtract(origin);
        int px = relative.getX() * dx.getX() + relative.getZ() * dx.getZ();
        int pz = relative.getX() * dz.getX() + relative.getZ() * dz.getZ();
        int left = Math.max(0, px - 24), right = Math.min(f.width(), px + 25);
        int back = Math.max(0, pz - 24), front = Math.min(f.depth(), pz + 25);
        boolean completeView = left == 0 && back == 0 && right == f.width() && front == f.depth();
        Map<BlockState, BlockInfo> seen = new HashMap<>();
        for (int y = 0; y < f.height(); y++) {
            var rows = f.layers().get(y);
            for (int z = back; z < front; z++) for (int x = left; x < right; x++) {
                char key = rows.get(z).charAt(x);
                var tile = f.palette().get(key);
                if (tile == null) continue;
                BlockPos pos = f.position(site.at, site.facing, x, y, z);
                if (!world.isLoaded(pos)) { completeView = false; continue; }
                BlockState state = world.getBlockState(pos);
                if (matcher == null && FormedParts.isFormed(state)) {
                    var master = FormedParts.loadedMaster(world,pos).orElse(null);
                    if (master != null && FrameDrawings.original(f.id()).equals(master.definition()))
                        state = master.originalAt(pos.subtract(master.getBlockPos()));
                    else {
                        gaps.add(new Ghost(pos, key, true));
                        continue;
                    }
                }
                if (RetrofitPlans.oriented(f.id(),key,state,site.facing) && (matcher != null
                        ? matcher.matches(key,state,site.facing)
                        : BlockMatcher.anyMatches(tile.options(),seen.computeIfAbsent(state,MultiblockService::info)))) continue;
                boolean blocked = !state.isAir();
                if (blocked && state.hasBlockEntity() && LedgerClient.blueprints != null) {
                    BlockState order = LedgerClient.blueprints.order(world.getBlockEntity(pos));
                    if (order != null && RetrofitPlans.oriented(f.id(),key,order,site.facing)
                            && (matcher != null ? matcher.matches(key, order, site.facing)
                            : BlockMatcher.anyMatches(tile.options(), seen.computeIfAbsent(order, MultiblockService::info))))
                        blocked = false; // Keep the layer open until the drone actually finishes.
                }
                gaps.add(new Ghost(pos, key, blocked));
            }
            if (!gaps.isEmpty()) {
                if (fixed != null && shown != y + 1) {
                    if (shown != 0) sound(SoundEvents.AMETHYST_BLOCK_HIT, .8f + (float) y / f.height());
                    shown = y + 1;
                }
                return;
            }
        }
        if (diagram.fittings != null) for (var mark : diagram.fittings.marks()) {
            var p = mark.point();
            var pos = f.position(site.at,site.facing,p.x(),p.y(),p.z());
            var face = p.turn(site.facing);
            var outside = pos.relative(face);
            if (!world.hasChunkAt(pos) || !world.hasChunkAt(outside)) { completeView = false; continue; }
            var installed = world.getBlockEntity(pos) instanceof FormedPartBlockEntity part && part.fitted()
                    ? part.rack().role(face) : FrameSocket.Role.FRAME;
            if (installed == p.role()) continue;
            boolean blocked = installed != FrameSocket.Role.FRAME || !(world.getBlockState(pos).getBlock() instanceof MachineFrame)
                    || !MountBook.clear(world,pos,face);
            fittings.add(new Mount(pos,face,mark,blocked));
        }
        if (fixed != null && completeView && fittings.isEmpty()) {
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.8f);
            clear();
        }
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || waiting() || last == null || diagram == null) return;
        FrameGuide frame = diagram.frame;
        boolean outline = matcher != null && (frame.width() > 16 || frame.depth() > 16);
        if (!outline && gaps.isEmpty() && fittings.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world || mc.options.hideGui || mc.screen != null) return;
        var buffers = mc.renderBuffers().bufferSource();
        var pose = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        var lines = buffers.getBuffer(RenderType.lines());
        if (outline) {
            BlockPos start = frame.position(last.at, last.facing, 0, 0, 0);
            BlockPos end = frame.position(last.at, last.facing, frame.width() - 1, 0, frame.depth() - 1);
            LevelRenderer.renderLineBox(pose, lines, new AABB(start).minmax(new AABB(end)), .2f, .9f, 1f, .65f);
            LevelRenderer.renderLineBox(pose, lines, new AABB(last.at).inflate(.03), 1f, .85f, .25f, 1f);
        }
        for (Ghost gap : gaps) {
            AABB cube = new AABB(gap.pos);
            if (gap.blocked) {
                LevelRenderer.renderLineBox(pose, lines, cube.inflate(.01), 1f, .3f, .2f, 1f);
                LevelRenderer.renderLineBox(pose, lines, cube.inflate(.06), 1f, .3f, .2f, .8f);
            } else LevelRenderer.renderLineBox(pose, lines, cube.deflate(.03), .2f, .9f, 1f, .85f);
        }
        for (var fit : fittings) {
            var normal = Vec3.atLowerCornerOf(fit.face().getNormal());
            var center = Vec3.atCenterOf(fit.at()).add(normal.scale(.54));
            var panel = AABB.ofSize(center, fit.face().getAxis()==Direction.Axis.X ? .06 : .75,
                    .75,fit.face().getAxis()==Direction.Axis.Z ? .06 : .75);
            LevelRenderer.renderLineBox(pose, lines, panel,1f,fit.blocked() ? .25f : .85f,.18f,1f);
            if (fit.blocked()) LevelRenderer.renderLineBox(pose,lines,panel.inflate(.04),1f,.25f,.18f,1f);
        }
        buffers.endBatch(RenderType.lines());
        for (Ghost gap : gaps) {
            if (gap.blocked || !gap.pos.closerToCenterThan(cam, 10)) continue;
            var icon = diagram.tiles.get(gap.key).icon();
            if (icon.isEmpty()) continue;
            pose.pushPose();
            pose.translate(gap.pos.getX() + .5, gap.pos.getY() + .5, gap.pos.getZ() + .5);
            pose.mulPose(e.getCamera().rotation());
            pose.scale(.5f, .5f, .5f);
            mc.getItemRenderer().renderStatic(icon, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, pose, buffers, world, 0);
            pose.popPose();
        }
        for (var fit : fittings) {
            if (!fit.at().closerToCenterThan(cam,12)) continue;
            var normal = Vec3.atLowerCornerOf(fit.face().getNormal());
            var center = Vec3.atCenterOf(fit.at()).add(normal.scale(.63));
            pose.pushPose();
            pose.translate(center.x,center.y,center.z);
            pose.mulPose(e.getCamera().rotation());
            pose.scale(.42f,.42f,.42f);
            mc.getItemRenderer().renderStatic(fit.mark().stack(),ItemDisplayContext.FIXED,LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,pose,buffers,world,0);
            pose.popPose();
        }
        pose.popPose();
        buffers.endBatch();
    }
}
