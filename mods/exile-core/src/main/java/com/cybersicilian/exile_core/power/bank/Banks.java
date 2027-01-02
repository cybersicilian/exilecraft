package com.cybersicilian.exile_core.power.bank;

import com.cybersicilian.exile.rules.units.Reserve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.*;
import com.cybersicilian.exile_core.multiblock.panel.*;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Stored work belongs to the controller. Each completed bank contributes its grade-rated share. */
public enum Banks implements FormedBehaviour, MachinePanelSource, FormedService {
    FLYWHEEL("flywheel_bank", Items.IRON_NUGGET, "rotation"),
    ELECTRIC("accumulator_bank", Items.REDSTONE, "power"),
    OPTICAL("optical_reservoir", Items.AMETHYST_SHARD, "beam");

    private static final String STORED = "bank.work";
    private static final String IN = "intake", OUT = "outlet";
    private static final MachineSettings.Def MODE = new MachineSettings.Def("bank_mode", Items.LEVER,
            "exile_core.machine.setting.bank_mode", 2);
    public static final int RPM = 32;
    public final ResourceLocation id;
    private final Item icon;
    private final String reading;

    Banks(String path, Item icon, String reading) {
        id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
        this.icon = icon;
        this.reading = reading;
    }

    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void register(FMLCommonSetupEvent event) {
            for (var bank : values()) FormBehaviours.register(bank.id, bank);
            FormedService.register(FLYWHEEL.id, FLYWHEEL);
            FormedBeams.registerIntake(OPTICAL.id, OPTICAL::beamIn);
            FormedEnergyFaces.register(ELECTRIC, (m, level, part) -> switch (part) {
                case IN -> new Wire(m, true);
                case OUT -> new Wire(m, false);
                default -> null;
            });
        }
    }

    private Reserve limit(FormedMachine m) {
        return limit(m, m instanceof FormedMasterBlockEntity master ? Bays.banks(master) : new Bays.BankStack(1, 1, 1));
    }

    private Reserve limit(FormedMachine m, Bays.BankStack stack) {
        var data = MultiblockTable.INSTANCE.get(id).orElseThrow().properties().getAsJsonObject("bank");
        var base = new Reserve(data.get("capacity").getAsInt(), data.get("rate").getAsInt());
        var rated = base.scaled(stack.tier(), stack.built());
        return new Reserve(PanelReadings.stats(m).scaled(rated.capacity()), rated.rate());
    }

    public static long stored(FormedMachine m) {
        return Math.max(0, m.data().getLong(STORED));
    }

    private boolean running(FormedMachine m) {
        return m instanceof FormedMasterBlockEntity master && !master.isRemoved() && !master.unforming()
                && master.knownLayout().isPresent() && MachineSettings.running(m);
    }

    private boolean charging(FormedMachine m) {
        return running(m) && (this == ELECTRIC || MachineSettings.get(m, MODE) == 0);
    }

    private boolean releasing(FormedMachine m) {
        return running(m) && (this == ELECTRIC || MachineSettings.get(m, MODE) == 1);
    }

    /** All faces share one budget in each direction. A same-tick reload retains
     * the spent amount. Simulations only read the counters. */
    private static int spent(FormedMachine m, String direction) {
        var data = m.data();
        return data.getLong("bank.tick") == m.level().getGameTime() ? data.getInt("bank." + direction) : 0;
    }

    private static void commit(FormedMachine m, String direction, int amount) {
        var data = m.data();
        long now = m.level().getGameTime();
        if (data.getLong("bank.tick") != now) {
            data.putLong("bank.tick", now);
            data.putInt("bank." + IN, 0);
            data.putInt("bank." + OUT, 0);
        }
        data.putInt("bank." + direction, data.getInt("bank." + direction) + amount);
        data.putLong("bank.active", now);
        m.changed();
    }

    private int receive(FormedMachine m, long amount, boolean simulate) {
        if (!charging(m)) return 0;
        int accepted = limit(m).intake(stored(m), amount, spent(m, IN));
        if (!simulate && accepted > 0) change(m, accepted);
        return accepted;
    }

    private static void change(FormedMachine m, long delta) {
        m.data().putLong(STORED, stored(m) + delta);
        commit(m, delta > 0 ? IN : OUT, (int) Math.abs(delta));
    }

    private long beamIn(FormedMasterBlockEntity m, long amount) {
        return receive(m, amount, false);
    }

    @Override public boolean wantsRotation(FormedMasterBlockEntity m) {
        return receive(m, 1, true) > 0;
    }

    @Override public int rotationLoad(FormedMasterBlockEntity m, BlockPos shaft, BlockPos source, int rpm) {
        int spare = com.cybersicilian.exile_core.compat.KineticSpeed.spareStress(m.level(), shaft, source, rpm);
        return limit(m).windingLoad(rpm, RPM, spare);
    }

    @Override public int wind(FormedMasterBlockEntity m, int rpm, int load) {
        return receive(m, limit(m).winding(rpm, load), false);
    }

    /** Buy the work for one tick. Below one full revolution-rate share, the
     * shaft slows for its last tick so even a single SU-tick can be recovered. */
    public static int drive(FormedMasterBlockEntity m) {
        if (!FLYWHEEL.releasing(m)) return 0;
        int available = FLYWHEEL.limit(m).outlet(stored(m), Long.MAX_VALUE, spent(m, OUT));
        int work = available < RPM ? available : available - available % RPM;
        if (work > 0) change(m, -work);
        return work;
    }

    private record Wire(FormedMasterBlockEntity m, boolean input) implements IEnergyStorage {
        @Override public int receiveEnergy(int amount, boolean simulate) {
            return input ? ELECTRIC.receive(m, amount, simulate) : 0;
        }

        @Override public int extractEnergy(int amount, boolean simulate) {
            if (input || !ELECTRIC.releasing(m)) return 0;
            int taken = ELECTRIC.limit(m).outlet(stored(m), amount, spent(m, OUT));
            if (!simulate && taken > 0) change(m, -taken);
            return taken;
        }

        @Override public int getEnergyStored() { return (int) stored(m); }
        @Override public int getMaxEnergyStored() { return Math.max(getEnergyStored(), ELECTRIC.limit(m).capacity()); }
        @Override public boolean canReceive() { return input; }
        @Override public boolean canExtract() { return !input; }
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        if (m instanceof FormedMasterBlockEntity master && m.level().getGameTime() % 5 == 0) {
            updateDisplay(master);
        }
        if (this == FLYWHEEL) return;
        if (!releasing(m) || stored(m) == 0) return;
        int offer = limit(m).outlet(stored(m), Long.MAX_VALUE, spent(m, OUT));
        if (offer <= 0) return;
        if (this == ELECTRIC) {
            int sent = FrameDelivery.energy(m, STORED, offer);
            if (sent > 0) commit(m, OUT, sent);
        } else if (m.level() instanceof ServerLevel level) {
            int used = BeamOutlet.fire(level, m, offer);
            if (used > 0) change(m, -used);
        }
    }

    /** The renderer reads plain keys. Recheck even when idle because players
     * can change the stack or a capacity fitting without moving any work. */
    private void updateDisplay(FormedMasterBlockEntity master) {
        var stack = Bays.banks(master);
        int capacity = limit(master, stack).capacity();
        int fill = (int) Math.clamp(Math.round(1000.0 * stored(master) / capacity), 0L, 1000L);
        var data = master.data();
        if (data.getInt("bank_fill") == fill && data.getInt("bank_count") == stack.built()) return;
        data.putInt("bank_fill", fill);
        data.putInt("bank_count", stack.built());
        master.changed();
    }

    @Override public List<MachineSettings.Def> settings() {
        return this == ELECTRIC ? List.of(MachineSettings.RUN, MachineSettings.REDSTONE)
                : List.of(MachineSettings.RUN, MachineSettings.REDSTONE, MODE);
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        var stack = m instanceof FormedMasterBlockEntity master ? Bays.banks(master) : new Bays.BankStack(1, 1, 1);
        var rated = limit(m, stack);
        int capacity = rated.capacity();
        var energy = this == FLYWHEEL ? PanelReadings.count(icon, (int) stored(m), capacity, reading)
                : PanelReadings.gauge(Cue.Gauge.FUEL, icon, stored(m), capacity, "fe", reading);
        String unit = this == FLYWHEEL ? "bank_su_rate" : "bank_fe_rate";
        var rate = PanelReadings.gauge(Cue.Gauge.FUEL, Items.COMPARATOR, rated.rate(), rated.rate(), unit, "bank_rate");
        return List.of(energy, PanelReadings.count(Items.IRON_BLOCK, stack.built(), stack.limit(), "banks"), rate);
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (!running(m)) return MachineSettings.stopped(m);
        long now = m.level().getGameTime();
        boolean active = m.data().contains("bank.active") && now - m.data().getLong("bank.active") < 10;
        int capacity = limit(m).capacity();
        String status = stored(m) > capacity ? "bank_excess" : active ? "bank_transfer"
                : stored(m) == 0 ? "bank_empty" : stored(m) == capacity ? "bank_full" : "bank_ready";
        return PanelReadings.state(active ? MachinePanel.Kind.WORKING : MachinePanel.Kind.IDLE, status);
    }

    private double fill(FormedMachine m) {
        return Math.min(1, stored(m) / (double) limit(m).capacity());
    }

    @Override public Tell tell(FormedMachine m, String part) {
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FUEL, fill(m), new ItemStack(icon)));
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand,
                                               ItemStack stack, BlockHitResult hit) {
        if (!stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer server) Cue.glance(server, hit.getBlockPos(), Cue.Gauge.FUEL, fill(m), new ItemStack(icon));
        return ItemInteractionResult.SUCCESS;
    }
}
