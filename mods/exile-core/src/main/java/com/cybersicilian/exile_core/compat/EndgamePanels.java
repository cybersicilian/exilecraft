package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Exile machine panels and plates for Draconic Evolution's and Re:Avaritia's machines (#3292,
 * docs/multiblock-look-and-panels.md § Part 2, design-calls-endgame-1211.md § 5): the fusion core, the Energy Core, the
 * reactor, the Neutronium Compressor and the neutron collectors. Each is a {@link BlockEntityHost} over the mod's own
 * block entity, found by a {@link MachinePanels#addHost} finder registered only when its mod is loaded, and read through
 * {@link EndgameMachines}' reflection, so Exile Core needs neither mod to compile. An empty hand on the plate opens the
 * panel (the plate's own use, {@code BlockPlates#onUse}); the rest of the block keeps its hand path
 * ({@link EndgameMachines}). The mods' screens stay a sneak-use away for what no band shows (injector modes, the core's
 * colours, side config, the reactor's console). Plates are read again from the machines' tick hooks
 * ({@link #tick}) and on every use.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class EndgamePanels {
    static final String KEY = "exile_core.endgame.panel.";
    static final String DE = "com.brandon3055.draconicevolution.blocks.";
    static final String AV = "committee.nova.mods.avaritia.common.tile.";

    private EndgamePanels() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        boolean de = ModList.get().isLoaded("draconicevolution"), av = ModList.get().isLoaded("avaritia");
        if (!de && !av) return;
        e.enqueueWork(() -> MachinePanels.addHost(EndgamePanels::at));
    }

    /** The {@link MachinePanels#addHost} finder: one of the five machines at {@code pos}. */
    static Optional<MachineHost> at(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be == null ? Optional.empty() : of(be);
    }

    static Optional<MachineHost> of(BlockEntity be) {
        String name = be.getClass().getName();
        if (name.equals(DE + "tileentity.TileFusionCraftingCore")) return Optional.of(new Fusion(be));
        if (name.equals(DE + "tileentity.TileEnergyCore")) return Optional.of(new EnergyCore(be));
        if (name.equals(DE + "reactor.tileentity.TileReactorCore")) return Optional.of(new Reactor(be));
        if (name.equals(AV + "NeutronCompressorTile")) return Optional.of(new Compressor(be));
        if (name.equals(AV + "NeutronCollectorTile")) return Optional.of(new Collector(be));
        return Optional.empty();
    }

    /** From a machine's tick hook: reads its plate again now and then. */
    public static void tick(BlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level)) return;
        if (Math.floorMod(level.getGameTime() + be.getBlockPos().asLong(), MachinePlates.REFRESH_TICKS) != 0) return;
        of(be).ifPresent(MachineHost::refreshPlate);
    }

    static Item item(String id) {
        Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        return i == Items.AIR ? Items.BARRIER : i;
    }

    static String percent(double share) { return Math.round(Math.max(0, Math.min(1, share)) * 100) + "%"; }

    static String big(long n) {
        if (n >= 1_000_000_000_000L) return n / 1_000_000_000_000L + "T";
        if (n >= 1_000_000_000L) return n / 1_000_000_000L + "G";
        if (n >= 1_000_000L) return n / 1_000_000L + "M";
        if (n >= 10_000L) return n / 1000L + "k";
        return String.valueOf(n);
    }

    /** The common base: the plate on the block's front, era by the act it belongs to, no settings or upgrades. */
    abstract static class Host extends BlockEntityHost<BlockEntity> {
        final int act;

        Host(BlockEntity be, int act) {
            super(be);
            this.act = act;
        }

        @Override
        public Component name() { return be.getBlockState().getBlock().getName(); }

        @Override
        public MachinePanel.Era era() { return MachinePanel.Era.ofAct(act); }

        @Override
        protected Optional<BlockPlates.Placing> plateAt() {
            return Optional.of(BlockPlates.Placing.onSide(be.getBlockState(), Direction.NORTH, MachinePlates.Mount.ofTexels(0.6f, 8, 0)));
        }

        Object call(String m) { return EndgameMachines.call(be, m); }

        static MachinePanel.State state(MachinePanel.Kind kind, String why, Object... args) {
            return MachinePanel.State.of(kind, Component.translatable(KEY + "why." + why, args));
        }
    }

    // ---- Draconic Evolution -------------------------------------------------------------------------------

    /** The Fusion Crafting Core: progress, the catalyst in and the product out; why from DE's own status. */
    static final class Fusion extends Host {
        Fusion(BlockEntity be) { super(be, 8); }

        private ItemStack stack(String getter) { return call(getter) instanceof ItemStack s ? s : ItemStack.EMPTY; }

        private boolean crafting() { return Boolean.TRUE.equals(call("isCrafting")); }

        @Override
        public List<MachinePanel.Gauge> gauges() {
            double p = EndgameMachines.managedFloat(be, "progress");
            ItemStack out = stack("getOutputStack");
            return List.of(
                    new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, (float) p, crafting() ? percent(p) : "-", "", KEY + "gauge.fusion"),
                    new MachinePanel.Gauge(Cue.Gauge.FILL, out.isEmpty() ? item("draconicevolution:draconium_core") : out.getItem(),
                            out.isEmpty() ? 0f : 1f, String.valueOf(out.getCount()), "", KEY + "gauge.output"));
        }

        @Override
        public MachinePanel.State state() {
            ItemStack catalyst = stack("getCatalystStack"), out = stack("getOutputStack");
            if (crafting()) return state(MachinePanel.Kind.WORKING, "fusing", catalyst.getHoverName());
            if (!out.isEmpty()) return state(MachinePanel.Kind.BLOCKED, "take", out.getHoverName()).pointing(be.getBlockPos(), out.copy());
            if (catalyst.isEmpty()) return state(MachinePanel.Kind.STARVED, "catalyst").pointing(be.getBlockPos(), ItemStack.EMPTY);
            return state(MachinePanel.Kind.IDLE, "ready", catalyst.getHoverName());
        }

        @Override
        public MachinePanel.Flow flow() {
            ItemStack catalyst = stack("getCatalystStack"), out = stack("getOutputStack");
            return new MachinePanel.Flow(
                    List.of(new MachinePanel.Buffer(catalyst.copy(), catalyst.isEmpty() ? 0f : 1f, Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.catalyst"))),
                    (float) EndgameMachines.managedFloat(be, "progress"),
                    List.of(new MachinePanel.Buffer(out.copy(), out.isEmpty() ? 0f : 1f, Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.output"))))
                .controls(MachinePanel.Buffer.TAKE | MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE);
        }

        @Override
        public boolean act(ServerPlayer player, String action, String arg, int value) {
            if (crafting()) return false;
            if (MachinePanels.TAKE.equals(action)) {
                String getter = MachinePanels.IN.equals(arg) ? "getCatalystStack" : "getOutputStack";
                String setter = MachinePanels.IN.equals(arg) ? "setCatalystStack" : "setOutputStack";
                ItemStack s = stack(getter);
                if (s.isEmpty()) return false;
                EndgameMachines.call(be, setter, new Class<?>[] {ItemStack.class}, ItemStack.EMPTY);
                MachinePanels.give(player, s.copy());
                return true;
            }
            if (MachinePanels.PUT.equals(action) && MachinePanels.IN.equals(arg)) {
                ItemStack hand = player.getMainHandItem();
                if (hand.isEmpty() || !stack("getCatalystStack").isEmpty()) return false;
                EndgameMachines.call(be, "setCatalystStack", new Class<?>[] {ItemStack.class}, hand.copy());
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                return true;
            }
            return false;
        }
    }

    /** The Energy Core: its fill and what it holds; starved while its frame or stabilizers are wrong. */
    static final class EnergyCore extends Host {
        EnergyCore(BlockEntity be) { super(be, 8); }

        private long stored() {
            Object storage = EndgameMachines.fieldValue(be, "energy");
            return storage != null && EndgameMachines.call(storage, "getOPStored") instanceof Number n ? n.longValue() : 0L;
        }

        @Override
        public List<MachinePanel.Gauge> gauges() {
            double fill = EndgameMachines.managedFloat(be, "fillPercent");
            return List.of(new MachinePanel.Gauge(Cue.Gauge.FILL, item("draconicevolution:energy_core"), (float) fill,
                    Long.toString(stored()), KEY + "unit.op", KEY + "gauge.stored"));
        }

        @Override
        public MachinePanel.State state() {
            if (EndgameMachines.managedBool(be, "active")) return state(MachinePanel.Kind.WORKING, "lit", percent(EndgameMachines.managedFloat(be, "fillPercent")));
            if (!EndgameMachines.managedBool(be, "coreValid")) return state(MachinePanel.Kind.STARVED, "frame").pointing(be.getBlockPos(), ItemStack.EMPTY);
            if (!EndgameMachines.managedBool(be, "stabilizersValid")) return state(MachinePanel.Kind.STARVED, "stabilizers").pointing(be.getBlockPos(), new ItemStack(item("draconicevolution:energy_core_stabilizer")));
            return state(MachinePanel.Kind.IDLE, "unlit");
        }
    }

    /** The reactor: heat, field and saturation; hot past eight thousand degrees, and beyond hope at the end. */
    static final class Reactor extends Host {
        Reactor(BlockEntity be) { super(be, 10); }

        private double d(String field) { return EndgameMachines.managed(be, field) instanceof Number n ? n.doubleValue() : 0; }

        private String reactorState() { return EndgameMachines.managed(be, "reactorState") instanceof Enum<?> e ? e.name() : "INVALID"; }

        private static double maxTemperature(BlockEntity be) {
            return EndgameMachines.staticValue(be.getClass(), "MAX_TEMPERATURE") instanceof Number n ? n.doubleValue() : 10000;
        }

        @Override
        public List<MachinePanel.Gauge> gauges() {
            double t = d("temperature"), max = maxTemperature(be);
            double field = d("maxShieldCharge") <= 0 ? 0 : d("shieldCharge") / d("maxShieldCharge");
            double sat = d("maxSaturation") <= 0 ? 0 : d("saturation") / d("maxSaturation");
            return List.of(
                    new MachinePanel.Gauge(Cue.Gauge.HEAT, Items.BLAZE_POWDER, (float) Math.min(1, t / max), Math.round(t) + "", KEY + "unit.degrees", KEY + "gauge.temperature"),
                    new MachinePanel.Gauge(Cue.Gauge.LIFE, Items.SHIELD, (float) field, percent(field), "", KEY + "gauge.field"),
                    new MachinePanel.Gauge(Cue.Gauge.FILL, item("draconicevolution:reactor_core"), (float) sat, percent(sat), "", KEY + "gauge.saturation"));
        }

        @Override
        public MachinePanel.State state() {
            return switch (reactorState()) {
                case "RUNNING" -> d("temperature") > 8000 ? state(MachinePanel.Kind.HOT, "hot") : state(MachinePanel.Kind.WORKING, "running");
                case "WARMING_UP" -> state(MachinePanel.Kind.WORKING, "warming");
                case "STOPPING", "COOLING" -> state(MachinePanel.Kind.IDLE, "cooling");
                case "BEYOND_HOPE" -> state(MachinePanel.Kind.HOT, "beyond_hope");
                case "COLD" -> state(MachinePanel.Kind.IDLE, "cold");
                default -> state(MachinePanel.Kind.STARVED, "invalid").pointing(be.getBlockPos(), new ItemStack(item("draconicevolution:reactor_stabilizer")));
            };
        }

        /** The reactor core is a floating sphere: its plate hangs small on the north. */
        @Override
        protected Optional<BlockPlates.Placing> plateAt() {
            return Optional.of(new BlockPlates.Placing(BlockPos.ZERO, Direction.NORTH, MachinePlates.Mount.ofTexels(0.45f, 8, 0)));
        }
    }

    // ---- Re:Avaritia --------------------------------------------------------------------------------------

    /** The Neutronium Compressor: the batch's fill (its metal on the dial) and the press. */
    static final class Compressor extends Host {
        Compressor(BlockEntity be) { super(be, 8); }

        private int i(String getter) { return call(getter) instanceof Integer n ? n : 0; }

        @Override
        public List<MachinePanel.Gauge> gauges() {
            int count = i("getMaterialCount"), need = i("getMaterialsRequired");
            ItemStack material = call("getMaterialStack") instanceof ItemStack s ? s : ItemStack.EMPTY;
            Integer progress = EndgameMachines.intField(be, "progress");
            int time = i("getTimeRequired");
            List<MachinePanel.Gauge> out = new ArrayList<>(2);
            out.add(new MachinePanel.Gauge(Cue.Gauge.FILL, material.isEmpty() ? Items.IRON_INGOT : material.getItem(),
                    need <= 0 ? 0f : Math.min(1f, count / (float) need), big(count) + "/" + big(need), "", KEY + "gauge.batch"));
            if (time > 0 && progress != null)
                out.add(new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, Math.min(1f, progress / (float) time), Tell.Figure.time(Math.max(0, time - progress)), "", KEY + "gauge.press"));
            return out;
        }

        @Override
        public MachinePanel.State state() {
            int count = i("getMaterialCount"), need = i("getMaterialsRequired");
            ItemStack material = call("getMaterialStack") instanceof ItemStack s ? s : ItemStack.EMPTY;
            if (count <= 0 || material.isEmpty()) return state(MachinePanel.Kind.STARVED, "batch_empty").pointing(be.getBlockPos(), ItemStack.EMPTY);
            if (count < need) return state(MachinePanel.Kind.STARVED, "batch", material.getHoverName(), big(need - count)).pointing(be.getBlockPos(), material.copyWithCount(1));
            return state(MachinePanel.Kind.WORKING, "pressing", material.getHoverName());
        }
    }

    /** A neutron collector: time to the next pile, and what waits to be piped out. */
    static final class Collector extends Host {
        Collector(BlockEntity be) { super(be, 9); }

        @Override
        public List<MachinePanel.Gauge> gauges() {
            int total = call("getProductionTicks") instanceof Integer n ? n : 0;
            Integer progress = EndgameMachines.intField(be, "progress");
            ItemStack made = call("getProduction") instanceof ItemStack s ? s : ItemStack.EMPTY;
            ItemStack held = call("getItem", 0);
            return List.of(
                    new MachinePanel.Gauge(Cue.Gauge.TIME, Items.CLOCK, total <= 0 || progress == null ? 0f : Math.min(1f, progress / (float) total),
                            total <= 0 || progress == null ? "-" : Tell.Figure.time(Math.max(0, total - progress)), "", KEY + "gauge.next_pile"),
                    new MachinePanel.Gauge(Cue.Gauge.FILL, made.isEmpty() ? item("avaritia:neutron_pile") : made.getItem(),
                            held.isEmpty() ? 0f : held.getCount() / (float) held.getMaxStackSize(), String.valueOf(held.getCount()), "", KEY + "gauge.output"));
        }

        private ItemStack call(String m, int slot) {
            return EndgameMachines.call(be, m, new Class<?>[] {int.class}, slot) instanceof ItemStack s ? s : ItemStack.EMPTY;
        }

        @Override
        public MachinePanel.State state() {
            ItemStack held = call("getItem", 0);
            if (!held.isEmpty() && held.getCount() >= held.getMaxStackSize())
                return state(MachinePanel.Kind.BLOCKED, "collector_full", held.getHoverName()).pointing(be.getBlockPos(), held.copyWithCount(1));
            return state(MachinePanel.Kind.WORKING, "collecting");
        }

        @Override
        public MachinePanel.Flow flow() {
            ItemStack held = call("getItem", 0);
            return new MachinePanel.Flow(List.of(), 0f, List.of(new MachinePanel.Buffer(held.copy(),
                    held.isEmpty() ? 0f : held.getCount() / (float) held.getMaxStackSize(), Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.output"))))
                .controls(0, MachinePanel.Buffer.TAKE);
        }

        @Override
        public boolean act(ServerPlayer player, String action, String arg, int value) {
            if (!MachinePanels.TAKE.equals(action) || !MachinePanels.OUT.equals(arg)) return false;
            ItemStack held = call("getItem", 0);
            if (held.isEmpty()) return false;
            EndgameMachines.call(be, "setItem", new Class<?>[] {int.class, ItemStack.class}, 0, ItemStack.EMPTY);
            MachinePanels.give(player, held.copy());
            return true;
        }
    }
}
