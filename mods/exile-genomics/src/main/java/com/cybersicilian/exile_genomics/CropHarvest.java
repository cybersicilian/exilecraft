package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.genome.Breeding;
import com.cybersicilian.exile.rules.genome.Gene;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.ExileFood;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * A crop's drops follow its genes (#54). A global loot modifier, so every way of harvesting agrees: breaking it,
 * RightClickHarvest (which builds drops from the loot table and replants), Create's harvesters.
 * <ul>
 *   <li><b>Yield.</b> A ripe crop's produce is multiplied by its yield stat (with hybrid vigor); a clonal crop's
 *   produce is its seed, so that too.</li>
 *   <li><b>Seed.</b> Each seed of a ripe seed crop is a child of the crop and a pollen donor: one of the
 *   same-species crops beside it (north, south, east, west), or itself when it stands alone. Plant two true-bred lines
 *   in a checkerboard and every seed is their hybrid. A clonal crop's seed is the crop itself. An unripe crop gives
 *   back the seed it was grown from.</li>
 *   <li><b>Replant.</b> The crop left standing (RightClickHarvest keeps it, at age 0) grows on from the first seed,
 *   the one RightClickHarvest takes back, so replanting a hybrid does not keep the hybrid.</li>
 *   <li><b>Flavor.</b> A ripe crop showing the savoury flavor gene stamps its produce savoury (Exile Core's
 *   {@code exile_core:savoury}), which grades a dish of it higher (#1014).</li>
 *   <li><b>Mutation.</b> A ripe seed crop beside a crop of another species may also give a seed of a third
 *   ({@link CropMutations}, #1013).</li>
 *   <li><b>Keeping a line.</b> At Farming {@value CropPerks#KEEPER_LEVEL} a crop the player harvests by hand that was
 *   pollinated by its own genome (by itself, or a field of the same hybrid) gives seed that copies it exactly instead of
 *   segregating, so a hybrid line is kept from one sowing to the next ({@link Hands#keepsLine}, #1015).</li>
 *   <li><b>Farming XP.</b> The first harvest of each true-bred line that isn't wild pays Farming XP.</li>
 * </ul>
 */
public final class CropHarvest extends LootModifier {
    public static final MapCodec<CropHarvest> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, CropHarvest::new));
    /** Farming XP for a player's first harvest of a new true-bred line. */
    static final double TRUE_LINE_XP = 40;

    public CropHarvest(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        BlockState state = ctx.getParamOrNull(LootContextParams.BLOCK_STATE);
        Vec3 origin = ctx.getParamOrNull(LootContextParams.ORIGIN);
        if (state == null || origin == null || !CropGenetics.bred(ctx.getLevel(), state)) return loot;
        ServerLevel level = ctx.getLevel();
        BlockPos pos = BlockPos.containing(origin);
        Optional<GeneSet> set = CropGenetics.set(level);
        Optional<Genome> genome = CropGenetics.genomeAt(level, pos, state);
        if (set.isEmpty() || genome.isEmpty()) return loot;
        Item seed = CropGenetics.seedItem(level, pos, state);
        boolean mature = CropGenetics.mature(state);
        Hands hands = mature && ctx.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer bp
                ? new Hands(CropPerks.backcrosses(bp), CropPerks.keepsLines(bp)) : Hands.OPEN;
        Result r = harvest(set.get(), genome.get(), mature, CropGenetics.clonal(seed), seed, CropPerks.fathers(level, pos, state),
                loot, level.random, hands);
        if (mature && set.get().has(genome.get(), CropGenetics.SAVOURY))   // savoury produce grades a dish higher (#1014)
            for (ItemStack s : r.loot())
                if (!s.is(seed) || CropGenetics.clonal(seed)) s.set(ExileFood.SAVOURY.get(), net.minecraft.util.Unit.INSTANCE);
        PlantedGenes.clearPollen(level, pos);   // hand-brushed pollen serves one harvest
        r.firstSeed().ifPresent(g -> PlantedGenes.put(level, pos, g));
        if (mature && !CropGenetics.clonal(seed))   // beside another species, a seed of a third (#1013)
            CropMutations.roll(level, pos, set.get(), genome.get(), CropMutations.table(level), CropGenetics.random(level.random))
                    .ifPresent(r.loot()::add);
        if (mature) PinnedPackets.harvested(level, pos, state, seed, r.loot());   // a pinned packet replants it
        if (mature && ctx.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p && !(p instanceof FakePlayer))
            payTrueLine(p, set.get(), genome.get());
        return r.loot();
    }

    /** The drops, and the genome of the first seed among them (the one a replanting harvester takes back). */
    record Result(ObjectArrayList<ItemStack> loot, Optional<Genome> firstSeed) {}

    /**
     * What the harvesting hand brings to a cross: Farming's Backcross perk, and the Farming
     * {@value CropPerks#KEEPER_LEVEL} unlock that keeps a self-pollinated line exactly. {@link #OPEN} for machines.
     */
    record Hands(boolean backcross, boolean keepsLine) {
        static final Hands OPEN = new Hands(false, false);
    }

    /** What {@link #doApply} drops, apart from the world: the crop, its donors and the loot table's drops. */
    static Result harvest(GeneSet set, Genome crop, boolean mature, boolean clonal, Item seed, List<Genome> donors,
                          List<ItemStack> loot, RandomSource randomSource) {
        return harvest(set, crop, mature, clonal, seed, donors, loot, randomSource, Hands.OPEN);
    }

    /** As above, with the harvesting hand's perks ({@link Hands}). */
    static Result harvest(GeneSet set, Genome crop, boolean mature, boolean clonal, Item seed, List<Genome> donors,
                          List<ItemStack> loot, RandomSource randomSource, Hands hands) {
        RandomGenerator random = CropGenetics.random(randomSource);
        double yield = mature ? set.stat(crop, CropGenetics.YIELD) : 1;
        ObjectArrayList<ItemStack> out = new ObjectArrayList<>();
        Map<Genome, Integer> seeds = new LinkedHashMap<>();
        for (ItemStack stack : loot) {
            if (!stack.is(seed)) {
                int n = mature ? CropGenetics.stochastic(stack.getCount() * yield, randomSource) : stack.getCount();
                if (n > 0) out.add(stack.copyWithCount(n));
                continue;
            }
            int n = clonal && mature ? CropGenetics.stochastic(stack.getCount() * yield, randomSource) : stack.getCount();
            for (int i = 0; i < n; i++) {
                Genome child = clonal || !mature ? crop : child(set, crop, donor(crop, donors, random), random, hands);
                seeds.merge(child, 1, Integer::sum);
            }
        }
        List<ItemStack> seedStacks = new ArrayList<>();
        seeds.forEach((g, n) -> seedStacks.add(CropGenetics.withGenome(new ItemStack(seed, n), g)));
        Optional<Genome> first = seeds.keySet().stream().findFirst();
        // Seeds first, so a replanting harvester takes back the first child.
        ObjectArrayList<ItemStack> ordered = new ObjectArrayList<>(seedStacks);
        ordered.addAll(out);
        return new Result(ordered, mature && !clonal ? first : Optional.empty());
    }

    /**
     * One seed's genome: the parents' offspring; under Backcross the true-bred father's own line; for a line keeper, the
     * crop itself when its father carries the same genes.
     */
    static Genome child(GeneSet set, Genome crop, Genome father, RandomGenerator random, Hands hands) {
        if (hands.keepsLine() && father.genes().equals(crop.genes()))
            return crop.locked().isPresent() || father.locked().isEmpty() ? crop : crop.lock(father.locked().get());
        if (!hands.backcross() || !CropPerks.backcross(set, crop, father))
            return Breeding.offspring(set, crop, father, random);
        var locked = crop.locked().flatMap(set::gene);
        if (locked.isEmpty()) return father;
        var gene = locked.get();
        var pair = set.pair(crop, gene);
        Genome result = father.with(gene.id(), pair).lock(gene.id());
        return pair.equals(set.pair(father, gene)) ? result : result.unnamed();
    }

    static Genome donor(Genome crop, List<Genome> donors, RandomGenerator random) {
        return donors.isEmpty() ? crop : donors.get(random.nextInt(donors.size()));
    }

    /** The genomes of the same-species crops beside {@code pos}: its pollen donors. */
    static List<Genome> donors(ServerLevel level, BlockPos pos, BlockState state) {
        List<Genome> out = new ArrayList<>(4);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            BlockState ns = level.getBlockState(n);
            if (ns.is(state.getBlock())) CropGenetics.genomeAt(level, n, ns).ifPresent(out::add);
        }
        return out;
    }

    static boolean wild(GeneSet set, Genome g) {
        for (Gene gene : set.genesFor(g.species())) if (!set.pair(g, gene).first().equals(gene.wild().id())) return false;
        return true;
    }

    static void payTrueLine(ServerPlayer p, GeneSet set, Genome g) {
        if (!set.trueBred(g) || wild(set, g)) return;
        StringBuilder key = new StringBuilder("genomics:line:").append(g.species());
        for (Gene gene : set.genesFor(g.species())) key.append(':').append(set.pair(g, gene).first());
        String k = key.toString();
        if (!ExileXp.of(p).progress().seen(k)) ExileXp.awardFirst(p, Skill.FARMING, TRUE_LINE_XP, k);
    }
}
