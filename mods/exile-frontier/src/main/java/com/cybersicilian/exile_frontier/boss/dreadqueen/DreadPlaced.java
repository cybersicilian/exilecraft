package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The blocks players set down in the Dread Queen's hall while she fights (docs/bosses/29-dread-queen.md § Arena rule;
 * #3113): each is noted by the queen it was set near ({@link DreadQueenEntity#placed}), crumbles to dust on its time
 * (400 ticks; 600 in the riders' track, where it is the lever), and is what throws a horse or makes a tower the Crown
 * Bolt takes down. A block a player breaks again is forgotten.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class DreadPlaced {
    private DreadPlaced() {
    }

    @SubscribeEvent
    public static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof Player)) return;
        DreadQueenEntity queen = near(level, e.getPos());
        if (queen != null) queen.placed(e.getPos());
    }

    @SubscribeEvent
    public static void broken(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        DreadQueenEntity queen = near(level, e.getPos());
        if (queen != null) queen.unplaced(e.getPos());
    }

    private static DreadQueenEntity near(ServerLevel level, BlockPos pos) {
        for (DreadQueenEntity q : ArenaIndex.nearby(level, DreadQueenEntity.class,
                new AABB(pos).inflate(DreadQueenEntity.PRESENT, 24.0, DreadQueenEntity.PRESENT))) {
            if (q.isAlive() && q.holds(pos)) return q;
        }
        return null;
    }
}
