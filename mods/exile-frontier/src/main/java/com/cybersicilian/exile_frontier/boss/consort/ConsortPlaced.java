package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Routes the world's block events to the Gleam Consort whose arena holds them (#3147, not compiled): a block set inside
 * the rim is noted to be spat back, the rim can't be broken, and the arena's own floor gives nothing and grows back
 * ({@link ConsortArena}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class ConsortPlaced {
    private ConsortPlaced() {
    }

    @SubscribeEvent
    public static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        GleamConsortEntity consort = near(level, e.getPos());
        if (consort == null || !consort.rimArena().inside(e.getPos())) return;
        consort.rimArena().placed(level, e.getPos(), e.getEntity() instanceof Player p ? p : null);
    }

    @SubscribeEvent
    public static void broken(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        GleamConsortEntity consort = near(level, e.getPos());
        if (consort == null) return;
        ConsortArena arena = consort.rimArena();
        if (arena.rim(e.getPos())) {
            e.setCanceled(true); // the rim can't be broken while the fight lasts
        } else if (arena.inside(e.getPos()) && arena.broke(level, e.getPos())) {
            e.setCanceled(true); // the arena's own floor: it gives nothing, and it grows back
        }
    }

    private static @Nullable GleamConsortEntity near(ServerLevel level, BlockPos pos) {
        for (GleamConsortEntity c : ArenaIndex.nearby(level, GleamConsortEntity.class,
                new AABB(pos).inflate(GleamConsortEntity.PRESENT, 32.0, GleamConsortEntity.PRESENT))) {
            if (c.isAlive() && c.rimArena().up()) return c;
        }
        return null;
    }
}
