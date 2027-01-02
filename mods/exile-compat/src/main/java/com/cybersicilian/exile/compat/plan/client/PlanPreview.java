package com.cybersicilian.exile.compat.plan.client;

import com.cybersicilian.exile.compat.plan.BlueprintRecipients;
import com.cybersicilian.exile.compat.plan.BlueprintSharing;
import com.mojang.authlib.GameProfile;
import com.cybersicilian.exile.compat.plan.Design;
import com.cybersicilian.exile.compat.plan.DesignTransfer;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders;
import java.util.ArrayList;
import java.util.Map;
import com.cybersicilian.exile.compat.plan.PlanBlueprints;
import com.cybersicilian.exile.compat.plan.PlanNetwork;
import com.cybersicilian.exile.compat.plan.PlanNetwork.Action;
import com.cybersicilian.exile.compat.plan.PlanNetwork.Result;
import com.cybersicilian.exile.compat.plan.Plans;
import com.cybersicilian.exile_core.ledger.client.LedgerBlueprints;
import com.cybersicilian.exile_core.ledger.client.LedgerClient;
import com.cybersicilian.exile_core.multiblock.BlueprintLabel;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.projectreddog.minetorio.blueprint.BlueprintCode;
import com.projectreddog.minetorio.blueprint.BlueprintInfo;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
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
    private final List<GameProfile> offline = new ArrayList<>();
    private final List<Offer> offers = new ArrayList<>();
    private final List<FrameGuide> incoming = new ArrayList<>();
    private final DesignTransfer.Inbox download = new DesignTransfer.Inbox();
    private ResourceLocation requested;
    private Design current;
    private FrameGuide loaded;
    private List<FrameGuide> rows;
    private GlobalPos bench, corner;
    private boolean selecting, copying;
    private Component status;
    private final Map<ResourceLocation, BlueprintLabel> labels = new java.util.HashMap<>();

    private PlanPreview() {}

    public static void install() {
        LedgerClient.blueprints = INSTANCE;
        NeoForge.EVENT_BUS.addListener(INSTANCE::render);
    }

    static Component text(String key, Object... args) { return Component.translatable("exile_compat.draft." + key, args); }

    @Override public void reset() {
        offline.clear();
        offers.clear();
        incoming.clear();
        download.clear();
        requested = null;
        current = null;
        loaded = null;
        rows = null;
        bench = corner = null;
        selecting = false;
        copying = false;
        status = null;
        labels.clear();
    }

    private void send(Action action, BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (level != null) PacketDistributor.sendToServer(new PlanNetwork.Request(action, GlobalPos.of(level.dimension(), pos),
                PlanNetwork.NONE));
    }

    @Override public void refresh() {
        rows = null;
        requested = null;
        incoming.clear();
        offers.clear();
        labels.clear();
        send(Action.LIST, BlockPos.ZERO);
    }

    @Override public List<FrameGuide> designs() { return rows; }
    @Override public Component status() { return status; }
    @Override public boolean personal(ResourceLocation id) { return Design.personal(id); }

    @Override public FrameGuide resolve(ResourceLocation id) {
        if (current != null && current.id().equals(id)) {
            requested = null;
            return loaded;
        }
        var level = Minecraft.getInstance().level;
        if (!id.equals(requested) && level != null) {
            requested = id;
            PacketDistributor.sendToServer(new PlanNetwork.Request(Action.OPEN, GlobalPos.of(level.dimension(), BlockPos.ZERO), id));
        }
        return null;
    }

    public static void receive(DesignTransfer part) {
        if (part.mode() != DesignTransfer.Mode.OPEN || !part.id().equals(INSTANCE.requested)) return;
        Design d = INSTANCE.download.accept(part);
        if (!part.last()) return;
        if (d == null) {
            INSTANCE.status = text("invalid");
            return;
        }
        INSTANCE.current = d;
        INSTANCE.loaded = d.guide();
        INSTANCE.requested = null;
    }

    @Override public Matcher bind(ResourceLocation id) {
        Design design = current;
        if (design == null || !design.id().equals(id)) return null;
        // Pinned projections keep their own immutable revision when the player browses another design.
        return (symbol, state, facing) -> matches(design, symbol, state, facing);
    }

    private static boolean matches(Design d, char symbol, BlockState state, Direction facing) {
        Rotation turn = switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        var target = d.state(symbol).rotate(turn);
        return target == state || state.is(target.getBlock()) && target.equals(Design.geometry(state));
    }

    public static void receive(PlanNetwork.Library response) {
        INSTANCE.accept(response);
    }

    private void accept(PlanNetwork.Library response) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (response.result() == Result.LIST) {
            if (response.start() == 0) incoming.clear();
            if (response.start() != incoming.size()) return;
            for (var entry : response.rows()) incoming.add(new FrameGuide(entry.id(), entry.name(),
                    ConstructionOrders.firstAct(), false, false, List.of(), Map.of()));
            if (response.last()) rows = List.copyOf(incoming);
            return;
        }
        if (response.result() == Result.COPYING) {
            copying = true;
            status = text("copying");
            mc.player.playSound(SoundEvents.TRIPWIRE_CLICK_ON, .7f, 1.2f);
            return;
        }
        if (response.result() == Result.CHANGED && response.selected().equals(requested)) {
            requested = null;
            refresh();
        }
        selecting = false;
        corner = null;
        if (response.result() == Result.BENCH) {
            bench = response.site();
            status = null;
            LedgerClient.openBlueprint(null);
            return;
        }
        boolean ok = response.result() == Result.SAVED || response.result() == Result.PARTIAL || response.result() == Result.REMOVED;
        if (ok || response.result() == Result.RANGE || response.result() == Result.INVALID || response.result() == Result.TOO_LARGE || response.result() == Result.LOCKED) copying = false;
        status = text(response.result().name().toLowerCase(Locale.ROOT), response.start());
        mc.player.playSound(ok ? SoundEvents.BOOK_PAGE_TURN : SoundEvents.NOTE_BLOCK_BASEDRUM.value(), .75f, ok ? 1.25f : .6f);
        if (ok && (mc.screen == null || mc.screen instanceof DraftScreen
                || mc.screen instanceof com.cybersicilian.exile_core.ledger.client.LedgerScreen))
            LedgerClient.openBlueprint(response.selected());
        else if (mc.screen instanceof DraftScreen editor && !ok) editor.error(status);
        else if (mc.screen == null) LedgerClient.openBlueprint(null);
    }

    @Override public boolean atBench() {
        Minecraft mc = Minecraft.getInstance();
        return bench != null && mc.level != null && mc.player != null && bench.dimension().equals(mc.level.dimension())
                && mc.player.canInteractWithBlock(bench.pos(), 0) && mc.level.getBlockState(bench.pos()).is(Plans.BENCH.get());
    }

    @Override public void draft(ResourceLocation id) {
        if (atBench() && (id == null || current != null && current.id().equals(id)))
            Minecraft.getInstance().setScreen(new DraftScreen(bench, id == null ? null : current));
    }

    private CompoundTag page(FrameGuide frame) {
        if (personal(frame.id()) && current != null && current.id().equals(frame.id())) return current.page();
        return PlanBlueprints.blueprint(PlanBlueprints.layout(frame));
    }

    @Override public void export(FrameGuide frame, Component name) {
        if (com.cybersicilian.exile_core.multiblock.form.RetrofitPlans.is(frame.id())) return;
        var tag = page(frame);
        BlueprintInfo.set(tag, BlueprintInfo.cleanLabel(name.getString()), "", List.of());
        String code = BlueprintCode.of(tag);
        if (code.isEmpty() || code.length() > BlueprintCode.MOST_CHARS) { status = text("invalid"); return; }
        Minecraft.getInstance().keyboardHandler.setClipboard(code);
        status = text("export");
    }

    @Override public boolean canShare() {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(BlueprintSharing.Request.TYPE)
                && connection.hasChannel(BlueprintSharing.Notice.TYPE);
    }

    @Override public void requestRecipients() {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.getConnection() != null && mc.getConnection().hasChannel(BlueprintRecipients.Batch.TYPE))
            PacketDistributor.sendToServer(new BlueprintSharing.Request(BlueprintSharing.Action.DIRECTORY,
                    mc.player.getUUID(), PlanNetwork.NONE));
    }

    public static void receive(BlueprintRecipients.Batch batch) {
        if (batch.first()) INSTANCE.offline.clear();
        INSTANCE.offline.addAll(batch.players());
    }

    @Override public List<GameProfile> offlineRecipients() { return offline; }

    @Override public List<Offer> offers() { return offers; }

    @Override public void share(ResourceLocation design, UUID recipient) {
        if (canShare()) PacketDistributor.sendToServer(new BlueprintSharing.Request(BlueprintSharing.Action.OFFER, recipient, design));
    }

    @Override public void answer(UUID token, boolean accept) {
        if (!canShare() || !offers.removeIf(o -> o.token().equals(token))) return;
        var action = accept ? BlueprintSharing.Action.ACCEPT : BlueprintSharing.Action.DECLINE;
        PacketDistributor.sendToServer(new BlueprintSharing.Request(action, token, PlanNetwork.NONE));
    }

    public static void receive(BlueprintSharing.Notice n) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        var result = n.result();
        if (result == BlueprintSharing.Result.RECEIVED || result == BlueprintSharing.Result.PENDING) {
            if (mc.getPlayerSocialManager().shouldHideMessageFrom(n.sender())
                    || INSTANCE.offers.stream().anyMatch(o -> o.token().equals(n.token()))) return;
            INSTANCE.offers.add(new Offer(n.token(), n.sender(), n.player(), n.design(), n.name()));
            if (result == BlueprintSharing.Result.RECEIVED) mc.player.playSound(SoundEvents.BOOK_PAGE_TURN, .65f, 1.35f);
            return;
        }
        INSTANCE.status = Component.translatable("exile_core.ledger.frames.share." + result.name().toLowerCase(Locale.ROOT),
                n.player(), n.name());
        boolean open = result == BlueprintSharing.Result.SAVED || result == BlueprintSharing.Result.OPEN;
        if (open || result == BlueprintSharing.Result.GONE || result == BlueprintSharing.Result.DECLINED)
            INSTANCE.offers.removeIf(o -> o.token().equals(n.token()));
        if (open && mc.screen instanceof com.cybersicilian.exile_core.ledger.client.LedgerScreen journal && journal.viewingBlueprints())
            LedgerClient.openBlueprint(n.design());
    }

    @Override public BlockState order(net.minecraft.world.level.block.entity.BlockEntity entity) {
        return entity instanceof com.projectreddog.minetorio.blueprint.GhostBlockEntity ghost ? ghost.target() : null;
    }

    @Override public boolean automatic(BlockState state) {
        return Design.automatic(state);
    }

    @Override public boolean schematics() {
        return net.neoforged.fml.ModList.get().isLoaded("create");
    }

    @Override public void readSheet() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !schematics()) return;
        try {
            var design = JournalSheets.read(mc.player.getMainHandItem(), mc.player.getGameProfile().getName());
            DesignTransfer.upload(DesignTransfer.Mode.IMPORT, GlobalPos.of(mc.level.dimension(), BlockPos.ZERO),
                    PlanNetwork.NONE, design, part -> PacketDistributor.sendToServer(part));
            status = text("importing");
        } catch (java.io.IOException | RuntimeException invalid) {
            status = Component.translatable("exile_core.ledger.frames.bad_sheet");
        }
    }

    @Override public void writeSheet(FrameGuide frame) {
        if (com.cybersicilian.exile_core.multiblock.form.RetrofitPlans.is(frame.id())) return;
        if (!schematics() || !frame.complete()) return;
        try {
            String file = JournalSheets.write(frame, key -> state(frame.id(), key));
            status = Component.translatable("exile_core.ledger.frames.sheet_saved", file);
        } catch (java.io.IOException | RuntimeException invalid) {
            status = Component.translatable("exile_core.ledger.frames.no_sheet");
        }
    }

    @Override public void paste() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        String code = mc.keyboardHandler.getClipboard().strip();
        status = text("bad_code");
        if (code.length() > BlueprintCode.MOST_CHARS || !code.startsWith(BlueprintCode.PREFIX)) return;
        try {
            var decoded = BlueprintCode.read(code, net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup());
            if (decoded == null || decoded.isBook() || decoded.blueprint() == null || !decoded.leftOut().isEmpty()) return;
            var design = Design.fromPage(decoded.blueprint());
            if (design == null) return;
            DesignTransfer.upload(DesignTransfer.Mode.IMPORT, GlobalPos.of(mc.level.dimension(), BlockPos.ZERO),
                    PlanNetwork.NONE, design, part -> PacketDistributor.sendToServer(part));
            status = text("importing");
        } catch (RuntimeException invalid) {
            status = text("bad_code");
        }
    }

    @Override public BlockState state(ResourceLocation id, char symbol) {
        return current != null && current.id().equals(id) ? current.state(symbol) : null;
    }

    @Override public boolean canFile() {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(PlanNetwork.Labels.TYPE);
    }

    @Override public BlueprintLabel label(ResourceLocation id) {
        return labels.getOrDefault(id, BlueprintLabel.DEFAULT);
    }

    @Override public void file(ResourceLocation id, BlueprintLabel label) {
        if (!canFile() || !personal(id)) return;
        labels.put(id, label);
        PacketDistributor.sendToServer(new PlanNetwork.Labels(List.of(new PlanNetwork.Label(id, label))));
    }

    public static void receive(PlanNetwork.Labels msg) {
        if (msg.rows().isEmpty()) {
            INSTANCE.status = text("changed");
            INSTANCE.refresh();
        } else for (var row : msg.rows()) INSTANCE.labels.put(row.id(), row.value());
    }

    @Override public void capture() {
        if (copying) { status = text("busy"); return; }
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
