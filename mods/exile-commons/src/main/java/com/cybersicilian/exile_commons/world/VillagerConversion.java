package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.PlaceNamer;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import com.cybersicilian.exile_commons.town.Duties;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Vanilla villagers become Commons townspeople (#25), so villages are peopled towns: a villager that joins a level,
 * from worldgen, a chunk load, a cure or a spawn egg, is refused and a townsperson takes its place next tick. It
 * joins the town within {@link SettlementData#TOWN_RADIUS}, or founds one at the village's meeting bell, named by
 * the place's own name ({@link PlaceNamer}, else TownNames), with a bedroom for every bed nearby. Its villager trade maps to a Commons profession through
 * {@link Workplaces} ("villagers" lists); a village's own iron golem becomes its first guard. Vanilla trading goes
 * with them.
 */
public final class VillagerConversion {
    /** Off for tests or a pack that wants vanilla villagers. */
    public static volatile boolean enabled = true;
    private static final int PER_TICK = 8;
    /** Structures that are one town whatever their size: a town founded inside one stands at its middle. */
    static final net.minecraft.tags.TagKey<net.minecraft.world.level.levelgen.structure.Structure> ONE_TOWN =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.STRUCTURE, ExileCommons.id("one_town"));

    /**
     * {@code profession} is a vanilla villager profession id, or {@code duty} is a Commons duty to take up;
     * {@code village} is the villager's type ("desert", "snow"), or "" for a golem.
     */
    private record Pending(ResourceKey<Level> dimension, BlockPos pos, ResourceLocation profession, String duty, float yaw,
                           String village) {
    }

    private static final Deque<Pending> QUEUE = new ArrayDeque<>();

    private VillagerConversion() {
    }

    public static void onJoin(EntityJoinLevelEvent event) {
        if (!enabled || event.getLevel().isClientSide()) return;
        Pending p;
        if (event.getEntity() instanceof Villager v && v.getType() == EntityType.VILLAGER) {
            p = new Pending(event.getLevel().dimension(), v.blockPosition(),
                    BuiltInRegistries.VILLAGER_PROFESSION.getKey(v.getVillagerData().getProfession()), null, v.getYRot(),
                    BuiltInRegistries.VILLAGER_TYPE.getKey(v.getVillagerData().getType()).getPath());
        } else if (event.getEntity() instanceof IronGolem g && !g.isPlayerCreated()) {
            // A village's golem was its watch: it becomes the town's first guard. Golems players build stay golems.
            p = new Pending(event.getLevel().dimension(), g.blockPosition(), null, Duties.GUARD, g.getYRot(), "");
        } else {
            return;
        }
        synchronized (QUEUE) {
            QUEUE.add(p);
        }
        event.setCanceled(true);
    }

    /**
     * A settler for a settlement laid out at generation (#131): a townsperson of {@code profession} (a Commons
     * profession id, or null for none yet) dressed as {@code village} ("plains", "desert", "snow"...), joining the town
     * nearest {@code pos} next tick, as a converted villager does; one that cannot be set there starts at the centre.
     */
    public static void settle(ResourceKey<Level> dimension, BlockPos pos, String profession, String village) {
        Pending p = new Pending(dimension, pos.immutable(), profession == null ? ResourceLocation.withDefaultNamespace("none") : null,
                profession, 0F, village);
        synchronized (QUEUE) {
            QUEUE.add(p);
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (int i = 0; i < PER_TICK; i++) {
            Pending p;
            synchronized (QUEUE) {
                p = QUEUE.poll();
            }
            if (p == null) return;
            ServerLevel level = event.getServer().getLevel(p.dimension());
            if (level != null) convert(level, p);
        }
    }

    private static void convert(ServerLevel level, Pending p) {
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town town = data.nearest(level, p.pos(), SettlementData.TOWN_RADIUS)
                .orElseGet(() -> found(level, data, p.pos()));
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        person.profession = p.duty() != null ? p.duty()
                : Workplaces.INSTANCE.fromVillager(p.profession()).orElse(null);
        town.settlement.people.add(person);
        if (town.village.isEmpty()) town.village = p.village(); // the first villager's type dresses the town (#453)
        // They take a bedroom; a recount of the beds can only add (more of the village may have loaded since).
        town.settlement.freeBedrooms = Math.max(0, Math.max(town.settlement.freeBedrooms - 1,
                beds(level, town.center) - town.settlement.population()));
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (e != null) {
            e.setUUID(person.id);
            e.setHome(town.center);
            e.setOutfit(person.profession);
            e.setVillage(town.village);
            e.setSpecies(TownFolk.species(level.getServer(), town, person));
            e.moveTo(p.pos().getX() + 0.5, p.pos().getY(), p.pos().getZ() + 0.5, p.yaw(), 0F);
        }
        if (e == null || !level.addFreshEntity(e)) person.spawnPending = true; // DailyTick places them at the centre
        data.setDirty();
    }

    private static SettlementData.Town found(ServerLevel level, SettlementData data, BlockPos near) {
        BlockPos center = oneTown(level, near).orElseGet(() -> level.getPoiManager().findClosest(
                h -> h.is(PoiTypes.MEETING), near, 48, PoiManager.Occupancy.ANY).orElse(near));
        List<String> taken = new ArrayList<>();
        data.towns().forEach(t -> taken.add(t.settlement.name));
        String name = PlaceNamer.name(level, center, taken); // the place's own name when the world has one
        ExileCommons.LOG.info("Villagers at {} became the town of {}", center.toShortString(), name);
        return data.found(level, center, name);
    }

    /**
     * The middle of the {@link #ONE_TOWN} structure {@code at} stands in, on the ground, or empty. A faction capital is
     * one town however its people load in (Ian, 2026-12-05: "towns need merchants"): founded at the city's middle,
     * every villager inside its wall is within {@link SettlementData#TOWN_RADIUS} of it and joins (#1686).
     */
    static java.util.Optional<BlockPos> oneTown(ServerLevel level, BlockPos at) {
        net.minecraft.world.level.levelgen.structure.StructureStart start =
                level.structureManager().getStructureWithPieceAt(at, ONE_TOWN);
        if (!start.isValid()) return java.util.Optional.empty();
        BlockPos mid = start.getBoundingBox().getCenter();
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                mid.getX(), mid.getZ());
        return java.util.Optional.of(new BlockPos(mid.getX(), y, mid.getZ()));
    }

    /** Beds the POI index knows near a town's centre: its bedrooms until the room scanner counts them. */
    static int beds(ServerLevel level, BlockPos center) {
        return (int) level.getPoiManager().getCountInRange(h -> h.is(PoiTypes.HOME), center, 48, PoiManager.Occupancy.ANY);
    }
}
