package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The Royal Chamber's rules while its queen lives (docs/bosses/04-thrummother.md § Arena rule, #2580): its own blocks
 * ({@code exile_frontier:boss_arena}) can't be mined; in a Hollow world the door's soft wax can't be broken either;
 * and a block placed inside the chamber is waxed over ({@link ThrumChamber#waxOver}).
 */
public final class ThrumChamberEvents {
    public static final TagKey<Block> ARENA = TagKey.create(Registries.BLOCK, ExileFrontier.id("boss_arena"));
    /** How far from a block a chamber queen is looked for: past her chamber's wall and door. */
    private static final double NEAR = RoyalChamber.R + RoyalChamber.TUNNEL_TO;

    private ThrumChamberEvents() {
    }

    /** The live chamber queens near {@code pos}. */
    private static List<ThrummotherEntity> queens(LevelAccessor accessor, BlockPos pos) {
        if (!(accessor instanceof Level level) || level.isClientSide) return List.of();
        Vec3 at = Vec3.atCenterOf(pos);
        return ArenaIndex.nearby(level, ThrummotherEntity.class, new AABB(at, at).inflate(NEAR),
                q -> q.isAlive() && q.chamber().on());
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        BlockState state = event.getState();
        boolean arena = state.is(ARENA), soft = state.is(ThrumRegistry.SOFT_WAX.get());
        if (!arena && !soft || event.getPlayer().isCreative()) return;
        for (ThrummotherEntity queen : queens(event.getLevel(), event.getPos())) {
            if (arena || queen.hollow() && queen.chamber().isDoor(event.getPos())) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() == null) return; // her own blocks are set, not placed: only a placer's block is waxed over
        for (ThrummotherEntity queen : queens(event.getLevel(), event.getPos())) {
            if (queen.awake() && queen.chamber().inside(event.getPos())) {
                queen.chamber().waxOver((Level) event.getLevel(), event.getPos());
                return;
            }
        }
    }
}
