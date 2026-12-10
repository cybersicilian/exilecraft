package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_command.net.DefenceView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.fml.ModList;

/**
 * Exile Core's turrets as the post sees them (#1924): each one's card (whom it shoots first, whether it stands down,
 * whether its crate is fed) and rounds, setting a card, and the crates of fed turrets a hauler tops up. Every Core type
 * is named only inside a method that has checked Core is loaded, so Command still runs without it (no cards, no feeds).
 */
public final class CoreTurrets {
    private CoreTurrets() {
    }

    private static boolean present() {
        return ModList.get().isLoaded("exile_core");
    }

    /**
     * A fed turret's crate as a hauler sees it: where it stands, what the turret takes, the round it holds most of
     * (empty when it holds none, so whatever the stores have that the turret takes will do), and how many more it wants.
     */
    public record Feed(BlockPos turret, BlockPos crate, Predicate<ItemStack> accepts, ItemStack sample, int missing) {
        /** What a hauler takes from the stores for this crate. */
        public Predicate<ItemStack> wants() {
            ItemStack s = sample;
            return s.isEmpty() ? accepts : st -> ItemStack.isSameItemSameComponents(st, s);
        }
    }

    /** One turret as the post's card shows it; a turret some other mod made has no card ({@code card} false). */
    public static DefenceView.Gun gun(ServerLevel level, BlockPos pos) {
        if (present() && level.getBlockEntity(pos) instanceof com.cybersicilian.exile_core.defense.TurretBlockEntity be) {
            var s = be.settings();
            return new DefenceView.Gun(pos, com.cybersicilian.exile_core.defense.TurretBlock.rounds(level, pos), s.priority(),
                    s.stoodDown(), s.fed(), true);
        }
        return new DefenceView.Gun(pos, -1, Turrets.Priority.RAIDERS, false, false, false);
    }

    /** Sets a Core turret's card; false when there is none at {@code pos}. */
    public static boolean configure(ServerLevel level, BlockPos pos, Turrets.Priority priority, boolean stoodDown, boolean fed) {
        if (!present() || !(level.getBlockEntity(pos) instanceof com.cybersicilian.exile_core.defense.TurretBlockEntity be)) return false;
        be.configure(new com.cybersicilian.exile_core.defense.TurretBlockEntity.Settings(priority, stoodDown, fed));
        return true;
    }

    /** How long a spotter's call is shelled (#2983): a big cannon's few shots, then the spotter calls again. */
    public static final int FIRE_MISSION = 20 * 20;

    /**
     * A spotter's call (#2983): every Core fire control within a cannon's range of {@code spot} shells it for
     * {@link #FIRE_MISSION} ticks. How many took the call (none without Core, or with no cannon that reaches).
     */
    public static int shell(ServerLevel level, net.minecraft.world.phys.Vec3 spot) {
        if (!present()) return 0;
        int n = 0;
        for (BlockPos p : near(level, BlockPos.containing(spot), (int) Turrets.CANNON.range() + 2)) {
            if (level.getBlockEntity(p) instanceof com.cybersicilian.exile_core.defense.TurretBlockEntity be && be.call(spot, FIRE_MISSION)) n++;
        }
        return n;
    }

    /** The Core turrets among the loaded block entities within {@code range} of {@code center}, in chunk order. */
    public static List<BlockPos> near(ServerLevel level, BlockPos center, int range) {
        List<BlockPos> out = new ArrayList<>();
        if (!present()) return out;
        int r = (range >> 4) + 1, cx = center.getX() >> 4, cz = center.getZ() >> 4;
        double max = (double) range * range;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof com.cybersicilian.exile_core.defense.TurretBlockEntity && be.getBlockPos().distSqr(center) <= max) {
                        out.add(be.getBlockPos().immutable());
                    }
                }
            }
        }
        return out;
    }

    /** The crates of fed turrets within {@code range} of {@code center} that want rounds, nearest turret first. */
    public static List<Feed> feeds(ServerLevel level, BlockPos center, int range) {
        List<Feed> out = new ArrayList<>();
        if (!present()) return out;
        List<BlockPos> turrets = near(level, center, range);
        turrets.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(center)));
        for (BlockPos t : turrets) {
            com.cybersicilian.exile_core.defense.TurretBlock.feed(level, t)
                    .ifPresent(f -> out.add(new Feed(t, f.crate(), f.accepts(), f.sample(), f.missing())));
        }
        return out;
    }
}
