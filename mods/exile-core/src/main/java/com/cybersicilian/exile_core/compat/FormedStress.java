package com.cybersicilian.exile_core.compat;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Create stress drawn by a formed machine through the kept kinetic block that drives it (#2600): a machine sets a load,
 * in Create's stress units per RPM, at its drive's position while it works and clears it when it rests. The block's
 * stress impact is Create's own plus that load ({@code mixin/compat/create/FormedStressMixin}), and the network is told
 * at once, so a yard that cuts can overstress a weak drive and then stops (an overstressed block turns at 0 RPM).
 * Server side; loads are not saved, since a machine sets its load again on its next check. Create's classes are named
 * only in {@link Create}, which loads only when Create does.
 */
public final class FormedStress {
    private static final boolean CREATE = ModList.get().isLoaded(ExileCompat.CREATE);
    private static final Map<GlobalPos, Float> LOADS = new HashMap<>();

    private FormedStress() {}

    /** Sets the load at {@code pos} (0 clears it); the network hears only a change. */
    public static void set(Level level, BlockPos pos, float perRpm) {
        if (level.isClientSide || !CREATE) return;
        GlobalPos at = GlobalPos.of(level.dimension(), pos.immutable());
        float was = LOADS.getOrDefault(at, 0f);
        if (was == perRpm) return;
        if (perRpm == 0) LOADS.remove(at);
        else LOADS.put(at, perRpm);
        if (level.isLoaded(pos)) Create.tell(level.getBlockEntity(pos));
    }

    /** Forgets every load when the server stops, so another world opened in the same game starts clean. */
    @EventBusSubscriber(modid = ExileCore.MODID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void stopped(ServerStoppedEvent e) { LOADS.clear(); }
    }

    /** The load set at {@code pos}, stress units per RPM; 0 when none. */
    public static float at(@Nullable Level level, BlockPos pos) {
        if (LOADS.isEmpty() || level == null || level.isClientSide) return 0f;
        return LOADS.getOrDefault(GlobalPos.of(level.dimension(), pos), 0f);
    }

    private static final class Create {
        static void tell(@Nullable BlockEntity be) {
            if (be instanceof KineticBlockEntity k && k.hasNetwork()) k.getOrCreateNetwork().updateStressFor(k, k.calculateStressApplied());
        }
    }
}
