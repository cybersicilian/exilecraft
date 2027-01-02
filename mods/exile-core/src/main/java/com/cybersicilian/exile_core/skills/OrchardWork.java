package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.TreeWork;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.dtteam.dynamictrees.api.worldgen.LevelContext;
import com.dtteam.dynamictrees.block.fruit.Fruit;
import com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.dtteam.dynamictrees.item.Seed;
import com.dtteam.dynamictrees.systems.season.SeasonHelper;
import com.dtteam.dynamictrees.tree.TreeHelper;
import com.dtteam.dynamictrees.tree.species.Species;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Dynamic Trees adapter. Only entered when the mod is loaded. A single tended site follows each living trunk. */
final class OrchardWork {
    private OrchardWork() {}

    static boolean branch(BlockState s) {
        return TreeHelper.isBranch(s);
    }

    static boolean fruitSeed(ItemStack stack) {
        return stack.getItem() instanceof Seed seed && seed.getSpecies().hasFruits();
    }

    static boolean dormant(ServerLevel level, BlockPos pos) {
        Float season = SeasonHelper.getSeasonValue(LevelContext.create(level), pos);
        return season == null ? FieldMarks.winter(level) : season >= 3;
    }

    private static BlockPos root(PerkAction c) {
        BlockPos root = TreeWork.root(c.l, c.b);
        if (root == null || !c.l.hasChunkAt(root) || !TreeHelper.isRooty(c.l.getBlockState(root))
                || !branch(c.l.getBlockState(root.above(2)))) return null;
        return editable(c.p, root) && editable(c.p, root.above()) ? root : null;
    }

    private static boolean editable(ServerPlayer p, BlockPos pos) {
        return PerkAction.allowed(p, pos) && !Locks.keepsOut(p.serverLevel(), pos, p);
    }

    private static CompoundTag site(PerkAction c, BlockPos root) {
        var sites = FieldMarks.get(c.l);
        BlockPos base = root.above();
        var site = sites.sites.get(base.asLong());
        if (site != null) return site.getString("kind").equals("orchard")
                && Characters.is(c.p, site.getUUID("owner")) ? site : null;
        if (sites.sites.size() >= 4096) return null;
        site = new CompoundTag();
        site.putString("kind", "orchard");
        site.putUUID("owner", Characters.id(c.p));
        site.putLong("pos", base.asLong());
        site.putLong("end", Long.MAX_VALUE);
        sites.sites.put(base.asLong(), site);
        return site;
    }

    static boolean graft(PerkAction c, boolean twin) {
        BlockPos root = root(c);
        if (root == null || !(c.o.getItem() instanceof Seed seed)) return false;
        Species tree = TreeHelper.getExactSpecies(c.l, root), graft = seed.getSpecies();
        if (!tree.isValid() || tree == graft || !graft.hasFruits() || tree.getFamily() != graft.getFamily()) return false;
        var existing = FieldMarks.get(c.l).sites.get(root.above().asLong());
        if (existing != null && existing.getString("kind").equals("orchard")
                && !Characters.is(c.p, existing.getUUID("owner"))) return false;
        if (twin) {
            if (!tree.hasFruits()) return false;
            var site = site(c, root);
            if (site == null || site.contains("second")) return false;
            site.putString("second", BuiltInRegistries.ITEM.getKey(seed).toString());
            Direction side = c.face.getAxis().isHorizontal() ? c.face : c.p.getDirection().getOpposite();
            site.putString("side", side.getName());
            FieldMarks.get(c.l).setDirty();
        } else {
            if (!TreeWork.graft(c.l, root, c.o)) return false;
            if (existing != null && existing.getString("kind").equals("orchard")
                    && existing.getString("second").equals(BuiltInRegistries.ITEM.getKey(seed).toString())) {
                existing.remove("second");
                FieldMarks.get(c.l).setDirty();
            }
        }
        c.o.consume(1, c.p);
        Beats.beat(c.p, WorkBeat.SHEAR, "farm");
        c.h.hurtAndBreak(1, c.p, EquipmentSlot.MAINHAND);
        Cue.done(c.l, c.b);
        return true;
    }

    static boolean prune(PerkAction c) {
        BlockPos root = root(c);
        if (root == null || !TreeHelper.getExactSpecies(c.l, root).hasFruits()) return false;
        var site = site(c, root);
        if (site == null || site.getBoolean("pruned")) return false;
        site.putBoolean("pruned", true);
        FieldMarks.get(c.l).setDirty();
        Beats.beat(c.p, WorkBeat.SHEAR, "farm");
        c.h.hurtAndBreak(1, c.p, EquipmentSlot.MAINHAND);
        Cue.done(c.l, c.b);
        return true;
    }

    static boolean ripen(PerkAction c) {
        if (!(c.s.getBlock().getStateDefinition().getProperty("age") instanceof IntegerProperty age)) return false;
        int top = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
        if (c.s.getValue(age) >= top || !c.l.setBlockAndUpdate(c.b, c.s.setValue(age, top))) return false;
        c.h.consume(1, c.p);
        Cue.done(c.l, c.b);
        return true;
    }

    /** A pruning sets two extra buds once. A second graft sets a bud on its side per day in its own season. */
    static boolean tick(ServerLevel level, BlockPos base, CompoundTag site) {
        if (!branch(level.getBlockState(base)) || !TreeHelper.isRooty(level.getBlockState(base.below()))) return false;
        long now = level.getGameTime();
        if (now < site.getLong("visit")) return true;
        site.putLong("visit", now + 1200);
        if (!(Characters.awake(level.getServer(), site.getUUID("owner")) instanceof ServerPlayer owner)
                || owner.level() != level || !editable(owner, base)) return true;
        Species stock = TreeHelper.getExactSpecies(level, base.below());
        if (!stock.isValid()) return false;
        if (site.getBoolean("pruned") && !dormant(level, base)
                && setFruit(owner, base, stock, null, 2)) {
            site.remove("pruned");
            FieldMarks.get(level).setDirty();
        }
        if (site.contains("second") && now >= site.getLong("next")) {
            var id = ResourceLocation.tryParse(site.getString("second"));
            if (id != null && BuiltInRegistries.ITEM.get(id) instanceof Seed seed) {
                Species second = seed.getSpecies();
                var side = Direction.byName(site.getString("side"));
                if (second == stock || second.getFamily() != stock.getFamily()) {
                    site.remove("second");
                    FieldMarks.get(level).setDirty();
                } else if (setFruit(owner, base, second, side, 1)) {
                    site.putLong("next", now + 24000);
                    FieldMarks.get(level).setDirty();
                }
            }
        }
        return site.getBoolean("pruned") || site.contains("second");
    }

    private static boolean setFruit(ServerPlayer owner, BlockPos base, Species species, Direction side, int limit) {
        ServerLevel level = owner.serverLevel();
        boolean seasonal = SeasonHelper.getSeasonValue(LevelContext.create(level), base) != null;
        Fruit fruit = species.getFruits().stream().filter(f -> !seasonal || !f.isOutOfSeason(level, base))
                .findFirst().orElse(null);
        if (fruit == null) return false;
        int set = 0;
        for (var leaf : BlockPos.betweenClosed(base.offset(-5, 2, -5), base.offset(5, 12, 5))) {
            if (side != null && (leaf.getX() - base.getX()) * side.getStepX()
                    + (leaf.getZ() - base.getZ()) * side.getStepZ() <= 0) continue;
            if (!level.hasChunkAt(leaf) || !(level.getBlockState(leaf).getBlock() instanceof DynamicLeavesBlock leaves)
                    || leaves.getFamily(level.getBlockState(leaf), level, leaf) != species.getFamily()) continue;
            var at = leaf.below();
            if (!level.isEmptyBlock(at) || !editable(owner, at)) continue;
            var bud = fruit.getBlock().defaultBlockState().setValue(fruit.getAgeProperty(), 0);
            if (bud.canSurvive(level, at) && level.setBlockAndUpdate(at, bud) && ++set >= limit) break;
        }
        return set > 0;
    }
}
