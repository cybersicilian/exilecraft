package com.cybersicilian.exile_core.power.wind;

import com.cybersicilian.exile_core.compat.ExileCompat;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/** Compatibility for windshafts kept by an already formed legacy tower. */
public final class WindShafts {
    private static final boolean CREATE = ModList.get().isLoaded(ExileCompat.CREATE);
    private static final Map<Level, Map<Long, Float>> SPEEDS = new WeakHashMap<>();

    private WindShafts() {}

    /** Only a loaded, formed tower can claim its own kept bearing. Zero RPM is still owned. */
    public static boolean owned(@Nullable BlockEntity bearing) {
        if (bearing == null || bearing.isRemoved()) return false;
        return com.cybersicilian.exile_core.multiblock.form.KeptUse.owner(bearing)
                .filter(m -> WindMill.ID.equals(m.definition()))
                .flatMap(WindMill::shaft)
                .filter(bearing.getBlockPos()::equals).isPresent();
    }

    /** The speed the mill gives the windshaft at {@code pos} in RPM; 0 when no formed mill holds it. */
    public static float speed(Level level, BlockPos pos) {
        synchronized (SPEEDS) {
            Map<Long, Float> in = SPEEDS.get(level);
            return in == null ? 0f : in.getOrDefault(pos.asLong(), 0f);
        }
    }

    /** Sets the windshaft's speed and, when it changed, has Create pass the new speed down the shafts. */
    public static void set(Level level, BlockPos pos, float rpm) {
        Float before;
        synchronized (SPEEDS) {
            Map<Long, Float> in = SPEEDS.computeIfAbsent(level, l -> new ConcurrentHashMap<>());
            before = rpm > 0 ? in.put(pos.asLong(), rpm) : in.remove(pos.asLong());
        }
        if ((before == null ? 0f : before) != rpm) refresh(level, pos);
    }

    /** The mill unformed: the windshaft stops. */
    public static void clear(Level level, BlockPos pos) { set(level, pos, 0f); }

    private static void refresh(Level level, BlockPos pos) {
        if (CREATE && !level.isClientSide && level.isLoaded(pos)) Create.refresh(level.getBlockEntity(pos));
    }

    /** Read applied rotation after the network's stress and speed checks. */
    static float measured(Level level, BlockPos pos) {
        return CREATE && !level.isClientSide() && level.isLoaded(pos) ? Create.measured(level.getBlockEntity(pos)) : 0;
    }

    private static final class Create {
        static float measured(@Nullable BlockEntity be) {
            return be instanceof GeneratingKineticBlockEntity g && Float.isFinite(g.getSpeed()) ? g.getSpeed() : 0;
        }

        static void refresh(@Nullable BlockEntity be) {
            if (be instanceof GeneratingKineticBlockEntity g) g.updateGeneratedRotation();
        }
    }
}
