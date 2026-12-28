package com.cybersicilian.exile.compat.plan.client;

import com.cybersicilian.exile.compat.plan.Design;
import com.cybersicilian.exile.compat.plan.PlanBlueprints;
import com.cybersicilian.exile.compat.plan.PlanNetwork;
import com.cybersicilian.exile.compat.plan.PlanNetwork.Action;
import com.cybersicilian.exile.compat.plan.PlanNetwork.Result;
import com.cybersicilian.exile.compat.plan.Plans;
import com.cybersicilian.exile_core.ledger.client.LedgerBlueprints;
import com.cybersicilian.exile_core.ledger.client.LedgerClient;
import com.cybersicilian.exile_core.ledger.client.LedgerCtx;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.projectreddog.minetorio.blueprint.BlueprintCode;
import com.projectreddog.minetorio.blueprint.BlueprintInfo;
import com.projectreddog.minetorio.client.BlueprintPreview;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** One adapter for the journal, workbench and corner selection. Never assembles an inventory item. */
public final class PlanPreview implements LedgerBlueprints {
    private static final PlanPreview INSTANCE = new PlanPreview();
    private List<Design> designs = List.of();
    private List<FrameGuide> rows;
    private GlobalPos bench, corner;
    private boolean selecting;
    private Component status;
    private FrameGuide last;
    private ClientTooltipComponent image;

    private PlanPreview() {}

    public static void install() {
        LedgerClient.blueprints = INSTANCE;
        NeoForge.EVENT_BUS.addListener(INSTANCE::render);
    }

    static Component text(String key, Object... args) { return Component.translatable("exile_compat.draft." + key, args); }

    @Override public void reset() {
        designs = List.of();
        rows = null;
        bench = corner = null;
        selecting = false;
        status = null;
        last = null;
        image = null;
    }

    private void send(Action action, BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (level != null) PacketDistributor.sendToServer(new PlanNetwork.Request(action, GlobalPos.of(level.dimension(), pos),
                PlanNetwork.NONE, "", "", List.of()));
    }

    @Override public void refresh() {
        rows = null;
        send(Action.LIST, BlockPos.ZERO);
    }

    @Override public List<FrameGuide> designs() { return rows; }
    @Override public Component status() { return status; }
    @Override public boolean personal(ResourceLocation id) { return Design.personal(id); }

    private Design find(ResourceLocation id) {
        for (Design d : designs) if (d.id().equals(id)) return d;
        return null;
    }

    @Override public boolean matches(ResourceLocation id, char symbol, BlockState state, Direction facing) {
        Design d = find(id);
        if (d == null) return false;
        Rotation turn = switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        return d.state(symbol).rotate(turn).equals(Design.geometry(state));
    }

    public static void receive(PlanNetwork.Library response) {
        INSTANCE.accept(response);
    }

    private void accept(PlanNetwork.Library response) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        designs = response.designs();
        rows = designs.stream().map(Design::guide).toList();
        if (response.result() == Result.LIST) return;
        if (response.result() == Result.SAVED || response.result() == Result.REMOVED)
            last = null;
        selecting = false;
        corner = null;
        if (response.result() == Result.BENCH) {
            bench = response.site();
            status = null;
            LedgerClient.openBlueprint(null);
            return;
        }
        boolean ok = response.result() == Result.SAVED || response.result() == Result.REMOVED;
        status = text(response.result().name().toLowerCase(Locale.ROOT));
        mc.player.playSound(ok ? SoundEvents.BOOK_PAGE_TURN : SoundEvents.NOTE_BLOCK_BASEDRUM.value(), .75f, ok ? 1.25f : .6f);
        if (mc.screen instanceof DraftScreen editor && !ok) editor.error(status);
        else if (mc.screen == null || mc.screen instanceof DraftScreen)
            LedgerClient.openBlueprint(ok ? response.selected() : null);
    }

    @Override public boolean atBench() {
        Minecraft mc = Minecraft.getInstance();
        return bench != null && mc.level != null && mc.player != null && bench.dimension().equals(mc.level.dimension())
                && mc.player.canInteractWithBlock(bench.pos(), 0) && mc.level.getBlockState(bench.pos()).is(Plans.BENCH.get());
    }

    @Override public void draft(ResourceLocation id) {
        if (atBench()) Minecraft.getInstance().setScreen(new DraftScreen(bench, find(id)));
    }

    private CompoundTag page(FrameGuide frame) {
        return PlanBlueprints.blueprint(PlanBlueprints.layout(frame), find(frame.id()));
    }

    @Override public void export(FrameGuide frame, Component name) {
        var tag = page(frame);
        BlueprintInfo.set(tag, BlueprintInfo.cleanLabel(name.getString()), "", List.of());
        Minecraft.getInstance().keyboardHandler.setClipboard(BlueprintCode.of(tag));
        status = text("export");
    }

    @Override public boolean preview(LedgerCtx ctx, FrameGuide frame, int top, int bottom) {
        if (last != frame) {
            image = BlueprintPreview.of(page(frame)).map(ClientTooltipComponent::create).orElse(null);
            last = frame;
        }
        if (image == null) return false;
        int w = image.getWidth(ctx.font()), h = image.getHeight();
        float scale = Math.min(1f, Math.min((float) LedgerCtx.w() / Math.max(1, w), (float) (bottom - top) / Math.max(h, 1)));
        var pose = ctx.g().pose();
        pose.pushPose();
        pose.translate(ctx.rx() + (LedgerCtx.w() - w * scale) / 2, top + (bottom - top - h * scale) / 2, 200);
        pose.scale(scale, scale, 1);
        image.renderImage(ctx.font(), 0, 0, ctx.g());
        pose.popPose();
        return true;
    }

    @Override public void capture() {
        corner = null;
        selecting = true;
        status = null;
        Minecraft.getInstance().setScreen(null);
    }

    private static BlockPos target(Minecraft mc) {
        return mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    @Override public boolean confirm() {
        if (!selecting) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return false;
        var pos = target(mc);
        if (mc.player.isShiftKeyDown() || corner != null && corner.dimension() != mc.level.dimension()) {
            selecting = false;
            corner = null;
            mc.player.playSound(SoundEvents.BOOK_PAGE_TURN, .65f, .7f);
        } else if (pos == null || corner != null && !PlanNetwork.fits(corner.pos(), pos)) {
            mc.player.playSound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), .65f, .6f);
        } else if (corner == null) {
            corner = GlobalPos.of(mc.level.dimension(), pos);
            send(Action.FIRST, pos);
            mc.player.playSound(SoundEvents.TRIPWIRE_CLICK_ON, .65f, 1.4f);
        } else {
            selecting = false;
            corner = null;
            send(Action.SECOND, pos);
        }
        return true;
    }

    private void render(RenderLevelStageEvent event) {
        if (!selecting || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.level == null || mc.options.hideGui) return;
        BlockPos b = target(mc);
        BlockPos a = corner == null ? b : corner.pos();
        if (a == null || corner != null && corner.dimension() != mc.level.dimension()) return;
        if (b == null) b = a;
        var box = new AABB(a).minmax(new AABB(b)).inflate(.015);
        var buffers = mc.renderBuffers().bufferSource();
        var pose = event.getPoseStack();
        var cam = event.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        var lines = buffers.getBuffer(RenderType.lines());
        boolean fits = PlanNetwork.fits(a, b);
        LevelRenderer.renderLineBox(pose, lines, box, fits ? .2f : 1f, fits ? .9f : .2f, fits ? 1f : .2f, 1f);
        if (!fits) LevelRenderer.renderLineBox(pose, lines, box.inflate(.07), 1f, .2f, .2f, .8f);
        if (corner != null) LevelRenderer.renderLineBox(pose, lines, new AABB(a).deflate(.04), 1f, .8f, .2f, 1f);
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }
}
