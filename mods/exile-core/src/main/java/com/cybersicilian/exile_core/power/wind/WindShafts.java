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

/**
 * The speed each formed windmill gives its windshaft (docs/windmills.md): Create's windmill bearing turns only as the
 * kept windshaft of a formed mill, at the speed {@link WindMill} sets here, never from blocks glued to it.
 * {@code mixin/compat/create/WindshaftSpeedMixin} reads it for every windmill bearing; a bearing with no entry gives 0.
 * Server side, per level, and lost on restart on purpose: each mill sets its own again on its next check. Create's
 * classes are named only in {@link Create}, which loads only when Create does.
 */
public final class WindShafts {
    private static final boolean CREATE = ModList.get().isLoaded(ExileCompat.CREATE);
    private static final Map<Level, Map<Long, Float>> SPEEDS = new WeakHashMap<>();

    private WindShafts() {}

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

    private static final class Create {
        static void refresh(@Nullable BlockEntity be) {
            if (be instanceof GeneratingKineticBlockEntity g) g.updateGeneratedRotation();
        }
    }
}
