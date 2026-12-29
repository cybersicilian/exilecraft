package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Skip empty arena queries only. Vanilla still selects visible entities in its own order,
 * and each encounter retains its own fight, permission and terrain checks. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class ArenaIndex {
    private ArenaIndex() {}

    private static final Map<ServerLevel, Residents<PartedBoss>> LEVELS = new WeakHashMap<>();

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof PartedBoss boss && event.getLevel() instanceof ServerLevel server)
            LEVELS.computeIfAbsent(server, ignored -> new Residents<>()).add(boss);
    }

    @SubscribeEvent
    public static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel server) LEVELS.remove(server);
    }

    private static boolean possible(Level level, Class<? extends PartedBoss> type, AABB box) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return true;
        var residents = LEVELS.get(server);
        return residents != null && residents.any(type, boss -> boss.getBoundingBox().intersects(box));
    }

    public static <T extends PartedBoss> List<T> nearby(Level level, Class<T> type, AABB box) {
        return possible(level, type, box) ? level.getEntitiesOfClass(type, box) : List.of();
    }

    public static <T extends PartedBoss> List<T> nearby(Level level, Class<T> type, AABB box, Predicate<? super T> filter) {
        return possible(level, type, box) ? level.getEntitiesOfClass(type, box, filter) : List.of();
    }

    // A tracking-end event can be temporary. Keep only weak references and check live bounds,
    // so chunk visibility changes and moving bosses never require an arena-position rebuild.
    static final class Residents<T> {
        private final List<WeakReference<T>> entries = new ArrayList<>();

        void add(T value) {
            if (!any(value.getClass(), candidate -> candidate == value)) entries.add(new WeakReference<>(value));
        }

        boolean any(Class<?> type, Predicate<T> check) {
            for (int i = entries.size() - 1; i >= 0; i--) {
                T value = entries.get(i).get();
                if (value == null) entries.remove(i);
                else if (type.isInstance(value) && check.test(value)) return true;
            }
            return false;
        }
    }
}
