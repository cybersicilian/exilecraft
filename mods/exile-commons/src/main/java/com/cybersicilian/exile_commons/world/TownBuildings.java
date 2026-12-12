package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.BuildingRules;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.house.Buildings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;

/**
 * Who owns a building of a town, for the location tag ({@link Buildings}): the town its civic buildings; whoever sleeps
 * there their house; whoever's trade is worked there their shop; the town any other. A townsperson with no name of
 * their own is named by their trade.
 */
public final class TownBuildings {
    private TownBuildings() {}

    public static void init() {
        Buildings.landlord(TownBuildings::owner);
        StrikeClaims.init();   // towns and outpost deeds stand in a nuke's crater (#3401)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> TownRooms.clearCache());
        // The town a spot lies in, by its real name, for places no geography names (Undergarden towns, #2760).
        com.cybersicilian.exile_core.world.Towns.register((level, pos) -> SettlementData.get(level.getServer())
                .townAt(level, pos).map(t -> new com.cybersicilian.exile_core.world.Towns.Town(t.settlement.name, t.center)));
    }

    static Optional<Component> owner(ServerLevel level, Set<Pos> interior, String kind) {
        Pos first = interior.iterator().next();
        SettlementData.Town town = SettlementData.get(level.getServer())
                .townAt(level, new BlockPos(first.x(), first.y(), first.z())).orElse(null);
        if (town == null) return Optional.empty();
        Component its = Component.literal(town.settlement.name);
        if (BuildingRules.civic(kind)) return Optional.of(its);
        List<TownspersonEntity> people = new ArrayList<>();
        for (Townsperson t : town.settlement.people) {
            if (level.getEntity(t.id) instanceof TownspersonEntity e) people.add(e);
        }
        people.sort(Comparator.comparing(TownspersonEntity::isBaby).thenComparing(TownspersonEntity::getUUID)); // the grown first
        List<TownspersonEntity> owners = people.stream().filter(e -> e.bed() != null && interior.contains(pos(e.bed()))).toList();
        if (owners.isEmpty()) owners = workers(level, interior, people);
        if (owners.isEmpty()) return Optional.of(its);
        Component name = name(owners.get(0), its);
        return Optional.of(owners.size() == 1 ? name
                : Component.translatable("exile_commons.building.and_more", name, owners.size() - 1));
    }

    /** Those whose trade has its work site here. */
    private static List<TownspersonEntity> workers(ServerLevel level, Set<Pos> interior, List<TownspersonEntity> people) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE, y = 0;
        for (Pos p : interior) {
            minX = Math.min(minX, p.x());
            maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z());
            maxZ = Math.max(maxZ, p.z());
            y = p.y();
        }
        BlockPos middle = new BlockPos((minX + maxX) / 2, y, (minZ + maxZ) / 2);
        int radius = Math.max(maxX - minX, maxZ - minZ) / 2 + 2;
        List<PoiRecord> sites = level.getPoiManager().getInSquare(h -> true, middle, radius, PoiManager.Occupancy.ANY)
                .filter(r -> inOrBeside(interior, r.getPos())).toList();
        return people.stream().filter(e -> !e.outfit().isEmpty() && sites.stream()
                .anyMatch(r -> Workplaces.INSTANCE.worksAt(e.outfit(), r.getPoiType()))).limit(1).toList();
    }

    /** A work site may be a full block, which the room scan takes for part of the wall. */
    private static boolean inOrBeside(Set<Pos> interior, BlockPos p) {
        if (interior.contains(pos(p))) return true;
        for (Direction d : Direction.values()) if (interior.contains(pos(p.relative(d)))) return true;
        return false;
    }

    private static Component name(TownspersonEntity e, Component town) {
        if (e.hasCustomName() || e.outfit().isEmpty()) return e.getName();
        return Component.translatable("exile_commons.building.trade_of",
                Component.translatable("exile_commons.trade." + e.outfit()), town);
    }

    private static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }
}
