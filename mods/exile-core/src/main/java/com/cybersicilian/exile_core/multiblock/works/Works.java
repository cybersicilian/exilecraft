package com.cybersicilian.exile_core.multiblock.works;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Works (#2553, docs/multiblock-look-and-panels.md § Works: one table for the base): every machine a character owns,
 * and their housemates' (docs/companies.md § The house), listed in the Ledger. A machine joins its owner's list when
 * they form it ({@link com.cybersicilian.exile_core.multiblock.form.FormService}) or place it, and when anyone opens the
 * panel of one nobody owns yet (machines from before the list). Each row is read from the machine's
 * {@link MachineHost}, the same data its panel shows. The page asks for the list while it is open ({@link Ask}); a
 * click on a row opens the machine's panel when it is within reach ({@link Act}); the beam that marks one far away is
 * the client's own.
 */
public final class Works {
    /** The most rows a list carries. */
    public static final int MAX_ROWS = 256;
    /** The Record minutes a row's rate is averaged over. */
    public static final int RATE_MINUTES = 5;
    /** {@link Act}'s one action: open the machine's panel. */
    public static final String OPEN = "open";

    private Works() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** Client to server: send me my Works. */
    public record Ask() implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(id("works_ask"));
        public static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.unit(new Ask());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the rows, unsorted; the page sorts and filters them. */
    public record Listing(List<WorksRow> rows) implements CustomPacketPayload {
        public static final Type<Listing> TYPE = new Type<>(id("works_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Listing> CODEC =
                WorksRow.CODEC.apply(ByteBufCodecs.<RegistryFriendlyByteBuf, WorksRow>list(MAX_ROWS)).map(Listing::new, Listing::rows);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: a click on a row ({@link #OPEN}). */
    public record Act(GlobalPos at, String action) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(id("works_act"));
        public static final StreamCodec<ByteBuf, Act> CODEC = StreamCodec.composite(
                GlobalPos.STREAM_CODEC, Act::at, ByteBufCodecs.stringUtf8(32), Act::action, Act::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<List<WorksRow>> onList = l -> {};

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) ToClient.send(p, new Listing(rows(p)));
                }))
                .playToServer(Act.TYPE, Act.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && msg.action().equals(OPEN)) open(p, msg.at());
                }))
                .playToClient(Listing.TYPE, Listing.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onList.accept(msg.rows()))));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.EntityPlaceEvent.class, Works::onPlace);
    }

    // ---- Joining the list ------------------------------------------------------------------------------------------

    /**
     * {@code player} formed or placed the machine at {@code pos} (any cell of a formed machine): it is theirs now. Does
     * nothing where no panel host stands.
     */
    public static void claim(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        BlockPos cell = FormedParts.master(level, pos).map(m -> m.controllerPos()).orElse(pos);
        Optional<MachineHost> host = MachinePanels.host(level, cell);
        if (host.isEmpty() || host.get() instanceof MachineHost.Monitor) return;
        WorksIndex.get(player.server).claim(GlobalPos.of(level.dimension(), host.get().controllerPos().immutable()), Characters.id(player));
    }

    /** {@code player} opened the panel of {@code host}: it joins their list when nobody owns it yet. */
    public static void adopt(ServerPlayer player, MachineHost host) {
        if (host instanceof MachineHost.Monitor) return;
        WorksIndex.get(player.server).adopt(GlobalPos.of(host.level().dimension(), host.controllerPos().immutable()), Characters.id(player));
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getLevel() instanceof ServerLevel level && level == p.serverLevel()) {
            claim(p, e.getPos());
        }
    }

    // ---- The list --------------------------------------------------------------------------------------------------

    /** Whether {@code viewer} sees a machine of {@code owner}'s: their own, or a housemate's. */
    private static boolean sees(ServerPlayer viewer, UUID me, UUID owner) { return owner.equals(me) || Fellows.housemate(viewer, owner); }

    /** Every machine {@code viewer} sees, read now where its chunk is loaded, else as last seen. Drops machines gone. */
    static List<WorksRow> rows(ServerPlayer viewer) {
        WorksIndex index = WorksIndex.get(viewer.server);
        UUID me = Characters.id(viewer);
        List<WorksRow> out = new ArrayList<>();
        for (Map.Entry<GlobalPos, UUID> e : index.all()) {
            if (out.size() >= MAX_ROWS) break;
            GlobalPos at = e.getKey();
            if (!sees(viewer, me, e.getValue())) continue;
            boolean mine = e.getValue().equals(me);
            ServerLevel level = viewer.server.getLevel(at.dimension());
            if (level == null) {
                index.drop(at);
                continue;
            }
            if (!level.isLoaded(at.pos())) {
                index.seen(at).ifPresent(s -> out.add(s.row(at, mine)));
                continue;
            }
            Optional<MachineHost> host = MachinePanels.host(level, at.pos());
            if (host.isEmpty()) {
                index.drop(at);
                continue;
            }
            WorksRow row = row(at, host.get(), mine);
            index.saw(at, row);
            out.add(row);
        }
        return out;
    }

    /** A machine's row, read from its panel host. */
    static WorksRow row(GlobalPos at, MachineHost h, boolean mine) {
        MachinePanel.State state = h.state();
        return new WorksRow(at, h.name(), state.kind(), state.why(), making(h), state.wanted().copy(), rate(h),
                MachinePanels.upgrades(h).found().size(), h.upgradeSpec().slots(), true, mine);
    }

    /** What it makes now: the Recipe band's first, else the Flow band's first output that holds something. */
    private static ItemStack making(MachineHost h) {
        for (ItemStack s : h.recipe().queue()) if (!s.isEmpty()) return s.copyWithCount(1);
        for (MachinePanel.Buffer b : h.flow().out()) if (!b.stack().isEmpty()) return b.stack().copyWithCount(1);
        return ItemStack.EMPTY;
    }

    /** Output per minute over the last {@link #RATE_MINUTES} minutes of its Record. */
    private static float rate(MachineHost h) {
        List<Integer> counts = MachineRecord.series(h);
        int n = Math.min(RATE_MINUTES, counts.size()), sum = 0;
        for (int i = counts.size() - n; i < counts.size(); i++) sum += counts.get(i);
        return n == 0 ? 0f : sum / (float) n;
    }

    // ---- Acts ------------------------------------------------------------------------------------------------------

    /** Opens the machine's panel when the player sees the machine and stands within the panel's reach of it. */
    private static void open(ServerPlayer p, GlobalPos at) {
        if (!p.level().dimension().equals(at.dimension())) return;
        if (p.distanceToSqr(Vec3.atCenterOf(at.pos())) > MachinePanels.REACH * MachinePanels.REACH) return;
        Optional<UUID> owner = WorksIndex.get(p.server).owner(at);
        if (owner.isEmpty() || !sees(p, Characters.id(p), owner.get())) return;
        MachinePanels.open(p, at.pos());
    }
}
