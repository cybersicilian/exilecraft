package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile_core.data.FurnitureTable;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/** The room scanner's view of a real level (design bible: room scanner). */
public final class LevelBlockGrid implements BlockGrid {
    private final Level level;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    public LevelBlockGrid(Level level) { this.level = level; }

    private BlockState at(int x, int y, int z) { return level.getBlockState(cursor.set(x, y, z)); }

    @Override
    public Kind kind(int x, int y, int z) {
        BlockState s = at(x, y, z);
        if (s.getBlock() instanceof DoorBlock) return Kind.DOOR;
        if (s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES)) return Kind.WINDOW;
        boolean solid = s.isCollisionShapeFullBlock(level, cursor);
        // Chiseled blocks in a shell must remain boundaries even when their shape is partial.
        if (BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("chiselsandbits")
                && FurnitureTable.INSTANCE.forBlock(s) != null) return Kind.WALL;
        // A lamp or torch is a light the fill walks through; a glowing full block is part of the wall.
        if (s.getLightEmission(level, cursor) > 0 && !solid) return Kind.LIGHT;
        if (FurnitureTable.INSTANCE.forBlock(s) != null) return Kind.OPEN;
        if (s.isAir() || s.getCollisionShape(level, cursor).isEmpty()) return Kind.OPEN;
        return Kind.WALL;
    }

    @Override
    public FurnitureSpec furniture(int x, int y, int z) {
        BlockState s = at(x, y, z);
        // A mounted hunt trophy scores as a trophy, not as the banner or head it is made of (#299).
        if (s.hasBlockEntity() && HuntTrophies.species(level.getBlockEntity(cursor)).isPresent()) {
            FurnitureSpec trophy = FurnitureTable.INSTANCE.forKey(HuntTrophies.FURNITURE_ROW);
            if (trophy != null) return trophy;
        }
        return FurnitureTable.INSTANCE.forBlock(s);
    }
}
