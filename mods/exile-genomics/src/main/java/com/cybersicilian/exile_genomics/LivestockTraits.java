package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;

/**
 * What livestock genes do besides yield and twins (#316, {@link LivestockGenetics}), and the breeding pen.
 * <ul>
 *   <li><b>Temper:</b> a {@value #SKITTISH} animal shies from a player who comes within {@link #SHY_DISTANCE} blocks
 *   standing up (crouch to come near); a {@value #DOCILE} one never bolts when struck. Calm is vanilla.</li>
 *   <li><b>Hardiness:</b> where it dies counts. In a cold or freezing place an animal that isn't frost-hardy yields
 *   {@link #EXPOSED} of its drops; in a dry place one that isn't drought-hardy likewise ({@link #climate}).</li>
 *   <li><b>Shelter and water:</b> keeping spares what the genes don't. An animal with a roof over it
 *   ({@link #sheltered}) is not exposed to the cold, and one with water within {@value #WATER_REACH} blocks
 *   ({@link #watered}) is not exposed to the dry.</li>
 *   <li><b>Space:</b> a pen holds {@value #PEN_ROOM} grown livestock; with more than that within its reach, a pair
 *   that breeds by itself does not ({@link #crowded}). Hand breeding is never refused.</li>
 *   <li><b>Breeding pens</b> (Husbandry 20): animals that breed by themselves (fed at a trough, or by a machine's fake
 *   player) breed only in a pen: a feeding trough within {@link #PEN_REACH} blocks and a herder of Husbandry
 *   {@value #PEN_LEVEL} within {@link #HERDER_REACH}. A breeding a player makes by hand is never refused.</li>
 * </ul>
 * Manure is Core's ({@code body/continence/LivestockNightSoil}: fed livestock leave night soil; Rotational Grazing
 * manures the ground). Coat is read by the Breeder's Loupe only; its look waits on skins (#316).
 */
public final class LivestockTraits {
    public static final String SKITTISH = "skittish", DOCILE = "docile", FROST_HARDY = "frost_hardy", DROUGHT_HARDY = "drought_hardy";
    public static final float SHY_DISTANCE = 6.0F;
    public static final double EXPOSED = 0.75;
    public static final int PEN_LEVEL = 20, PEN_REACH = 8, HERDER_REACH = 48;
    /** Grown livestock a pen has room for, and how far an animal goes for water. */
    public static final int PEN_ROOM = 8, WATER_REACH = 6;
    static final ResourceLocation TROUGH = ResourceLocation.fromNamespaceAndPath("animal_feeding_trough", "feeding_trough");

    private LivestockTraits() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LivestockTraits::onPenBreeding);
    }

    /** Fits the animal's temper to its goals; called once each time it joins a level, after its genome is known. */
    public static void temper(Animal animal, GeneSet set, Genome genome) {
        if (set.has(genome, DOCILE)) animal.goalSelector.removeAllGoals(g -> g instanceof PanicGoal);
        if (set.has(genome, SKITTISH)) animal.goalSelector.addGoal(1, new AvoidEntityGoal<>(animal, Player.class,
                (LivingEntity e) -> !e.isCrouching(), SHY_DISTANCE, 1.0D, 1.3D, EntitySelector.NO_CREATIVE_OR_SPECTATOR::test));
    }

    /** The share of its drops an animal yields where it stands, by its hardiness and the place's climate. */
    static double climate(ServerLevel level, BlockPos pos, GeneSet set, Genome genome) {
        RoomClimate.Outdoor o = RoomClimates.outdoor(level, pos);
        return climate(RoomClimate.Warmth.of(o.tempC()), RoomClimate.Wetness.of(o.humidity()), set, genome);
    }

    /** As {@link #climate(ServerLevel, BlockPos, GeneSet, Genome)}, also honoring {@code husbandry.hardy_line} imprints. */
    static double harvestClimate(ServerLevel level, Entity entity, GeneSet set, Genome genome,
                                 @javax.annotation.Nullable Entity harvester) {
        RoomClimate.Outdoor o = RoomClimates.outdoor(level, entity.blockPosition());
        RoomClimate.Warmth w = RoomClimate.Warmth.of(o.tempC());
        RoomClimate.Wetness m = RoomClimate.Wetness.of(o.humidity());
        if (LivestockPerks.hardyInClimate(entity, w, m)) return 1.0;
        boolean cold = w == RoomClimate.Warmth.COLD || w == RoomClimate.Warmth.FREEZING;
        boolean dry = m == RoomClimate.Wetness.DRY;
        double kept = climate(w, m, set, genome, cold && sheltered(level, entity.blockPosition()),
                dry && watered(level, entity.blockPosition()));
        // A roof or water actually spared a loss. Innate hardiness and imprints alone don't count.
        if (harvester instanceof ServerPlayer player && (cold || dry) && kept > climate(w, m, set, genome)) {
            GameplayDiscovery.LIVESTOCK.record(player);
        }
        return kept;
    }

    public static double climate(RoomClimate.Warmth warmth, RoomClimate.Wetness wetness, GeneSet set, Genome genome) {
        return climate(warmth, wetness, set, genome, false, false);
    }

    /** As above for an animal that is kept: a roof spares it the cold, water in reach spares it the dry. */
    public static double climate(RoomClimate.Warmth warmth, RoomClimate.Wetness wetness, GeneSet set, Genome genome,
                                 boolean sheltered, boolean watered) {
        double f = 1;
        if ((warmth == RoomClimate.Warmth.COLD || warmth == RoomClimate.Warmth.FREEZING) && !sheltered && !set.has(genome, FROST_HARDY)) f *= EXPOSED;
        if (wetness == RoomClimate.Wetness.DRY && !watered && !set.has(genome, DROUGHT_HARDY)) f *= EXPOSED;
        return f;
    }

    /** Whether an animal standing at {@code pos} has a roof over it: a byre, a lean-to, a cave. */
    public static boolean sheltered(ServerLevel level, BlockPos pos) {
        return !level.canSeeSky(pos.above());
    }

    /** Whether water lies within {@link #WATER_REACH} blocks of {@code pos}, at its level or a step either way. */
    public static boolean watered(ServerLevel level, BlockPos pos) {
        return BlockPos.betweenClosedStream(pos.offset(-WATER_REACH, -1, -WATER_REACH), pos.offset(WATER_REACH, 1, WATER_REACH))
                .anyMatch(p -> level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER));
    }

    /** Whether the pen round {@code mob} is full: more than {@link #PEN_ROOM} grown livestock within its reach. */
    public static boolean crowded(ServerLevel level, Mob mob) {
        return level.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, mob.getBoundingBox().inflate(PEN_REACH, 3, PEN_REACH),
                x -> x.isAlive() && !x.isBaby() && x.getType().is(LivestockGenetics.LIVESTOCK)).size() > PEN_ROOM;
    }

    /** Whether {@code pos} is in a breeding pen's reach: a feeding trough within {@link #PEN_REACH} blocks. */
    public static boolean inPen(ServerLevel level, BlockPos pos) {
        Optional<Block> trough = BuiltInRegistries.BLOCK.getOptional(TROUGH).filter(b -> b != Blocks.AIR);
        if (trough.isEmpty()) return false;
        return BlockPos.betweenClosedStream(pos.offset(-PEN_REACH, -3, -PEN_REACH), pos.offset(PEN_REACH, 3, PEN_REACH))
                .anyMatch(p -> level.getBlockState(p).is(trough.get()));
    }

    /** Whether a player of Husbandry {@value #PEN_LEVEL} keeps the herd near {@code mob}. */
    public static boolean herded(ServerLevel level, Mob mob) {
        for (ServerPlayer p : level.players()) {
            if (p instanceof FakePlayer || p.isSpectator() || p.distanceToSqr(mob) > (double) HERDER_REACH * HERDER_REACH) continue;
            if (ExileSkills.level(p, Skill.HUSBANDRY) >= PEN_LEVEL) return true;
        }
        return false;
    }

    /** Self-bred livestock (no player's hand in it) breed only in a herded pen; refused, the pair rests as vanilla's do. */
    private static void onPenBreeding(BabyEntitySpawnEvent e) {
        Mob a = e.getParentA();
        if (a == null || !(a.level() instanceof ServerLevel level) || !LivestockGenetics.bred(a)) return;
        Player by = e.getCausedByPlayer();
        if (by != null && !(by instanceof FakePlayer)) return;
        if (!inPen(level, a.blockPosition()) || !herded(level, a) || crowded(level, a)) e.setCanceled(true);
    }
}
