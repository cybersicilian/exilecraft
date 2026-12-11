package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_core.vehicle.Groves;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * Carts and barrows in town. <b>The yard:</b> each town parks its tier's vehicles ({@link #QUOTA}) once, on open ground
 * on one side of its centre, made of the wood that grows there ({@link Groves}). A yard is never refilled: a cart taken or broken is
 * gone, and only growing a tier brings the next ones. <b>The work:</b> a townsperson whose trade names a vehicle
 * ({@link Workplaces}' {@code "vehicle"}, the wheelbarrow) fetches the nearest free one from a yard at the work hour,
 * pushes it to work, and wheels it back after; a barrow left out near them is wheeled home too. Townsfolk only take
 * yard vehicles ({@link #YARD} on the entity), never a player's. <b>Theft:</b> breaking a yard vehicle, or drawing one
 * off the town's ground, is theft from the town (#1860, Commons {@code law/YardTheft}, through {@link #townOf} and
 * {@link #unyard}). Vehicles come from {@link Vehicles}, so with no vehicle mod loaded none of this does anything.
 */
public final class TownVehicles {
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
                markYard(parked.get(), town.settlement.id, BlockPos.containing(at));
                yards.count(town.settlement.id, kind);
                if (!kind.byHand) parkDraftHorse(level, town, at, yaw);
            }
        }
    }

    /** Parks one tame, accustomed draft horse beside the yard for supply/animal carts if the town has none nearby (#1859). */
    private static void parkDraftHorse(ServerLevel level, SettlementData.Town town, Vec3 near, float yaw) {
        boolean hasOne = !level.getEntitiesOfClass(net.minecraft.world.entity.animal.horse.AbstractHorse.class,
                new net.minecraft.world.phys.AABB(BlockPos.containing(near)).inflate(24, 6, 24),
                h -> h.isAlive() && h.isTamed() && h.getPersistentData().hasUUID(TOWN)).isEmpty();
        if (hasOne) return;
        net.minecraft.world.entity.animal.horse.Horse horse = net.minecraft.world.entity.EntityType.HORSE.create(level);
        if (horse == null) return;
        horse.moveTo(near.x + 2.0, near.y, near.z, yaw, 0.0F);
        if (!level.noCollision(horse)) return;
        horse.setTamed(true);
        horse.setPersistenceRequired();
        horse.getPersistentData().putUUID(TOWN, town.settlement.id);
        Vehicles.accustom(horse);
        level.addFreshEntity(horse);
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

    /** The wood of the trees that grow at a place ({@link Groves}). */
    static WoodType wood(ServerLevel level, BlockPos at) {
        return Groves.wood(level.getBiome(at));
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

    /** Nearest free parked yard vehicle of {@code kind} within {@code range}, for Command's {@code CartRun} (#1859). */
    public static Optional<Entity> findYardVehicle(ServerLevel level, Entity near, VehicleKind kind, double range) {
        if (!Vehicles.available()) return Optional.empty();
        return nearest(level, near, kind, range, v -> true);
    }

    /** Where a yard vehicle belongs when parked back at the yard (#1859). */
    public static Optional<BlockPos> yardOf(Entity vehicle) {
        return yard(vehicle);
    }

    /** Nearest free tame draft animal (horse/donkey/mule) owned by the town within {@code range} (#1859). */
    public static Optional<net.minecraft.world.entity.animal.horse.AbstractHorse> findDraftAnimal(
            ServerLevel level, Entity near, double range) {
        return level.getEntitiesOfClass(net.minecraft.world.entity.animal.horse.AbstractHorse.class,
                        near.getBoundingBox().inflate(range, 6, range),
                        h -> h.isAlive() && !h.isBaby() && h.isTamed() && !h.isVehicle()
                                && Vehicles.drawing(h).isEmpty())
                .stream()
                .min(Comparator.comparingDouble(h -> h.distanceToSqr(near)));
    }

    /**
     * Centre of a land-linked neighbour town in the same dimension, for supply-cart deliveries between towns (#1859).
     */
    public static Optional<BlockPos> linkedTownCenter(ServerLevel level, BlockPos from) {
        SettlementData data = SettlementData.get(level.getServer());
        Optional<SettlementData.Town> home = data.townAt(level, from);
        if (home.isEmpty()) return Optional.empty();
        UUID self = home.get().settlement.id;
        String dim = level.dimension().location().toString();
        return TownLinks.linksOf(data, self).stream()
                .filter(l -> !l.sea)
                .map(l -> self.equals(l.a) ? l.b : l.a)
                .map(data::town)
                .flatMap(Optional::stream)
                .filter(t -> dim.equals(t.dimension))
                .min(Comparator.comparingDouble(t -> t.center.distSqr(from)))
                .map(t -> t.center);
    }

    /** The nearest parked yard vehicle of this kind, within {@code range}. */
    private static Optional<Entity> nearest(ServerLevel level, Entity person, VehicleKind kind, double range, Predicate<Entity> also) {
        return level.getEntities(person, person.getBoundingBox().inflate(range, 4, range),
                        e -> kind.entity.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())) && yard(e).isPresent()
                                && Vehicles.parked(e) && also.test(e))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(person)));
    }

    /** Marks {@code vehicle} as {@code town}'s, parked in its yard at {@code yard}. */
    public static void markYard(Entity vehicle, UUID town, BlockPos yard) {
        CompoundTag data = vehicle.getPersistentData();
        data.putLong(YARD, yard.asLong());
        data.putUUID(TOWN, town);
    }

    /** The town a yard vehicle belongs to; empty for anything no yard parked (a player's own cart) or one stolen. */
    public static Optional<UUID> townOf(Entity vehicle) {
        CompoundTag data = vehicle.getPersistentData();
        return data.contains(YARD) && data.hasUUID(TOWN) ? Optional.of(data.getUUID(TOWN)) : Optional.empty();
    }

    /** Takes a stolen vehicle off its yard: townsfolk no longer fetch it, and it is stolen only once. */
    public static void unyard(Entity vehicle) {
        vehicle.getPersistentData().remove(YARD);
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
