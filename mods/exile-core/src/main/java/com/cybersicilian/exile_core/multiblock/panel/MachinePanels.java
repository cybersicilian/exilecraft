package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.CrewAccess;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.work.Workables;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Machine panels (#2552, docs/multiblock-look-and-panels.md § The machine panel): an empty-handed use on a formed
 * machine's control part ({@link com.cybersicilian.exile_core.multiblock.form.ControlPart}), or on a station's or room
 * hub's plate (#2556), opens one Dusk panel kit, filled from its {@link MachineHost}, and keeps it current while the
 * player stays in reach. Clicks come back as {@link Act}s: settings, the why-mark's ghost, the upgrade ghosts and the
 * crew are the kit's own; anything else goes to the host ({@link MachineHost#act}).
 */
public final class MachinePanels {
    /** How far from the controller a player may stand and keep the panel. */
    public static final double REACH = 8;
    static final int REFRESH_TICKS = 10;
    static final int MAX_GHOSTS = 8;
    public static final String CLOSE = "close", SETTING = "setting", WHY = "why", GHOST = "ghost";
    /** A click on a row of the Jobs band (#2669): ghosts the station the job stands at, with what it makes. */
    public static final String JOB = "job";
    /**
     * The Flow and Recipe bands' acts, which go to the machine's {@link MachinePanelSource#act} (#2582). Flow: {@code arg}
     * is {@link #IN} or {@link #OUT}, {@code value} the buffer's index; {@link #TAKE} takes its stack to the player,
     * {@link #PUT} puts the player's main-hand stack in, {@link #LOCK} locks or frees the slot. Recipe: {@code value} is
     * the queue index; {@link #PICK} makes it the current recipe, {@link #RECIPE_LOCK} holds or frees the current one,
     * {@link #RAISE} moves it one place earlier.
     */
    public static final String TAKE = "take", PUT = "put", LOCK = "lock", PICK = "pick", RECIPE_LOCK = "recipe_lock", RAISE = "raise";
    public static final String IN = "in", OUT = "out";
    /**
     * The Crew band's acts, the kit's own (#2583): {@code arg} is the hand's UUID. {@link #CREW_ON} puts a free hand to
     * work at the machine's {@link #workCell}, {@link #CREW_OFF} takes one off it, through {@link CrewAccess}.
     */
    public static final String CREW_ON = "crew_on", CREW_OFF = "crew_off";

    /** Server to client: the panel, opening it or refreshing the one open. */
    record Show(PanelBands bands, boolean opens) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "machine_panel"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> CODEC = StreamCodec.of(
                (b, msg) -> {
                    b.writeBoolean(msg.opens);
                    b.writeVarInt(msg.bands.mask());
                    for (var field : msg.bands.fields()) if (field != null) b.writeByteArray(field);
                }, b -> {
                    boolean opens = b.readBoolean();
                    int mask = b.readVarInt();
                    if ((mask & ~PanelBands.ALL) != 0 || (opens && mask != PanelBands.ALL))
                        throw new IllegalArgumentException("invalid panel fields");
                    var fields = new byte[PanelBands.COUNT][];
                    for (int i = 0; i < fields.length; i++) if ((mask & (1 << i)) != 0) {
                        fields[i] = b.readByteArray(Math.min(b.readableBytes(), 1 << 20));
                    }
                    return new Show(new PanelBands(fields), opens);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: a click in the panel of the machine at {@code at}. */
    public record Act(BlockPos at, String action, String arg, int value) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "machine_panel_act"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Act::at, ByteBufCodecs.stringUtf8(64), Act::action, ByteBufCodecs.stringUtf8(256), Act::arg,
                ByteBufCodecs.VAR_INT, Act::value, Act::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<MachinePanel> onShow = p -> {};

    // Client thread. Every open replaces the entire baseline before any ordered refreshes.
    private static PanelBands received;

    private static final class Watch {
        final GlobalPos at;
        PanelBands sent;

        Watch(GlobalPos at) { this.at = at; }

        void send(ServerPlayer viewer, Common common, boolean opens) {
            PanelBands current = common.forViewer(viewer);
            PanelBands changes = current.since(sent);
            if (changes.mask() != 0 && ToClient.send(viewer, new Show(changes, opens))) sent = current;
        }
    }

    /** Who has which machine's panel open. */
    private static final Map<UUID, Watch> WATCHING = new ConcurrentHashMap<>();
    /** Finders for hosts whose block entities can't implement {@link MachineHost.Hosted} (#2588). */
    private static final List<MachineHost.Resolver> RESOLVERS = new CopyOnWriteArrayList<>();

    private MachinePanels() {}

    public static void init(IEventBus modBus) {
        BlockEntityHost.register(modBus);
        com.cybersicilian.exile_core.multiblock.works.Works.init(modBus);   // the Ledger's Works page (#2553)
        modBus.addListener((RegisterPayloadHandlersEvent e) -> {
            var r = e.registrar("1");
            e.registrar("2").playToClient(Show.TYPE, Show.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                received = msg.bands.applyTo(received);
                onShow.accept(MachinePanelCodec.decode(ctx.player().registryAccess(), received, msg.opens));
            }));
            r.playToServer(Act.TYPE, Act.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer player) act(player, msg);
            }));
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (!WATCHING.isEmpty() && e.getServer().getTickCount() % REFRESH_TICKS == 0) refresh(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> WATCHING.remove(e.getEntity().getUUID()));
    }

    /** Adds a finder for hosts another mod's block entities can't name themselves (IE's kept machines, #2588). */
    public static void addHost(MachineHost.Resolver resolver) { RESOLVERS.add(resolver); }

    /**
     * The panel host at a cell, if one stands there now: a formed machine's master, a block entity that is
     * {@link MachineHost.Hosted}, else the first {@link #addHost} finder that answers.
     */
    public static Optional<MachineHost> host(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return Optional.empty();
        var be = level.getBlockEntity(pos);
        if (be instanceof FormedMasterBlockEntity m)
            return m.definition().equals(FormedMasterBlockEntity.UNFORMED) ? Optional.empty() : Optional.<MachineHost>of(new FormedHost(m));
        if (be instanceof MachineHost.Hosted h) return h.machineHost();
        for (MachineHost.Resolver r : RESOLVERS) {
            Optional<MachineHost> found = r.at(level, pos);
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }

    /** The panel source of a formed machine: its behaviour, when that implements one. */
    public static Optional<MachinePanelSource> source(FormedMachine machine) {
        return FormBehaviours.of(machine.definition()).filter(MachinePanelSource.class::isInstance).map(MachinePanelSource.class::cast);
    }

    /**
     * A use on a formed cell, before the behaviour sees it: an empty main hand on the control part's plate opens the
     * panel (on the server) and takes the use. Both sides read the plate from the machine's synced data.
     */
    public static boolean opens(FormedMasterBlockEntity master, BlockPos pos, Player player, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || !stack.isEmpty()) return false;
        Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
        if (plate.isEmpty() || !pos.subtract(master.controllerPos()).equals(plate.get().control())) return false;
        if (player instanceof ServerPlayer sp) open(sp, master);
        return true;
    }

    /** Opens a formed machine's panel for {@code player} and keeps it current. */
    public static void open(ServerPlayer player, FormedMasterBlockEntity master) { open(player, new FormedHost(master)); }

    /** Opens the panel of the host at {@code pos}, if one stands there; true when it opened. */
    public static boolean open(ServerPlayer player, BlockPos pos) {
        Optional<MachineHost> found = host(player.serverLevel(), pos);
        found.ifPresent(h -> open(player, h));
        return found.isPresent();
    }

    /** Opens a host's panel for {@code player} and keeps it current. */
    public static void open(ServerPlayer player, MachineHost host) {
        Watch watch = new Watch(GlobalPos.of(player.level().dimension(), host.controllerPos().immutable()));
        WATCHING.put(player.getUUID(), watch);
        com.cybersicilian.exile_core.multiblock.works.Works.adopt(player, host);   // a machine from before Works joins its first user's
        host.refreshPlate();
        watch.send(player, common(host), true);
    }

    private static void refresh(MinecraftServer server) {
        Map<GlobalPos, Common> panels = new java.util.HashMap<>();
        for (Iterator<Map.Entry<UUID, Watch>> it = WATCHING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Watch> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            Optional<MachineHost> master = player == null ? Optional.empty() : watched(player, e.getValue().at);
            if (master.isEmpty()) {
                it.remove();
                continue;
            }
            Watch watch = e.getValue();
            watch.send(player, panels.computeIfAbsent(watch.at, ignored -> common(master.get())), false);
        }
    }

    /** The host at {@code at}, if it still stands (formed, placed) in the player's level and within reach. */
    private static Optional<MachineHost> watched(ServerPlayer player, GlobalPos at) {
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(at.dimension())) return Optional.empty();
        if (player.distanceToSqr(Vec3.atCenterOf(at.pos())) > REACH * REACH) return Optional.empty();
        return host(level, at.pos());
    }

    private static void act(ServerPlayer player, Act msg) {
        Watch watch = WATCHING.get(player.getUUID());
        if (watch == null || !watch.at.pos().equals(msg.at())) return;
        GlobalPos at = watch.at;
        if (msg.action().equals(CLOSE)) {
            WATCHING.remove(player.getUUID());
            return;
        }
        Optional<MachineHost> found = watched(player, at);
        if (found.isEmpty()) return;
        MachineHost host = found.get();
        switch (msg.action()) {
            case SETTING -> host.settings().stream().filter(d -> d.id().equals(msg.arg())).findFirst()
                    .ifPresent(def -> MachineSettings.set(host, def, msg.value()));
            case WHY -> {
                MachinePanel.State s = host.state();
                if (s.at() != null) Cue.want(player, s.at(), s.wanted().isEmpty() ? new ItemStack[0] : new ItemStack[] {s.wanted()});
            }
            case JOB -> {
                List<MachinePanel.Job> jobs = host.jobs();
                int i = msg.value();
                if (i >= 0 && i < jobs.size() && jobs.get(i).at() != null)
                    Cue.want(player, jobs.get(i).at(), jobs.get(i).product().isEmpty() ? new ItemStack[0] : new ItemStack[] {jobs.get(i).product()});
            }
            case GHOST -> {
                if (host instanceof FormedHost formed)
                    com.cybersicilian.exile_core.multiblock.form.Fittings.preview(formed.machine(), player);
                List<UpgradeSearch.Pos> open = upgrades(host).open();
                int shown = 0;
                for (UpgradeSearch.Pos p : open) {
                    var pos = new BlockPos(p.x(), p.y(), p.z());
                    if (!host.level().isLoaded(pos) || !host.level().getBlockState(pos).canBeReplaced()) continue;
                    Cue.want(player, pos, new ItemStack[0]);
                    if (++shown >= MAX_GHOSTS) break;
                }
            }
            case CREW_ON, CREW_OFF -> host.workCell().ifPresent(cell -> hand(msg.arg()).ifPresent(who -> {
                if (msg.action().equals(CREW_ON)) CrewAccess.get().assign(player, cell, who);
                else CrewAccess.get().release(player, cell, who);
            }));
            default -> host.act(player, msg.action(), msg.arg(), msg.value());
        }
        host.refreshPlate();
        watch.send(player, common(host), false);
    }

    /** One refresh only. No viewer or list of available crew enters the shared host snapshot. */
    private record Common(PanelBands bands, Optional<BlockPos> cell) {
        PanelBands forViewer(ServerPlayer viewer) {
            if (cell.isEmpty()) return bands;
            var hands = CrewAccess.get().hands(viewer, cell.get());
            return hands.isEmpty() ? bands : bands.withCrew(MachinePanelCodec.crew(viewer.registryAccess(), hands));
        }
    }

    private static Common common(MachineHost h) {
        Optional<BlockPos> cell = h.workCell();
        var panel = new MachinePanel(h.controllerPos(), h.name(), h.era(), h.state(), h.gauges(), h.flow(), h.recipe(),
                MachineSettings.shown(h, h.settings()), upgradeBand(h), List.of(),
                cell.isPresent() && CrewAccess.any(), MachineRecord.series(h), h.jobs(), false);
        return new Common(MachinePanelCodec.encode(h.level().registryAccess(), panel), cell);
    }

    /** The cell a machine's crew works (#2583): its source's {@link MachinePanelSource#workCell}, else its kept station. */
    public static Optional<BlockPos> workCell(FormedMachine machine) {
        Optional<MachinePanelSource> source = source(machine);
        return source.isPresent() ? source.get().workCell(machine) : keptStation(machine);
    }

    /** The first kept cell with a {@link com.cybersicilian.exile_core.work.Workable} station on it (a kiln's hatch). */
    public static Optional<BlockPos> keptStation(FormedMachine machine) {
        for (FormLayout.PartCell c : machine.layout().kept()) {
            BlockPos p = machine.worldPos(c);
            if (Workables.is(machine.level(), p)) return Optional.of(p);
        }
        return Optional.empty();
    }

    private static Optional<UUID> hand(String arg) {
        try {
            return Optional.of(UUID.fromString(arg));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** Hands a stack taken from a machine to the player: into the inventory, or at their feet when it is full. */
    public static void give(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) player.drop(stack, false);
    }

    /** A machine's name: {@code <ns>.multiblock.<path>}. */
    public static Component name(FormedMachine machine) {
        return Component.translatable(machine.definition().getNamespace() + ".multiblock." + machine.definition().getPath());
    }

    /** Every cell the machine covers, replaced or kept, in world positions: where its upgrades stand against it. */
    public static List<BlockPos> footprint(FormedMachine machine) {
        FormLayout layout = machine.layout();
        List<BlockPos> out = new ArrayList<>(layout.cells().size() + layout.kept().size());
        for (FormLayout.PartCell c : layout.cells()) out.add(machine.worldPos(c));
        for (FormLayout.PartCell c : layout.kept()) out.add(machine.worldPos(c));
        return out;
    }

    /** The upgrades on a formed machine, by its definition's {@code "upgrades"} block (slots and act). */
    public static UpgradeSearch.Result upgrades(FormedMachine machine) { return upgrades(new FormedHost(machine)); }

    /** The upgrades standing against a host's footprint, by its {@link MachineHost#upgradeSpec}. */
    public static UpgradeSearch.Result upgrades(MachineHost host) {
        MultiblockDefinition.UpgradeSpec spec = host.upgradeSpec();
        if (spec.slots() == 0 || !(host.level() instanceof ServerLevel level)) return UpgradeSearch.Result.NONE;
        if (host instanceof FormedHost formed) {
            var profile = com.cybersicilian.exile_core.multiblock.form.Fittings.of(formed.machine());
            var external = MachineUpgrades.read(level, host.footprint(), spec.slots(), spec.act(), profile::accepts);
            return com.cybersicilian.exile_core.multiblock.form.FrameComponent.apply(formed.machine(), external);
        }
        return MachineUpgrades.read(level, host.footprint(), spec.slots(), spec.act());
    }

    static MultiblockDefinition.UpgradeSpec spec(FormedMachine machine) {
        return MultiblockTable.INSTANCE.get(machine.definition()).map(MultiblockDefinition::upgrades)
                .orElse(MultiblockDefinition.UpgradeSpec.DEFAULT);
    }

    private static MachinePanel.Upgrades upgradeBand(MachineHost machine) {
        MultiblockDefinition.UpgradeSpec spec = machine.upgradeSpec();
        if (spec.slots() == 0) return MachinePanel.Upgrades.NONE;
        UpgradeSearch.Result r = upgrades(machine);
        List<MachinePanel.Fitted> fitted = new ArrayList<>(r.found().size());
        for (UpgradeSearch.Found f : r.found()) {
            BlockPos p = new BlockPos(f.pos().x(), f.pos().y(), f.pos().z());
            String kind = f.upgrade().kind();
            fitted.add(new MachinePanel.Fitted(new ItemStack(machine.level().getBlockState(p).getBlock()), figure(f.upgrade().effect()),
                    Component.translatableWithFallback("exile_core.machine.upgrade." + kind, kind)));
        }
        // the grade the search used (#2602): the machine's act lifted by its cores' acts, not their reach
        int grade = machine.level() instanceof ServerLevel level ? MachineUpgrades.grade(level, machine.footprint(), spec.act()) : spec.act();
        return new MachinePanel.Upgrades(fitted, r.open().size(), spec.slots(), grade);
    }

    /** An upgrade's leading figure, signed, as a percentage ("+50%"), or chambers as "+1"; "" for an extender. */
    static String figure(UpgradeEffect e) {
        if (e.speed() != 0) return percent(e.speed());
        if (e.efficiency() != 0) return percent(e.efficiency());
        if (e.capacity() != 0) return percent(e.capacity());
        if (e.chambers() != 0) return "+" + e.chambers();
        if (e.yield() != 0) return percent(e.yield());
        return "";
    }

    private static String percent(double share) {
        long p = Math.round(share * 100);
        return (p > 0 ? "+" : "") + p + "%";
    }
}
