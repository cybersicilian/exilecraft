package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_core.house.Buildings;
import com.cybersicilian.exile_core.house.RoomPlans;
import com.cybersicilian.exile_wilderness.city.CityPlan;
import com.cybersicilian.exile_wilderness.city.CityStyle;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/**
 * A capital's buildings, as its plan has them, for the location tag: the kind's name, and the city as the owner. And
 * its rooms' planned types ({@link CityStyle.RoomTemplate#type}), which the room typer adopts (Core's {@link RoomPlans},
 * #1686), so a capital's throne hall, kitchens and chapels count as such in its town.
 */
public final class CapitalBuildings {
    /** A floor's thickness below a building's ground floor, and the roof above its walls. */
    private static final int BELOW = 1, ROOF = 6;

    private CapitalBuildings() {
    }

    public static void init() {
        Buildings.known(CapitalBuildings::at);
        RoomPlans.known(CapitalBuildings::room);
    }

    private static Optional<Buildings.Building> at(ServerLevel level, BlockPos pos) {
        return city(level, pos).flatMap(city -> in(city, pos));
    }

    /** The capital piece whose share of a city holds {@code pos}. */
    private static Optional<CapitalPiece> city(ServerLevel level, BlockPos pos) {
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            if (!(structure instanceof CapitalStructure)) {
                continue;
            }
            for (StructurePiece piece : level.structureManager().getStructureWithPieceAt(pos, structure).getPieces()) {
                if (piece instanceof CapitalPiece city && city.getBoundingBox().isInside(pos)) {
                    return Optional.of(city);
                }
            }
        }
        return Optional.empty();
    }

    /** The planned type of the room at {@code pos}: its storey's room whose floor holds it, by its template. */
    private static Optional<String> room(ServerLevel level, BlockPos pos) {
        return city(level, pos).flatMap(city -> {
            CityPlan plan = Capitals.plan(city.style, city.seed);
            CityStyle style = Capitals.style(city.style);
            if (plan == null || style == null) {
                return Optional.empty();
            }
            BlockPos at = pos.subtract(city.origin);
            for (CityPlan.Building b : plan.buildings()) {
                int y = at.getY() - b.floorY();
                if (!b.rect().contains(at.getX(), at.getZ()) || y < 0 || b.height() <= 0) {
                    continue;
                }
                int floor = y / b.height();
                for (CityPlan.Room r : b.rooms()) {
                    CityStyle.RoomTemplate t = style.rooms().get(r.template());
                    if (r.floor() == floor && r.area().contains(at.getX(), at.getZ()) && t != null && !t.type().isEmpty()) {
                        return Optional.of(t.type());
                    }
                }
            }
            return Optional.empty();
        });
    }

    private static Optional<Buildings.Building> in(CapitalPiece city, BlockPos pos) {
        CityPlan plan = Capitals.plan(city.style, city.seed);
        BlockPos at = pos.subtract(city.origin);
        if (plan == null || at.getY() < -BELOW) {
            return Optional.empty();
        }
        for (CityPlan.Building b : plan.buildings()) {
            if (b.rect().contains(at.getX(), at.getZ()) && at.getY() <= b.floorY() + b.topY() + ROOF) {
                long key = city.origin.asLong() * 31 + b.index() + 1;
                return Optional.of(new Buildings.Building(key == 0 ? 1 : key, Component.literal(title(b.kind().name())),
                        Buildings.ownedBy(Component.literal(city.name))));
            }
        }
        return Optional.empty();
    }

    /** A kind's name as a title: "a carpenter's shop" is "Carpenter's shop", "the Crown Hall" is "Crown Hall". */
    static String title(String name) {
        String bare = name.replaceFirst("^(a|an|the) ", "");
        return bare.isEmpty() ? name : Character.toUpperCase(bare.charAt(0)) + bare.substring(1);
    }
}
