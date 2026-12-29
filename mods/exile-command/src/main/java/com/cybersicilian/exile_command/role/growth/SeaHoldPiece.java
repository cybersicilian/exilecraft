package com.cybersicilian.exile_command.role.growth;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** A hall and two households in dry shell chambers, joined by covered galleries. */
public final class SeaHoldPiece extends StructurePiece {
    private final BlockPos centre;
    private final boolean capital;
    private static final int RADIUS = 6;

    SeaHoldPiece(BlockPos centre, boolean capital) {
        super(Settlements.SEA_HOLD.get(), 0, new BoundingBox(centre.getX() - 22, centre.getY() - 4, centre.getZ() - 22,
                centre.getX() + 27, centre.getY() + 10, centre.getZ() + 22));
        this.centre = centre.immutable();
        this.capital = capital;
    }

    public SeaHoldPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Settlements.SEA_HOLD.get(), tag);
        centre = BlockPos.of(tag.getLong("centre"));
        capital = tag.getBoolean("capital");
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("centre", centre.asLong());
        tag.putBoolean("capital", capital);
    }

    BlockPos centre() { return centre; }
    boolean capital() { return capital; }
    List<BlockPos> homes() {
        return capital ? List.of(centre.offset(-14, 1, 0), centre.offset(14, 1, 0),
                centre.offset(0, 1, -14), centre.offset(0, 1, 14))
                : List.of(centre.offset(-14, 1, 0), centre.offset(14, 1, 0));
    }

    private void set(WorldGenLevel world, BoundingBox clip, int x, int y, int z, BlockState state) {
        BlockPos p = centre.offset(x, y, z);
        if (clip.isInside(p)) world.setBlock(p, state, 2);
    }

    @Override public void postProcess(WorldGenLevel world, StructureManager structures, ChunkGenerator generator,
                                      RandomSource random, BoundingBox clip, ChunkPos chunk, BlockPos pivot) {
        BlockState shell = Blocks.CALCITE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int[][] chambers = capital ? new int[][] {{-14, 0}, {0, 0}, {14, 0}, {0, -14}, {0, 14}}
                : new int[][] {{-14, 0}, {0, 0}, {14, 0}};
        for (int[] chamber : chambers) {
            int cx = chamber[0], cz = chamber[1];
            for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
                int d = x * x + z * z;
                if (d > RADIUS * RADIUS) continue;
                set(world, clip, cx + x, 0, cz + z, shell);
                for (int y = 1; y <= RADIUS; y++) {
                    int q = d + y * y;
                    if (q <= RADIUS * RADIUS) set(world, clip, cx + x, y, cz + z,
                            q >= (RADIUS - 1) * (RADIUS - 1) ? shell : air);
                }
            }
            set(world, clip, cx, 5, cz, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        }
        // Covered galleries cut through the meeting shell walls after the chambers are raised.
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            boolean alongX = Math.abs(z) <= 2;
            boolean alongZ = capital && Math.abs(x) <= 2;
            if (!alongX && !alongZ) continue;
            boolean inside = Math.abs(z) <= 1 || (capital && Math.abs(x) <= 1);
            for (int y = 0; y <= 4; y++) {
                set(world, clip, x, y, z, y == 0 || y == 4 || !inside ? shell : air);
            }
        }
        // Entry from below: water remains below the deck, leaving a breath of air in the hall.
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(world, clip, x, 0, z, Blocks.WATER.defaultBlockState());
        int[][] rooms = capital ? new int[][] {{-14, 0}, {14, 0}, {0, -14}, {0, 14}}
                : new int[][] {{-14, 0}, {14, 0}};
        for (int[] room : rooms) {
            int cx = room[0], cz = room[1];
            BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
            if (!capital) bed = VillageFurnishings.humble(bed);
            set(world, clip, cx, 1, cz + 2, bed.setValue(BedBlock.PART, BedPart.FOOT));
            set(world, clip, cx, 1, cz + 1, bed.setValue(BedBlock.PART, BedPart.HEAD));
            set(world, clip, cx + 2, 1, cz, Blocks.BARREL.defaultBlockState());
        }
        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_commons", "town_ledger"))
                .ifPresent(block -> set(world, clip, -3, 1, -3, block.defaultBlockState()));
        if (capital) {
            set(world, clip, 3, 1, -3, Blocks.QUARTZ_STAIRS.defaultBlockState());
            // A short open-water landing for the Hold's beasts.
            for (int x = 20; x <= 26; x++) for (int z = -2; z <= 2; z++) set(world, clip, x, 0, z, shell);
            for (int y = 1; y <= 3; y++) set(world, clip, 25, y, 2, shell);
            set(world, clip, 25, 4, 2, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        }
    }
}
