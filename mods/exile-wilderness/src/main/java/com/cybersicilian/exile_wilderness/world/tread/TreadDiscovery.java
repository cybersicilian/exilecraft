package com.cybersicilian.exile_wilderness.world.tread;

import com.cybersicilian.exile_wilderness.world.landmark.LandmarkKind;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkPiece;
import com.cybersicilian.exile_wilderness.world.sea.Fathom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Records visited existing waystations; does not alter their generation or require towns. */
public final class TreadDiscovery {
    private TreadDiscovery() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 100 != 0) return;
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(Fathom.LEVEL)) return;
        BlockPos at = player.blockPosition();
        for (Structure structure : level.structureManager().getAllStructuresAt(at).keySet()) {
            StructureStart start = level.structureManager().getStructureWithPieceAt(at, structure);
            if (!start.isValid()) continue;
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof LandmarkPiece landmark && landmark.kind() == LandmarkKind.TREAD_WAYSTATION) {
                    TreadRoutes.get(level).remember(landmark.origin(), landmark.name());
                }
            }
        }
    }
}
