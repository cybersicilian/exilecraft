package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_core.house.Buildings;
import com.cybersicilian.exile_wilderness.city.CityPlan;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/** A capital's buildings, as its plan has them, for the location tag: the kind's name, and the city as the owner. */
public final class CapitalBuildings {
    /** A floor's thickness below a building's ground floor, and the roof above its walls. */
    private static final int BELOW = 1, ROOF = 6;

    private CapitalBuildings() {
    }

    public static void init() {
        Buildings.known(CapitalBuildings::at);
    }

    private static Optional<Buildings.Building> at(ServerLevel level, BlockPos pos) {
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            if (!(structure instanceof CapitalStructure)) {
                continue;
            }
            for (StructurePiece piece : level.structureManager().getStructureWithPieceAt(pos, structure).getPieces()) {
                if (piece instanceof CapitalPiece city && city.getBoundingBox().isInside(pos)) {
                    return in(city, pos);
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<Buildings.Building> in(CapitalPiece city, BlockPos pos) {
        CityPlan plan = Capitals.plan(city.style, city.seed);
        BlockPos at = pos.subtract(city.origin);
        if (plan == null || at.getY() < -BELOW) {
            return Optional.empty();
        }
        for (CityPlan.Building b : plan.buildings()) {
            if (b.rect().contains(at.getX(), at.getZ()) && at.getY() <= b.topY() + ROOF) {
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
