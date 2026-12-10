package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VaultBlock;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultConfig;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A boss's reward vault (#1482; docs/progression/design-calls-vanilla-systems.md item 5, "each player claims their
 * own"): vanilla's vault block, set down where the fight ended, opened by the act's key and rolling the boss's reward
 * table ({@code exile_frontier:vaults/<boss>}, a {@code minecraft:vault} table) once for each player who turns a key in
 * it. Lootr stays for chests; the vault is the reward at the end. The boss drops one key per fighter
 * ({@code exile_frontier:fighters}), so a group each claims one roll.
 *
 * <p>Each fall sets a fresh vault: one already standing near (a refight's, the Recurrence's) is set again in place, so
 * its list of who has claimed starts over rather than a second vault joining it.
 */
public final class BossVault {
    /** How far from where the boss fell a vault may stand: across, below and above. */
    private static final int ACROSS = 3;
    private static final int DOWN = 4;
    private static final int UP = 1;
    /** Vanilla's trial-chamber ranges: the vault wakes for a player this near and sleeps once they pass the second. */
    private static final double WAKES = 4.0;
    private static final double SLEEPS = 4.5;
    /** How far it looks for a player to turn its front to. */
    private static final double FACES = 32.0;

    private BossVault() {
    }

    /** The boss's vault table, {@code exile_frontier:vaults/<boss>}. */
    public static ResourceKey<LootTable> table(String boss) {
        return ResourceKey.create(Registries.LOOT_TABLE, ExileFrontier.id("vaults/" + boss));
    }

    /**
     * Sets a vault down near {@code near} on a solid floor, its front to the nearest player (else {@code otherwise}),
     * opened by {@code key} for one roll of {@code loot} per player. Returns where it stands, or null if there was no
     * floor for it.
     */
    public static @Nullable BlockPos place(ServerLevel level, BlockPos near, Direction otherwise,
                                           ResourceKey<LootTable> loot, ItemStack key) {
        BlockPos at = spot(level, near);
        if (at == null) return null;
        if (level.getBlockState(at).is(Blocks.VAULT)) {
            level.removeBlock(at, false); // a fresh vault, a fresh list of who has claimed
        }
        BlockState vault = Blocks.VAULT.defaultBlockState().setValue(VaultBlock.FACING, facing(level, at, otherwise));
        level.setBlock(at, vault, Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof VaultBlockEntity entity) {
            entity.setConfig(new VaultConfig(loot, WAKES, SLEEPS, key.copy(), Optional.empty()));
            entity.setChanged();
        }
        return at;
    }

    /** A vault already standing near, else the open spot on a solid floor nearest {@code near}. */
    private static @Nullable BlockPos spot(ServerLevel level, BlockPos near) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(near.offset(-ACROSS, -DOWN, -ACROSS), near.offset(ACROSS, UP, ACROSS))) {
            if (level.getBlockState(p).is(Blocks.VAULT)) return p.immutable();
            double d = p.distSqr(near);
            if (d < bestDistance && open(level, p)) {
                bestDistance = d;
                best = p.immutable();
            }
        }
        return best;
    }

    /** Air or a plant, dry, on a floor it can stand on, and nobody standing in it. */
    private static boolean open(ServerLevel level, BlockPos p) {
        BlockState state = level.getBlockState(p);
        BlockPos below = p.below();
        return state.canBeReplaced() && state.getFluidState().isEmpty()
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && level.getEntitiesOfClass(Player.class, new AABB(p)).isEmpty();
    }

    /** Its front to the nearest player, seen from above, as a vault placed by hand faces whoever set it. */
    private static Direction facing(ServerLevel level, BlockPos at, Direction otherwise) {
        Vec3 centre = Vec3.atCenterOf(at);
        Player near = level.getNearestPlayer(centre.x, centre.y, centre.z, FACES, false);
        if (near == null) return otherwise;
        double dx = near.getX() - centre.x;
        double dz = near.getZ() - centre.z;
        return dx * dx + dz * dz < 1.0E-4 ? otherwise : Direction.getNearest(dx, 0.0, dz);
    }
}
