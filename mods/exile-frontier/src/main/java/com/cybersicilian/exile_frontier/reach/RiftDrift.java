package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Gravity goes wrong near an open Act 10 rift (#2379; eldritch-end.md, Motion: "matter drifts up near an open rift,
 * slowly, and falls when it closes"). Each random tick a rift may lift one loose surface block within {@link #REACH}
 * ({@code #exile_frontier:rift_drifts}) into a falling block held weightless; it rises {@link #LIFT} blocks and hangs
 * there, at most {@link #MOST} round one rift. Each lifted block remembers its rift; the tick the rift is gone (sealed,
 * closed, or broken some other way) it gets its weight back and falls home. Drawn as vanilla's falling block until the
 * look pass (upside-down, slowly turning) lands with #1572.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class RiftDrift {
    static final String TAG = "exile_frontier.rift_drift";
    static final String RIFT = "exile_frontier.rift";
    static final int REACH = 6, LIFT = 3, MOST = 6;
    static final double RISE = 0.04;
    /** What drifts: loose natural ground. */
    public static final TagKey<Block> DRIFTS = TagKey.create(Registries.BLOCK, ExileFrontier.id("rift_drifts"));

    private RiftDrift() {}

    /** Maybe lifts one loose block near the rift at {@code rift}. */
    static void lift(ServerLevel level, BlockPos rift, RandomSource random) {
        AABB round = new AABB(rift).inflate(REACH + 1, REACH + LIFT + 1, REACH + 1);
        if (level.getEntitiesOfClass(FallingBlockEntity.class, round, f -> f.getTags().contains(TAG)).size() >= MOST) return;
        int dx = random.nextInt(REACH * 2 + 1) - REACH, dz = random.nextInt(REACH * 2 + 1) - REACH;
        BlockPos.MutableBlockPos p = rift.mutable().move(dx, 2, dz);
        for (int d = 0; d < REACH + 2; d++, p.move(0, -1, 0)) {
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            if (!s.is(DRIFTS) || !level.getBlockState(p.above()).isAir()) return;
            FallingBlockEntity block = FallingBlockEntity.fall(level, p.immutable(), s);
            block.setNoGravity(true);
            block.addTag(TAG);
            block.getPersistentData().putLong(RIFT, rift.asLong());
            block.getPersistentData().putInt(RIFT + ".top", p.getY() + LIFT);
            block.setDeltaMovement(new Vec3(0, RISE, 0));
            return;
        }
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Pre e) {
        if (!(e.getEntity() instanceof FallingBlockEntity block) || !(block.level() instanceof ServerLevel level)
                || !block.getTags().contains(TAG)) return;
        BlockPos rift = BlockPos.of(block.getPersistentData().getLong(RIFT));
        if (level.isLoaded(rift) && Reach.behind(level.getBlockState(rift)).isEmpty()) {
            block.removeTag(TAG);
            block.setNoGravity(false);   // the rift is gone: it falls home
            return;
        }
        block.time = 1;                  // never times out while it hangs
        boolean rising = block.getY() < block.getPersistentData().getInt(RIFT + ".top");
        block.setDeltaMovement(new Vec3(0, rising ? RISE : 0, 0));
    }
}
