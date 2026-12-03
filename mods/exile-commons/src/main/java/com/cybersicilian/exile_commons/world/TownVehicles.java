package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * Carts and barrows in town. <b>The yard:</b> each town parks its tier's vehicles ({@link #QUOTA}) once, on open ground
 * on one side of its centre, made of the wood that grows there. A yard is never refilled: a cart taken or broken is
 * gone, and only growing a tier brings the next ones. <b>The work:</b> a townsperson whose trade names a vehicle
 * ({@link Workplaces}' {@code "vehicle"}, the wheelbarrow) fetches the nearest free one from a yard at the work hour,
 * pushes it to work, and wheels it back after; a barrow left out near them is wheeled home too. Townsfolk only take
 * yard vehicles ({@link #YARD} on the entity), never a player's. Vehicles come from {@link Vehicles}, so with no
 * vehicle mod loaded none of this does anything.
 */
final class TownVehicles {
    /** On a yard vehicle: where it was parked, as a packed block position. */
    static final String YARD = "exile_commons:yard";
    /** On a yard vehicle: the town it belongs to. */
    static final String TOWN = "exile_commons:town";

    /** What each tier keeps in its yard, all told (a town that grows parks the difference). */
    static final Map<Tier, Map<VehicleKind, Integer>> QUOTA = new EnumMap<>(Map.of(
            Tier.HAMLET, quota(1, 1, 0, 0),
            Tier.VILLAGE, quota(2, 1, 1, 0),
            Tier.TOWN, quota(3, 2, 1, 1),
            Tier.CITY, quota(4, 2, 2, 1)));

    /** The yard lies this far from the centre, in blocks, within {@link #SPREAD} radians of its side. */
    private static final int NEAR = 7, FAR = 14;
    private static final double SPREAD = 1.2;
    private static final int TRIES = 16;
    /** A vehicle is not parked within this many blocks of a player, so none appears in view. */
    private static final double UNSEEN = 24;
    /** The yard sits on the town's ground: no higher or lower than this from the centre (so never on a roof). */
    private static final int LEVEL = 5;

    /** How far a townsperson looks for a free yard vehicle at the work hour, and for a stray one after. */
    private static final double FETCH = 32, STRAY = 8;
    /** Close enough to take the handles, or to call a vehicle home. */
    private static final double REACH = 2.5, HOME = 3;

    /** The wood of the trees that grow at a place, first match wins; oak where none does. */
    private record Grove(Predicate<Holder<Biome>> where, WoodType wood) {
        static Grove tag(TagKey<Biome> tag, WoodType wood) {
            return new Grove(b -> b.is(tag), wood);
        }

        static Grove biome(ResourceKey<Biome> key, WoodType wood) {
            return new Grove(b -> b.is(key), wood);
        }
    }

    private static final List<Grove> GROVES = List.of(
            Grove.biome(Biomes.MANGROVE_SWAMP, WoodType.MANGROVE),
            Grove.biome(Biomes.CHERRY_GROVE, WoodType.CHERRY),
            Grove.tag(Tags.Biomes.IS_JUNGLE, WoodType.JUNGLE),
            Grove.tag(Tags.Biomes.IS_SAVANNA, WoodType.ACACIA),
            Grove.tag(Tags.Biomes.IS_DRY_OVERWORLD, WoodType.ACACIA),
            Grove.tag(Tags.Biomes.IS_SPOOKY, WoodType.DARK_OAK),
            Grove.tag(Tags.Biomes.IS_BIRCH_FOREST, WoodType.BIRCH),
            Grove.tag(Tags.Biomes.IS_CONIFEROUS_TREE, WoodType.SPRUCE),
            Grove.tag(Tags.Biomes.IS_COLD_OVERWORLD, WoodType.SPRUCE));

    private TownVehicles() {}

    private static Map<VehicleKind, Integer> quota(int barrows, int handCarts, int supplyCarts, int animalCarts) {
        Map<VehicleKind, Integer> out = new EnumMap<>(VehicleKind.class);
        out.put(VehicleKind.WHEELBARROW, barrows);
        out.put(VehicleKind.HAND_CART, handCarts);
        out.put(VehicleKind.SUPPLY_CART, supplyCarts);
        out.put(VehicleKind.ANIMAL_CART, animalCarts);
        return out;
    }

    // ---- The yard ----

    /** Parks what the town's tier still owes its yard, where the ground is loaded, open and unwatched. */
    static void stock(ServerLevel level, SettlementData.Town town) {
        if (!Vehicles.available() || !level.isPositionEntityTicking(town.center)) return;
        Yards yards = Yards.get(level.getServer());
        Map<VehicleKind, Integer> want = QUOTA.getOrDefault(town.settlement.tier, Map.of());
        RandomSource random = level.getRandom();
        for (Map.Entry<VehicleKind, Integer> e : want.entrySet()) {
            VehicleKind kind = e.getKey();
            for (int n = yards.parked(town.settlement.id, kind); n < e.getValue(); n++) {
                Optional<Vec3> spot = spot(level, town, random);
                if (spot.isEmpty()) return; // the yard is full or watched: next minute
                Vec3 at = spot.get();
                float yaw = (float) Math.toDegrees(Math.atan2(at.x - town.center.getX() - 0.5, town.center.getZ() + 0.5 - at.z)); // nose to the centre
                Optional<Entity> parked = Vehicles.park(level, kind, wood(level, BlockPos.containing(at)), at, yaw);
                if (parked.isEmpty()) continue;
                CompoundTag data = parked.get().getPersistentData();
                data.putLong(YARD, BlockPos.containing(at).asLong());
                data.putUUID(TOWN, town.settlement.id);
                yards.count(town.settlement.id, kind);
            }
        }
    }

    /** Open ground on the yard's side of town: on the town's level, not on wood (a roof, a floor) or in water. */
    private static Optional<Vec3> spot(ServerLevel level, SettlementData.Town town, RandomSource random) {
        double side = Math.floorMod(town.settlement.id.getLeastSignificantBits(), 360L) * Mth.DEG_TO_RAD;
        for (int i = 0; i < TRIES; i++) {
            double a = side + (random.nextDouble() - 0.5) * SPREAD;
            double r = NEAR + random.nextDouble() * (FAR - NEAR);
            BlockPos column = town.center.offset(Mth.floor(Math.cos(a) * r), 0, Mth.floor(Math.sin(a) * r));
            if (!level.isPositionEntityTicking(column)) continue;
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (Math.abs(at.getY() - town.center.getY()) > LEVEL || !town.contains(level, at)) continue;
            BlockPos below = at.below();
            BlockState ground = level.getBlockState(below);
            if (!ground.isFaceSturdy(level, below, Direction.UP) || ground.is(BlockTags.MINEABLE_WITH_AXE)
                    || !level.getFluidState(at).isEmpty() || !level.getFluidState(below).isEmpty()) continue;
            Vec3 foot = Vec3.atBottomCenterOf(at);
            if (level.hasNearbyAlivePlayer(foot.x, foot.y, foot.z, UNSEEN)) continue;
            return Optional.of(foot);
        }
        return Optional.empty();
    }

    private static WoodType wood(ServerLevel level, BlockPos at) {
        Holder<Biome> biome = level.getBiome(at);
        return GROVES.stream().filter(g -> g.where().test(biome)).map(Grove::wood).findFirst().orElse(WoodType.OAK);
    }

    // ---- The work ----

    /**
     * Where {@code person} must walk for their trade's vehicle: to a free one at the work hour, home to its yard
     * after. Takes or lets go of the handles when they are there. Empty when they need go nowhere for it.
     */
    static Optional<BlockPos> errand(ServerLevel level, TownspersonEntity person, boolean working) {
        Optional<VehicleKind> kind = Workplaces.INSTANCE.vehicle(person.outfit()).filter(k -> k.byHand);
        if (kind.isEmpty() || !Vehicles.available()) return Optional.empty();
        Optional<Entity> drawn = Vehicles.drawing(person);
        if (drawn.isPresent()) {
            if (working) return Optional.empty();
            Optional<BlockPos> yard = yard(drawn.get());
            if (yard.isEmpty() || drawn.get().position().closerThan(Vec3.atBottomCenterOf(yard.get()), HOME)) {
                Vehicles.unhitch(person);
                return Optional.empty();
            }
            return yard;
        }
        Optional<Entity> free = working ? nearest(level, person, kind.get(), FETCH, v -> true)
                : nearest(level, person, kind.get(), STRAY, TownVehicles::stray);
        if (free.isEmpty()) return Optional.empty();
        if (person.distanceTo(free.get()) <= REACH) {
            Vehicles.hitch(free.get(), person);
            return Optional.empty();
        }
        return Optional.of(free.get().blockPosition());
    }

    /** The nearest parked yard vehicle of this kind, within {@code range}. */
    private static Optional<Entity> nearest(ServerLevel level, Entity person, VehicleKind kind, double range, Predicate<Entity> also) {
        return level.getEntities(person, person.getBoundingBox().inflate(range, 4, range),
                        e -> kind.entity.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())) && yard(e).isPresent()
                                && Vehicles.parked(e) && also.test(e))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(person)));
    }

    private static Optional<BlockPos> yard(Entity vehicle) {
        CompoundTag data = vehicle.getPersistentData();
        return data.contains(YARD) ? Optional.of(BlockPos.of(data.getLong(YARD))) : Optional.empty();
    }

    /** Left out, away from its yard. */
    private static boolean stray(Entity vehicle) {
        return yard(vehicle).map(y -> !vehicle.position().closerThan(Vec3.atBottomCenterOf(y), HOME)).orElse(false);
    }

    /** How many of each vehicle each town has parked, for good: the yard is stocked once per tier. */
    static final class Yards extends SavedData {
        private static final String NAME = "exile_commons_town_yards";
        private final Map<UUID, Map<VehicleKind, Integer>> parked = new HashMap<>();

        static Yards get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Yards::new, Yards::load, null), NAME);
        }

        int parked(UUID town, VehicleKind kind) {
            return parked.getOrDefault(town, Map.of()).getOrDefault(kind, 0);
        }

        void count(UUID town, VehicleKind kind) {
            parked.computeIfAbsent(town, t -> new EnumMap<>(VehicleKind.class)).merge(kind, 1, Integer::sum);
            setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            parked.forEach((town, kinds) -> {
                CompoundTag t = new CompoundTag();
                kinds.forEach((kind, n) -> t.putInt(kind.name(), n));
                tag.put(town.toString(), t);
            });
            return tag;
        }

        private static Yards load(CompoundTag tag, HolderLookup.Provider registries) {
            Yards yards = new Yards();
            for (String town : tag.getAllKeys()) {
                CompoundTag t = tag.getCompound(town);
                Map<VehicleKind, Integer> kinds = new EnumMap<>(VehicleKind.class);
                for (VehicleKind kind : VehicleKind.values()) {
                    if (t.contains(kind.name())) kinds.put(kind, t.getInt(kind.name()));
                }
                yards.parked.put(UUID.fromString(town), kinds);
            }
            return yards;
        }
    }
}
