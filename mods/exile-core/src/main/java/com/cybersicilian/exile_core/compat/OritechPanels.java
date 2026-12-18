package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Plates for Oritech's Act 8 machines (#705): each is a {@link EndgamePanels.Host} at act 8, so its plate takes the Star
 * era's style, which an add-on (CelesTech's monitors) may replace through {@code PlateStyles}. Read by reflection like
 * {@link EndgamePanels}, so Exile Core needs no Oritech on its compile path. Only the reactor controller so far; the
 * particle accelerator, atomic forge, deep drill, large storage and flux gate follow the same shape (#705).
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class OritechPanels {
    static final String REACTOR = "rearth.oritech.block.entity.reactor.ReactorControllerBlockEntity";

    private OritechPanels() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        if (!ModList.get().isLoaded("oritech")) return;
        e.enqueueWork(() -> MachinePanels.addHost(OritechPanels::at));
    }

    static Optional<MachineHost> at(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.getClass().getName().equals(REACTOR) ? Optional.of(new Reactor(be)) : Optional.empty();
    }

    /** The reactor controller: stored power, running or idle. */
    static final class Reactor extends EndgamePanels.Host {
        Reactor(BlockEntity be) { super(be, 8); }

        private float stored() {
            Object s = EndgameMachines.fieldValue(be, "energyStorage");
            if (s == null || !(EndgameMachines.call(s, "getAmount") instanceof Number a)
                    || !(EndgameMachines.call(s, "getCapacity") instanceof Number c) || c.longValue() <= 0) return 0f;
            return Math.max(0f, Math.min(1f, a.floatValue() / c.floatValue()));
        }

        @Override
        public List<MachinePanel.Gauge> gauges() {
            float share = stored();
            return List.of(new MachinePanel.Gauge(Cue.Gauge.FILL, Items.REDSTONE, share, Math.round(share * 100) + "%", "",
                    EndgamePanels.KEY + "gauge.stored"));
        }

        @Override
        public MachinePanel.State state() {
            boolean active = Boolean.TRUE.equals(EndgameMachines.fieldValue(be, "active"));
            return EndgamePanels.Host.state(active ? MachinePanel.Kind.WORKING : MachinePanel.Kind.IDLE, active ? "reacting" : "reactor_idle");
        }
    }
}
