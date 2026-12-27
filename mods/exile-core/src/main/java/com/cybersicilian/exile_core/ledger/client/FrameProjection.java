package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;

import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** Private, non-interactive guide. Only the held plan's ordinary use can actually stamp construction ghosts. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class FrameProjection {
    private record Site(BlockPos at, Direction facing) {}
    private record Ghost(BlockPos pos, char key, boolean blocked) {}
    private static FrameDiagram diagram;
    private static ClientLevel world;
    private static Site fixed, last;
    private static final List<Ghost> gaps = new ArrayList<>();
    private static int tick, shown;

    private FrameProjection() {}

    static boolean active() { return diagram != null; }

    static void begin(FrameDiagram plan) {
        Minecraft mc = Minecraft.getInstance();
        clear();
        world = mc.level;
        diagram = plan;
        LedgerScreen.lastSpread = LedgerScreen.Spread.MULTIBLOCKS;
        mc.setScreen(null);
    }

    static void clear() {
        diagram = null;
        world = null;
        last = fixed = null;
        gaps.clear();
        tick = shown = 0;
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut e) { clear(); }

    private static Site aim(Minecraft mc) {
        if (mc.player == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos p = hit.getBlockPos();
        if (!world.getBlockState(p).canBeReplaced()) p = p.relative(hit.getDirection());
        return new Site(p, mc.player.getDirection());
    }

    /** Use the bound journal key so placement never also uses an item, hits a block or opens a container. */
    static boolean confirm(Minecraft mc) {
        if (!active() || fixed != null || mc.player == null) return false;
        if (world == null || world != mc.level || mc.player.isShiftKeyDown()) {
            clear();
            mc.player.displayClientMessage(tr("frames.cancelled"), true);
        } else if ((fixed = aim(mc)) != null) {
            last = null;
            mc.player.displayClientMessage(tr("frames.pinned", LedgerClient.OPEN.getTranslatedKeyMessage()), true);
        } else tick = 0;
        return true;
    }

    @SubscribeEvent
    static void update(ClientTickEvent.Post e) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || world == null || mc.level != world) { clear(); return; }
        if (mc.screen != null) return;
        if (fixed == null && tick % 30 == 0)
            mc.player.displayClientMessage(tr("frames.pin", LedgerClient.OPEN.getTranslatedKeyMessage()), true);
        tick++;
        Site site = fixed == null ? aim(mc) : fixed;
        if (site == null || !site.at.closerToCenterThan(mc.player.position(), 64)) {
            last = null;
            gaps.clear();
            return;
        }
        if (site.equals(last) && tick % 5 != 0) return;
        last = site;
        gaps.clear();
        FrameGuide f = diagram.frame;
        Map<BlockState, BlockInfo> seen = new HashMap<>();
        for (int y = 0; y < f.height(); y++) {
            var rows = f.layers().get(y);
            for (int z = 0; z < f.depth(); z++) for (int x = 0; x < f.width(); x++) {
                char key = rows.get(z).charAt(x);
                var tile = f.palette().get(key);
                if (tile == null) continue;
                BlockPos pos = f.position(site.at, site.facing, x, y, z);
                if (!world.isLoaded(pos)) { gaps.clear(); return; }
                BlockState state = world.getBlockState(pos);
                if (BlockMatcher.anyMatches(tile.options(), seen.computeIfAbsent(state, MultiblockService::info))) continue;
                gaps.add(new Ghost(pos, key, !state.isAir()));
            }
            if (!gaps.isEmpty()) {
                if (fixed != null && shown != y + 1) {
                    shown = y + 1;
                    mc.player.displayClientMessage(tr("frames.progress", shown, f.height(), LedgerClient.OPEN.getTranslatedKeyMessage()), true);
                }
                return;
            }
        }
        if (fixed != null) {
            mc.player.displayClientMessage(tr(f.formed() ? "frames.strike" : "frames.controller"), true);
            clear();
        }
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || gaps.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world || mc.options.hideGui || mc.screen != null) return;
        var buffers = mc.renderBuffers().bufferSource();
        var pose = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        var lines = buffers.getBuffer(RenderType.lines());
        for (Ghost gap : gaps) {
            AABB cube = new AABB(gap.pos);
            if (gap.blocked) {
                LevelRenderer.renderLineBox(pose, lines, cube.inflate(.01), 1f, .3f, .2f, 1f);
                LevelRenderer.renderLineBox(pose, lines, cube.inflate(.06), 1f, .3f, .2f, .8f);
            } else LevelRenderer.renderLineBox(pose, lines, cube.deflate(.03), .2f, .9f, 1f, .85f);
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
        pose.popPose();
        buffers.endBatch();
    }
}
