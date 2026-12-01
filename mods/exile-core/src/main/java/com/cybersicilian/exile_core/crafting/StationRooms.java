package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.workshop.WorkshopDomains;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Rooms around grid stations (docs/workshops.md): a workshop whose file names a {@code grid_hub} kind is a room that
 * serves the grid stations tagged {@code exile_core:workshop/<domain>/grid}. When such a station stands in a room that
 * has the hub (Chipped's carpenter's table for the carpenter's shop, #1187), or is the hub itself (the Arcana bench in
 * the study, #1185), its recipe rack reads every shelf of the room, however far along the wall, besides the storage in
 * the station's reach ({@link RecipeRack#sources}). Nothing in a room is required: it only lends.
 */
public final class StationRooms {
    public static final String GRID = "grid";

    private StationRooms() {}

    /** The shelves of every room the grid station at {@code station} stands in; none outside one. */
    public static List<BlockPos> shelves(Level level, BlockPos station) {
        BlockState here = level.getBlockState(station);
        List<BlockPos> out = new ArrayList<>();
        for (WorkshopDomains.Domain d : WorkshopDomains.INSTANCE.all()) {
            if (d.gridHub() == null || !here.is(tag(d, GRID))) continue;
            Workshop.Layout room = WorkshopScanner.room(level, station, d.id());
            if (!room.has(d.gridHub()) && !here.is(tag(d, d.gridHub()))) continue;
            room.blocks().forEach((p, kinds) -> {
                if (kinds.contains(WorkshopScanner.STORAGE)) out.add(new BlockPos(p.x(), p.y(), p.z()));
            });
        }
        return out;
    }

    static TagKey<Block> tag(WorkshopDomains.Domain d, String kind) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, d.prefix() + kind));
    }
}
