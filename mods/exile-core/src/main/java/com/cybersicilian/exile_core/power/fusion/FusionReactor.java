package com.cybersicilian.exile_core.power.fusion;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile_core.multiblock.form.FrameDelivery;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.multiblock.form.FusionServices;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The formed fusion reactor (#2342, {@code exile/multiblocks/fusion_reactor.json}): Act 9, the second power road beside
 * CelesTech's star power (rule 13; Oritech keeps fission at Act 8). A torus of iron frame round an open core with a
 * laser port (the controller), a fuel port and a power port. An Enderic Laser on the laser port fills its beam charge
 * ({@link FormedBeams}); ignition spends {@code ignite_fe} of it, and only with tritium at hand. Lit, the plasma burns
 * one unit of tritium every {@code burn_ticks}, drawn from the {@link DaylightBreeder} touching the fuel port, and makes
 * {@code fe_per_tick} into a buffer of {@code buffer_ticks}' worth, which the power port gives to whatever touches it
 * (pushed each check, and taken by cables that pull). With no tritium left the plasma goes out and must be lit again.
 *
 * <ul>
 *   <li><b>Laser port</b>: an empty hand lights the plasma, or reads it while lit; a {@link Why#MISSING} mark without
 *       the beam charge or tritium.</li>
 *   <li><b>Fuel port</b>: an empty hand reads the breeder's tritium; {@link Why#MISSING} with no breeder against it.</li>
 *   <li><b>Power port</b>: an empty hand reads the buffer.</li>
 * </ul>
 * Unformed, the plasma goes out; the buffer and the beam charge are lost with the frame.
 */
public final class FusionReactor implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fusion_reactor");
    public static final String LASER_PORT = "laser_port", FUEL_PORT = "fuel_port", POWER_PORT = "power_port";
    static final String LIT = "lit", BURN = "burn", ENERGY = "energy";
    static final int CHECK_TICKS = 10;
    public static final FusionReactor INSTANCE = new FusionReactor();

    private FusionReactor() {}

    /** Registers itself, its beam and its power face on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedBeams.accept(ID, 2L * MAX_RINGS * igniteFe());
            FormedEnergyFaces.register(INSTANCE, (m, level, part) -> POWER_PORT.equals(part) ? new Output(m) : null);
        }
    }

    static JsonObject spec() {
        return MultiblockTable.INSTANCE.get(ID)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "fusion_reactor", new JsonObject()))
                .orElseGet(JsonObject::new);
    }

    public static long igniteFe() { return Math.max(1L, GsonHelper.getAsLong(spec(), "ignite_fe", 614_400L)); }

    public static int burnTicks() { return Math.max(20, GsonHelper.getAsInt(spec(), "burn_ticks", 600)); }

    public static int fePerTick() { return Math.max(1, GsonHelper.getAsInt(spec(), "fe_per_tick", 8192)); }

    public static long bufferCap() { return (long) fePerTick() * Math.max(1, GsonHelper.getAsInt(spec(), "buffer_ticks", 100)); }

    private static final int MAX_RINGS = 3;
    static int rings(FormedMachine m) { return Math.min(MAX_RINGS, 1 + Bays.count(m)); }

    /** An interrupted burn keeps paid tritium on the original ring count. Ignition is separate. */
    static int remaining(FormedMachine m) {
        return Math.max(1, m.data().getInt("lit_rings")) == rings(m) ? Math.max(0, m.data().getInt(BURN)) : 0;
    }
    static long ignition(FormedMachine m) { return ServiceWork.cost(m, igniteFe() * rings(m)); }
    static long capacity(FormedMachine m) { return bufferCap() * rings(m); }

    /** Only the registered beam sink at the actual lens calls this. */
    public static long beamLimit(FormedMachine m,long rated) {
        return FusionServices.installed(m)?FusionServices.beamCapacity(m,rated,ignition(m)):rated;
    }

    public static boolean lit(FormedMachine m) { return m.data().getBoolean(LIT); }

    public static long energy(FormedMachine m) { return m.data().getLong(ENERGY); }

    static long beam(FormedMachine m) { return m instanceof BlockEntity be ? BeamCharge.get(be) : 0L; }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    /** Where the plasma's tritium comes from: the breeder at the fuel port in play, a stand-in in GameTests. */
    public interface Fuel {
        int held();

        /** Takes up to {@code n} units; how many it gave. */
        int draw(int n);

        Fuel NONE = new Fuel() {
            @Override public int held() { return 0; }

            @Override public int draw(int n) { return 0; }
        };
    }

    /** The daylight breeder against the fuel port, if one stands there. */
    public static Optional<FormedMachine> breeder(FormedMachine m) {
        return cell(m, FUEL_PORT).flatMap(p -> DaylightBreeder.beside(m.level(), p));
    }

    /** The fuel at the fuel port: the breeder against it, or none. */
    public static Fuel fuel(FormedMachine m) {
        return breeder(m).<Fuel>map(b -> new Fuel() {
            @Override public int held() {
                if (breeder(m).orElse(null)!=b) return 0;
                return FusionServices.available(m,DaylightBreeder.tritium(b));
            }

            @Override public int draw(int n) {
                return n>0 && held()>=n?DaylightBreeder.draw(b,n):0;
            }
        }).orElse(Fuel.NONE);
    }

    /** Why the plasma can't be lit now, or empty when it can: no beam charge for the ignition, or no tritium at hand. */
    public static Optional<Why> cannotIgnite(FormedMachine m, Fuel fuel) {
        if (beam(m) < ignition(m)) return Optional.of(Why.MISSING);
        return remaining(m) > 0 || fuel.held() >= rings(m) ? Optional.empty() : Optional.of(Why.MISSING);
    }

    /** Lights the plasma, spending the ignition's beam charge. True if it lit (or was lit). */
    public static boolean ignite(FormedMachine m, Fuel fuel) {
        if (!MachineSettings.running(m)) return false;
        if (lit(m)) return true;
        if (cannotIgnite(m, fuel).isPresent() || !(m instanceof BlockEntity be)) return false;
        int paid = remaining(m);
        long cost = ignition(m);
        long debited = BeamCharge.drain(be, cost);
        if (debited != cost) {
            BeamCharge.fill(be, debited, cost);
            return false;
        }
        m.data().putInt("lit_rings", rings(m));
        m.data().putBoolean(LIT, true);
        m.data().putInt(BURN, paid);
        FusionMotion.local(m, "fusion_ignite", LASER_PORT, rings(m), cost);
        FusionMotion.observe(m, fuel);
        m.changed();
        m.level().playSound(null, m.controllerPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 0.6f);
        return true;
    }

    /**
     * {@code ticks} of burning: a unit of tritium is drawn whenever the last one is spent (the plasma goes out when none
     * is left) and each lit tick makes {@link #fePerTick} into the buffer. Returns the FE made.
     */
    public static long burn(FormedMachine m, int ticks, Fuel fuel) {
        if (!lit(m)) return 0;
        int rings = rings(m);
        if (rings != Math.max(1, m.data().getInt("lit_rings"))) {
            m.data().putBoolean(LIT, false);
            m.data().putInt(BURN, 0);
            FusionMotion.stopped(m, "refit");
            m.changed();
            return 0;
        }
        long space = bufferCap() * rings - energy(m);
        if (ticks <= 0 || space <= 0) return 0;
        int burn = m.data().getInt(BURN);
        if (burn <= 0) {
            if (fuel.held() < rings || fuel.draw(rings) != rings) {
                m.data().putBoolean(LIT, false);
                FusionMotion.stopped(m, "no_tritium");
                m.changed();
                m.level().playSound(null, m.controllerPos(), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 0.6f);
                return 0;
            }
            burn += burnTicks();
            FusionMotion.local(m, "fusion_fuel", FUEL_PORT, rings, burn);
            MachineRecord.add(m, rings);
        }
        long rate = (long) fePerTick() * rings;
        int run = (int) Math.min(Math.min(ticks, burn), Math.ceilDiv(space, rate));
        m.data().putInt(BURN, burn - run);
        long made = Math.min(space, run * rate);
        if (made > 0) m.data().putLong(ENERGY, energy(m) + made);
        FusionMotion.generated(m, run, made);
        m.changed();
        return Math.max(0, made);
    }

    /** Gives the buffer to what touches the power port, face by face; returns what went out. */
    static long push(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || energy(m) <= 0) return 0;
        if (FrameDelivery.routed(m)) {
            int fed = FrameDelivery.energy(m, ENERGY);
            if (fed > 0) {
                FusionMotion.exported(m, fed);
                m.changed();
            }
            return fed;
        }
        Optional<BlockPos> port = cell(m, POWER_PORT);
        if (port.isEmpty()) return 0;
        long given = 0;
        for (Direction d : Direction.values()) {
            BlockPos n = port.get().relative(d);
            if (!level.isLoaded(n)) continue;
            if (FormedParts.master(level, n).filter(x -> x.controllerPos().equals(m.controllerPos())).isPresent()) continue;   // its own frame
            IEnergyStorage sink = level.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite());
            if (sink == null || !sink.canReceive()) continue;
            // Reserve before invoking an external sink, as for the fitted generator.
            int offer = (int) Math.min(Integer.MAX_VALUE, energy(m));
            if (offer < 1) break;
            int took = 0;
            m.data().putLong(ENERGY, energy(m) - offer);
            try {
                took = Math.clamp(sink.receiveEnergy(offer, false), 0, offer);
            } finally {
                if (took < offer) m.data().putLong(ENERGY, energy(m) + offer - took);
            }
            given += took;
            if (energy(m) <= 0) break;
        }
        if (given > 0) {
            FusionMotion.exported(m, given);
            m.changed();
        }
        return given;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        if (Math.floorMod(level.getGameTime() + m.controllerPos().asLong(), CHECK_TICKS) != 0) return;
        var fuel = fuel(m);
        if (MachineSettings.running(m)) {
            if (!lit(m) && MachineSettings.get(m, IGNITION) == 1 && energy(m) < capacity(m)) ignite(m, fuel);
            // Check ring continuity even when the buffer is full.
            burn(m, CHECK_TICKS, fuel);
        } else if (lit(m)) {   // held: the plasma is let go
            m.data().putBoolean(LIT, false);
            FusionMotion.stopped(m, "held");
            m.changed();
        }
        push(m);
        if (FusionMotion.observe(m, fuel)) m.changed();
    }

    @Override
    public Tell tell(FormedMachine m, String part) {
        if (POWER_PORT.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FUEL, energy(m) / (double) capacity(m), new ItemStack(Items.REDSTONE)));
        if (LASER_PORT.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.HEAT, lit(m) ? 1.0 : Math.min(1.0, beam(m) / (double) ignition(m)), new ItemStack(Items.BLAZE_POWDER)));
        return null;
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel) || !(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        BlockPos at = hit.getBlockPos();
        switch (part) {
            case LASER_PORT -> {
                if (lit(m)) Cue.glance(sp, at, Cue.Gauge.HEAT, 1.0, new ItemStack(Items.BLAZE_POWDER));
                else if (!ignite(m, fuel(m))) Cue.no(sp, at, cannotIgnite(m, fuel(m)).orElse(Why.MISSING));
            }
            case FUEL_PORT -> {
                Optional<FormedMachine> b = breeder(m);
                if (b.isEmpty()) Cue.no(sp, at, Why.MISSING);
                else Cue.glance(sp, at, Cue.Gauge.FILL, DaylightBreeder.tritium(b.get()) / (double) DaylightBreeder.tritiumCap(), new ItemStack(Items.GLASS_BOTTLE));
            }
            case POWER_PORT -> Cue.glance(sp, at, Cue.Gauge.FUEL, energy(m) / (double) capacity(m), new ItemStack(Items.REDSTONE));
            default -> { return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; }
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putBoolean(LIT, false);
        m.data().putInt(BURN, 0);
        m.data().putLong(ENERGY, 0L);
    }

    @Override
    public void unforming(FormedMachine m) {
        m.data().remove(LIT);
        m.data().remove(BURN);
        m.data().remove(ENERGY);
    }

    /** The power port's face: gives the buffer to cables that pull, takes nothing. */
    record Output(FormedMachine m) implements IEnergyStorage {
        @Override public int receiveEnergy(int toReceive, boolean simulate) { return 0; }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            int out = (int) Math.max(0, Math.min(toExtract, energy(m)));
            if (!simulate && out > 0) {
                m.data().putLong(ENERGY, energy(m) - out);
                FusionMotion.exported(m, out);
                m.changed();
            }
            return out;
        }

        @Override public int getEnergyStored() { return (int) Math.min(Integer.MAX_VALUE, energy(m)); }

        @Override public int getMaxEnergyStored() { return (int) Math.min(Integer.MAX_VALUE, Math.max(capacity(m), energy(m))); }

        @Override public boolean canExtract() { return true; }

        @Override public boolean canReceive() { return false; }
    }

    static final MachineSettings.Def IGNITION = new MachineSettings.Def("ignition", Items.BLAZE_POWDER,
            "exile_core.machine.setting.ignition", 2);

    @Override public List<MachineSettings.Def> settings() {
        return List.of(MachineSettings.RUN, MachineSettings.REDSTONE, IGNITION);
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        return List.of(PanelReadings.gauge(Cue.Gauge.FUEL, Items.REDSTONE, energy(m), capacity(m), "fe", "output"),
                PanelReadings.gauge(Cue.Gauge.HEAT, Items.BLAZE_POWDER, beam(m), ignition(m), "fe", "beam"),
                PanelReadings.gauge(Cue.Gauge.FILL, Items.GLASS_BOTTLE, fuel(m).held(), DaylightBreeder.tritiumCap(), "", "tritium"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        var fault=FusionServices.fault(m);
        if (fault!=null) return fault;
        if (energy(m) >= capacity(m)) return PanelReadings.full(m, POWER_PORT);
        if (remaining(m) == 0 && fuel(m).held() < rings(m)) return PanelReadings.need(m, FUEL_PORT, Items.AIR, "tritium_low", rings(m));
        if (lit(m)) return PanelReadings.state(MachinePanel.Kind.WORKING, "generating", PhysicalUnits.output(fePerTick() * (long) rings(m)));
        if (beam(m) < ignition(m))
            return PanelReadings.powerShortage(m,
                    PanelReadings.need(m, LASER_PORT, Items.AIR, "charge", PhysicalUnits.stored(ignition(m))));
        return PanelReadings.state(MachinePanel.Kind.IDLE, "ignite")
                .pointing(PanelReadings.at(m, LASER_PORT), ItemStack.EMPTY);
    }
}
