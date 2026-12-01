package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * The carpenter's shop (#1187, docs/workshops.md): Construction's room, with no table of its own. Its hub is Chipped's
 * carpenter's table ({@value #BENCH}); the crafting stumps and the workbench join it by tag ({@value #GRID}), and so do
 * the shared chests, barrels and cabinets ({@code storage}), all by the workshop tags
 * {@code exile_core:workshop/carpenter/*}. The room's one help: at a stump or workbench in a shop, the recipe rack
 * reads every shelf of the room, however far along the wall, besides the storage in the station's reach
 * ({@link RecipeRack#sources}). Nothing in it is required: planks and furniture are made where and as before.
 */
public final class CarpenterShop {
    public static final String DOMAIN = "carpenter";
    public static final String BENCH = "bench", GRID = "grid";
    /** The grid stations a shop serves: every crafting stump and the workbench. */
    public static final TagKey<Block> GRIDS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/carpenter/" + GRID));

    private CarpenterShop() {}

    /** The room around {@code at}, a carpenter's table or any block of the shop. */
    public static Workshop.Layout room(Level level, BlockPos at) {
        return WorkshopScanner.room(level, at, DOMAIN);
    }

    /** The shelves of the shop the grid station at {@code station} stands in: none outside a shop (no carpenter's table). */
    public static List<BlockPos> shelves(Level level, BlockPos station) {
        if (!level.getBlockState(station).is(GRIDS)) return List.of();
        Workshop.Layout room = room(level, station);
        if (!room.has(BENCH)) return List.of();
        List<BlockPos> out = new ArrayList<>();
        room.blocks().forEach((p, kinds) -> {
            if (kinds.contains(WorkshopScanner.STORAGE)) out.add(new BlockPos(p.x(), p.y(), p.z()));
        });
        return out;
    }
}
