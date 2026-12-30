package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts.District;
import com.cybersicilian.exile.rules.district.WoodlotPlan.Plant;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.CoreTrees;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Return a matching seed to a cut stump. The seed travels in the usual recoverable load. */
final class Planting extends DistrictJob {
    private final District lot;
    private final Plant tree;
    private final BlockPos from;
    private final ItemEntity drop;
    final BlockPos stump;
    private ItemStack seed = ItemStack.EMPTY;

    private Planting(District lot, Plant tree, BlockPos from, ItemEntity drop) {
        this.lot = lot;
        this.tree = tree;
        this.from = from;
        this.drop = drop;
        this.stump = BlockPos.of(tree.stump());
    }

    static boolean matches(Plant tree, ItemStack seed) {
        return !seed.isEmpty() && (tree.living() ? CoreTrees.matches(seed, tree.species())
                : Felling.sapling(tree.species()).filter(seed::is).isPresent());
    }

    static boolean plant(ServerLevel level, Plant tree, ItemStack seed) {
        var p = BlockPos.of(tree.stump());
        if (!level.hasChunkAt(p) || !level.isEmptyBlock(p) || !matches(tree, seed)) return false;
        if (tree.living()) return CoreTrees.plant(level, p, seed);
        var sapling = ((BlockItem) seed.getItem()).getBlock().defaultBlockState();
        return sapling.canSurvive(level, p) && level.setBlockAndUpdate(p, sapling);
    }

    private static boolean loose(ServerLevel level, District lot, ItemEntity e) {
        var pos = e.blockPosition();
        return e.isAlive() && !e.hasPickUpDelay() && e.getOwner() == null
                && lot.cells.contains(pos.getX(), pos.getZ()) && !CommonsBuilding.protectedGround(level, pos);
    }

    static Optional<DistrictJob> next(ServerLevel level, District lot, Home home, BlockPos worker) {
        if (lot.paused()) return Optional.empty();
        var open = lot.plantings().stream().sorted(Comparator.comparingDouble(t ->
                BlockPos.of(t.stump()).distSqr(worker))).toList();
        var sources = new java.util.HashMap<String, Optional<BlockPos>>();
        for (var tree : open) {
            var p = BlockPos.of(tree.stump());
            if (!level.hasChunkAt(p)) continue;
            if (!lot.cells.contains(p.getX(), p.getZ()) || !level.isEmptyBlock(p) || CommonsBuilding.protectedGround(level, p)) {
                if (lot.planted(tree)) CommonsDistricts.changed(level);
                continue;
            }
            if (Prospecting.skip(level, lot, p) || DistrictHand.claimed(lot, p)) continue;
            Predicate<ItemStack> wanted = seed -> matches(tree, seed);
            var fruit = level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(6),
                    e -> loose(level, lot, e) && wanted.test(e.getItem()) && !Prospecting.skip(level, lot, e.blockPosition()));
            if (!fruit.isEmpty()) {
                var drop = fruit.stream().min(Comparator.comparingDouble(e -> e.blockPosition().distSqr(worker))).orElseThrow();
                return Optional.of(new Planting(lot, tree, drop.blockPosition(), drop));
            }
            var key = (tree.living() ? "seed/" : "sapling/") + tree.species();
            var pile = sources.computeIfAbsent(key, ignored -> CrewDepot.tool(level, home, wanted));
            if (pile.isPresent() && !Prospecting.skip(level, lot, pile.get()))
                return Optional.of(new Planting(lot, tree, pile.get(), null));
        }
        return Optional.empty();
    }

    @Override BlockPos at() { return seed.isEmpty() ? from : stump; }
    @Override boolean wearsTool() { return false; }

    @Override Stroke stroke(ServerLevel level, PathfinderMob hand) {
        if (harvest == null || lot.paused() || !lot.plantings().contains(tree)
                || !lot.cells.contains(stump.getX(), stump.getZ()) || !level.hasChunkAt(stump)
                || CommonsBuilding.protectedGround(level, stump) || hand.distanceToSqr(at().getCenter()) > 16)
            return Stroke.NONE;
        if (seed.isEmpty()) {
            if (drop != null) {
                if (!loose(level, lot, drop) || hand.distanceToSqr(drop) > 16 || !matches(tree, drop.getItem())) return Stroke.NONE;
                var stack = drop.getItem().copy();
                seed = stack.split(1);
                if (stack.isEmpty()) drop.discard();
                else drop.setItem(stack);
            } else {
                seed = CoreStores.takePublic(level, from, 0, s -> matches(tree, s), 1, false);
            }
            if (seed.isEmpty()) return Stroke.NONE;
            harvest.pack.add(seed);
            return Stroke.MORE;
        }
        if (!plant(level, tree, seed)) {
            Prospecting.failed(level, lot, stump);
            return Stroke.NONE;
        }
        harvest.pack.remove(seed);
        seed.shrink(1);
        lot.planted(tree);
        CommonsDistricts.changed(level);
        return Stroke.LAST;
    }
}
