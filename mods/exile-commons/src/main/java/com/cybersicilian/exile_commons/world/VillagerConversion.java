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
 *
 * <p>Only a settler or a villager standing in a village or a faction capital founds a town (#2744). One placed by a
 * tavern, camp or fort keeps its post: it joins the nearest town's books as a hireling or trader without taking a
 * bedroom there, and stays where it stood ({@link #townSite}).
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
     * {@code village} is the villager's type ("desert", "snow"), or "" for a golem; a {@code settler} may found its
     * town wherever it stands.
     */
    record Pending(ResourceKey<Level> dimension, BlockPos pos, ResourceLocation profession, String duty, float yaw,
                   String village, boolean settler) {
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
                    BuiltInRegistries.VILLAGER_TYPE.getKey(v.getVillagerData().getType()).getPath(), false);
        } else if (event.getEntity() instanceof IronGolem g && !g.isPlayerCreated()) {
            // A village's golem was its watch: it becomes the town's first guard. Golems players build stay golems.
            p = new Pending(event.getLevel().dimension(), g.blockPosition(), null, Duties.GUARD, g.getYRot(), "", false);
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
                profession, 0F, village, true);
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

    /**
     * Makes {@code p} a townsperson and returns the town whose books they are on: the town within
     * {@link SettlementData#TOWN_RADIUS}, else a new one when {@link #townSite} allows it, else (an outlier keeping
     * its post) the nearest town in the dimension, or null when the dimension has none: then {@link PostKeepers} holds
     * them for its first town.
     */
    static SettlementData.Town convert(ServerLevel level, Pending p) {
        SettlementData data = SettlementData.get(level.getServer());
        java.util.Optional<SettlementData.Town> near = data.nearest(level, p.pos(), SettlementData.TOWN_RADIUS);
        boolean outlier = near.isEmpty() && !p.settler() && !townSite(level, p.pos());
        SettlementData.Town town = near.orElseGet(() -> outlier
                ? data.nearest(level, p.pos(), Double.POSITIVE_INFINITY).orElse(null) : found(level, data, p.pos()));
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        person.skills.prepare(person.skillXp);
        person.profession = p.duty() != null ? p.duty()
                : Workplaces.INSTANCE.fromVillager(p.profession()).orElse(null);
        if (outlier) {
            person.ownsBedroom = false; // lodges at their post: no bedroom taken in town, none freed when they go
            person.post = p.pos().asLong();
            ExileCommons.LOG.info("A villager at {} keeps its post, on the books of {}", p.pos().toShortString(),
                    town == null ? "no town" : town.settlement.name);
        } else {
            if (town.village.isEmpty()) town.village = p.village(); // the first villager's type dresses the town (#453)
            // They take a bedroom; a recount of the beds can only add (more of the village may have loaded since).
            town.settlement.freeBedrooms = Math.max(0, Math.max(town.settlement.freeBedrooms - 1,
                    beds(level, town.center) - town.settlement.population()));
        }
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (e != null) {
            e.setUUID(person.id);
            if (outlier) e.keepPost(p.pos());
            else e.setHome(town.center);
            e.setOutfit(person.profession);
            e.setVillage(town == null || town.village.isEmpty() ? p.village() : town.village);
            if (town != null) e.setSpecies(TownFolk.species(level.getServer(), town, person));
            e.moveTo(p.pos().getX() + 0.5, p.pos().getY(), p.pos().getZ() + 0.5, p.yaw(), 0F);
        }
        // On the books before the body joins the world, so whatever names a townsperson as they appear (Exile Legends'
        // FolkHooks.onJoin) finds them in their town; joined first, they stayed "Townsperson" until reloaded.
        if (town != null) {
            town.settlement.people.add(person);
            town.settlement.bringStockInTrade(person, DailyTick.goods, DailyTick.professions);   // a shop with goods on day one
        }
        else PostKeepers.hold(level, person); // on the books of the dimension's first town when it is founded (#2746)
        boolean placed = e != null && level.addFreshEntity(e);
        if (!placed) person.spawnPending = true; // DailyTick places them at the centre, or a post keeper at their post
        data.setDirty();
        return town;
    }

    /**
     * Whether a villager here may found a town (#2744): it stands in a village ({@code #minecraft:village}, the
     * generated settlements among them) or a faction capital ({@link #ONE_TOWN}). A tavern, camp or fort is neither.
     */
    static boolean townSite(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, net.minecraft.tags.StructureTags.VILLAGE).isValid()
                || oneTown(level, pos).isPresent();
    }

    private static SettlementData.Town found(ServerLevel level, SettlementData data, BlockPos near) {
        java.util.Optional<BlockPos> capital = oneTown(level, near);
        BlockPos center = capital.orElseGet(() -> level.getPoiManager().findClosest(
                h -> h.is(PoiTypes.MEETING), near, 48, PoiManager.Occupancy.ANY).orElse(near));
        List<String> taken = new ArrayList<>();
        data.towns().forEach(t -> taken.add(t.settlement.name));
        String name = PlaceNamer.name(level, center, taken); // the place's own name when the world has one
        ExileCommons.LOG.info("Villagers at {} became the town of {}", center.toShortString(), name);
        SettlementData.Town town = data.found(level, center, name);
        TownShops.provision(level, town);
        VillageHomes.adopt(level, town);   // a charted village keeps the name and folk the creation sheet offered
        if (capital.isPresent()) {
            town.capital = true;   // heads its region's road tree (#1686)
            data.setDirty();
        }
        return town;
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
