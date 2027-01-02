package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.AllelePair;
import com.cybersicilian.exile.rules.genome.Breeding;
import com.cybersicilian.exile.rules.genome.Gene;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile.rules.genome.Landrace;
import com.cybersicilian.exile_core.alchemy.ReagentDraughts;
import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Livestock on the one genome (#316, #54). Every animal in {@code #exile_core:livestock} carries a genome of the
 * {@code exile_genomics:livestock} kind ({@code data/exile_genomics/exile_genomics/kind/livestock.json}); its species is
 * its entity type id.
 * <ul>
 *   <li><b>Where genes come from:</b> an animal with none (spawned wild, from an egg, from an old world) is a landrace
 *   of the place it first stands, rolled once, as gene-less seed is ({@link Landrace}).</li>
 *   <li><b>Breeding:</b> the calf takes one allele of each gene from each parent ({@link Breeding#offspring}); a
 *   crocus draught on a parent (#1012, {@link ReagentDraughts#EXTRA_MUTATIONS}) adds one random allele per dose.</li>
 *   <li><b>What genes do now:</b> {@value #YIELD} scales what the animal drops at death (meat, hide, wool, feathers);
 *   the {@value #TWINS} trait (a fecund mother) gives a second young one time in {@link #TWIN_CHANCE}. Temper and
 *   hardiness act through {@link LivestockTraits}, as do breeding pens; coat is read by the Breeder's Loupe only.</li>
 * </ul>
 */
public final class LivestockGenetics {
    public static final ResourceKey<GenomeKind> KIND =
            ResourceKey.create(GenomeKind.REGISTRY, ResourceLocation.fromNamespaceAndPath(ExileGenomics.MODID, "livestock"));
    public static final TagKey<EntityType<?>> LIVESTOCK =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("exile_core", "livestock"));
    public static final String YIELD = "yield", TWINS = "twins";
    /** A fecund mother's chance of a second young one: one birth in four. */
    public static final double TWIN_CHANCE = 0.25;
    /** The attachment's empty value: an animal whose genome reads this has none yet. */
    static final Genome NONE = new Genome("", Map.of());

    static Supplier<AttachmentType<Genome>> type;

    private LivestockGenetics() {}

    static void init() {
        com.cybersicilian.exile_core.skills.StockHandling.installLines(mob ->
                stored(mob).flatMap(Genome::line).orElseGet(() -> mob.getType().getDescription().getString()));
        NeoForge.EVENT_BUS.addListener(LivestockGenetics::onJoin);
        NeoForge.EVENT_BUS.addListener(LivestockGenetics::onBaby);
        NeoForge.EVENT_BUS.addListener(LivestockGenetics::onDrops);
        LivestockTraits.init();   // the breeding pen
    }

    /** Whether {@code entity} carries livestock genes: an animal in {@code #exile_core:livestock}, with the kind in data. */
    public static boolean bred(Entity entity) {
        return entity instanceof Animal && entity.getType().is(LIVESTOCK) && set(entity.level().registryAccess()).isPresent();
    }

    public static Optional<GeneSet> set(net.minecraft.core.RegistryAccess access) {
        return GenomeKind.get(access, KIND).map(GenomeKind::set);
    }

    public static String species(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
    }

    /** The genome recorded on {@code entity}; empty when it has none yet (or is no livestock). */
    public static Optional<Genome> stored(Entity entity) {
        if (type == null || !entity.hasData(type.get())) return Optional.empty();
        Genome g = entity.getData(type.get());
        return g.species().isEmpty() ? Optional.empty() : Optional.of(g);
    }

    public static void put(Entity entity, Genome genome) {
        entity.setData(type.get(), genome);
    }

    /** The genome of a living animal: the one recorded, else a landrace of where it stands, rolled now and recorded. */
    public static Optional<Genome> genome(ServerLevel level, Entity entity) {
        if (!bred(entity)) return Optional.empty();
        Optional<Genome> s = stored(entity).filter(g -> g.species().equals(species(entity)));
        if (s.isPresent()) return s;
        GenomeKind kind = GenomeKind.get(level.registryAccess(), KIND).orElseThrow();
        Genome rolled = Landrace.roll(kind.set(), species(entity), kind.weightsFor(RoomClimates.outdoor(level, entity.blockPosition())),
                CropGenetics.random(level.random));
        put(entity, rolled);
        return Optional.of(rolled);
    }

    /**
     * The young of {@code mother} and {@code father}: their cross, of the young one's own species, with {@code extra}
     * random alleles from a crocus draught. Recorded on {@code young}; returns the genome.
     */
    public static Optional<Genome> bred(ServerLevel level, Entity mother, Entity father, Entity young, int extra) {
        return bred(level, mother, father, young, extra, null);
    }

    /**
     * As {@link #bred(ServerLevel, Entity, Entity, Entity, int)}, applying Stockbreeder perks
     * ({@link LivestockPerks}) when {@code breeder} bred the pair by hand.
     */
    public static Optional<Genome> bred(ServerLevel level, Entity mother, Entity father, Entity young, int extra,
                                        @javax.annotation.Nullable net.minecraft.world.entity.player.Player breeder) {
        Optional<GeneSet> set = set(level.registryAccess());
        if (set.isEmpty() || !bred(young)) return Optional.empty();
        Optional<Genome> m = genome(level, mother), f = genome(level, father);
        if (m.isEmpty() || f.isEmpty()) return Optional.empty();
        Genome cross = Breeding.offspring(set.get(), m.get(), f.get(), CropGenetics.random(level.random));
        Genome child = mutate(set.get(), new Genome(species(young), cross.genes(), cross.line(), cross.locked()), extra, level);
        child = LivestockPerks.applyBreeding(level, breeder, set.get(), mother, m.get(), father, f.get(), young, child);
        put(young, child);
        return Optional.of(child);
    }

    /** {@code times} times, one allele of a random gene becomes a random allele of that gene. */
    static Genome mutate(GeneSet set, Genome genome, int times, ServerLevel level) {
        List<Gene> active = set.genesFor(genome.species());
        if (times <= 0 || active.isEmpty()) return genome;
        Map<String, AllelePair> genes = new HashMap<>(genome.genes());
        for (int i = 0; i < times; i++) {
            Gene g = active.get(level.random.nextInt(active.size()));
            if (genome.locked().filter(g.id()::equals).isPresent()) continue;
            String allele = g.alleles().get(level.random.nextInt(g.alleles().size())).id();
            AllelePair p = set.pair(genome, g);
            genes.put(g.id(), level.random.nextBoolean() ? AllelePair.of(allele, p.second()) : AllelePair.of(p.first(), allele));
        }
        return new Genome(genome.species(), genes, genome.line(), genome.locked());
    }

    /** A breeding of this tick: a young one another rule adds beside it (Husbandry's twin passive) is of the same cross. */
    private record Birth(ResourceKey<net.minecraft.world.level.Level> dimension, long tick, BlockPos at, UUID mother, UUID father, int extra) {}
    private static final List<Birth> THIS_TICK = new ArrayList<>();

    /**
     * An animal without genes rolls them, unless it is a young one born beside a breeding of this tick, which takes that
     * cross; every one then takes its temper's goals ({@link LivestockTraits#temper}).
     */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof Animal animal) || !bred(animal)) return;
        if (stored(animal).isEmpty() && animal.isBaby()) {
            long now = level.getGameTime();
            for (Birth b : THIS_TICK) {
                if (b.tick() != now || !b.dimension().equals(level.dimension()) || b.at().distSqr(animal.blockPosition()) > 9) continue;
                Entity mother = level.getEntity(b.mother()), father = level.getEntity(b.father());
                if (mother != null && father != null && bred(level, mother, father, animal, b.extra()).isPresent()) break;
            }
        }
        Optional<GeneSet> set = set(level.registryAccess());
        genome(level, animal).ifPresent(g -> set.ifPresent(s -> LivestockTraits.temper(animal, s, g)));
    }

    private static void onBaby(BabyEntitySpawnEvent e) {
        AgeableMob child = e.getChild();
        Mob a = e.getParentA(), b = e.getParentB();
        if (child == null || a == null || b == null || !(a.level() instanceof ServerLevel level)) return;
        int extra = child.getPersistentData().getInt(ReagentDraughts.EXTRA_MUTATIONS);
        Optional<Genome> young = bred(level, a, b, child, extra, e.getCausedByPlayer());
        if (young.isPresent() && e.getCausedByPlayer() instanceof ServerPlayer breeder
                && LivestockTraits.sheltered(level, a.blockPosition()) && LivestockTraits.watered(level, a.blockPosition())) {
            GameplayDiscovery.LIVESTOCK.record(breeder);
        }
        long now = level.getGameTime();
        THIS_TICK.removeIf(r -> r.tick() != now);
        if (young.isPresent()) THIS_TICK.add(new Birth(level.dimension(), now, a.blockPosition(), a.getUUID(), b.getUUID(), extra));
        Optional<GeneSet> set = set(level.registryAccess());
        Optional<Genome> mother = stored(a);
        if (young.isEmpty() || set.isEmpty() || mother.isEmpty() || !set.get().has(mother.get(), TWINS)) return;
        if (level.random.nextDouble() >= TWIN_CHANCE || !(a instanceof Animal animal) || !(b instanceof AgeableMob mate)) return;
        AgeableMob twin = animal.getBreedOffspring(level, mate);
        if (twin == null) return;
        twin.setBaby(true);
        twin.moveTo(a.getX(), a.getY(), a.getZ(), 0.0F, 0.0F);
        bred(level, a, b, twin, extra, e.getCausedByPlayer());   // its own draw from the same parents, recorded before it joins
        com.cybersicilian.exile_core.skills.StockHandling.inherit(twin,a,b,e.getCausedByPlayer());
        level.addFreshEntityWithPassengers(twin);
    }

    /**
     * A bountiful animal drops more of everything it drops, a meagre one less, and one exposed to a climate it isn't
     * hardy to less again ({@link LivestockTraits#climate}); each stack is rounded at random.
     */
    private static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level) || e.getEntity().isBaby()) return;
        Optional<GeneSet> set = set(level.registryAccess());
        Optional<Genome> g = stored(e.getEntity());
        if (set.isEmpty() || g.isEmpty()) return;
        double yield = set.get().stat(g.get(), YIELD)
                * LivestockTraits.harvestClimate(level, e.getEntity(), set.get(), g.get(), e.getSource().getEntity());
        if (Math.abs(yield - 1) < 1e-6) return;
        List<ItemEntity> drops = List.copyOf(e.getDrops());
        for (ItemEntity drop : drops) {
            ItemStack stack = drop.getItem();
            int n = Math.min(stack.getMaxStackSize(), CropGenetics.stochastic(stack.getCount() * yield, level.random));
            if (n <= 0) e.getDrops().remove(drop);
            else stack.setCount(n);
        }
    }
}
