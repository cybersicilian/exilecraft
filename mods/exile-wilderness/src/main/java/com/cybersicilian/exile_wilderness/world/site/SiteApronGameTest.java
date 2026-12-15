package com.cybersicilian.exile_wilderness.world.site;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A site with an apron meets the land in walkable slopes (#3446, the Wayworks market's street that ended on an
 * eight-block tuff wall). The test site stands on dirt whose top is one below its base; north of it a tuff bank rises
 * six above the base right against the plot, south a ditch drops five below, and east a pool sits in the apron. After
 * each chunk's pass every dry apron column d blocks out has its top within (d + 1) / 2 of the base with two blocks of
 * headroom over it, the pool is still there, ground past the apron is untouched, and the piece keeps its apron (and
 * its box) through a save, while a piece saved without one loads with none.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class SiteApronGameTest {
    private static final ResourceLocation TEST = ExileWilderness.id("sites/test_site");
    private static final int APRON = 8;
    private static final int BANK = 6;
    private static final int DITCH = 5;

    private SiteApronGameTest() {
    }

    @GameTest(template = "empty", batch = "template_site")
    public static void siteApronGradesTheApproaches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplateManager templates = level.getStructureManager();
        StructureTemplate template = templates.get(TEST).orElse(null);
        if (template == null) {
            helper.fail("no template " + TEST);
            return;
        }
        BlockPos start = helper.absolutePos(BlockPos.ZERO).offset(400, 0, 720);
        int floorY = level.getMinBuildHeight() + 10;
        int base = floorY + 8;
        BlockPos centre = new BlockPos((start.getX() >> 4) << 4, base, (start.getZ() >> 4) << 4);
        BlockPos pos = TemplateSitePiece.origin(template.getSize(), centre);
        TemplateSitePiece piece = new TemplateSitePiece(templates, TEST, pos, Rotation.NONE, true,
                Optional.of(Blocks.STONE.defaultBlockState()), APRON);
        BoundingBox fp = piece.footprint();
        if (!piece.getBoundingBox().equals(fp.inflatedBy(APRON, 0, APRON))) {
            helper.fail("box " + piece.getBoundingBox() + " does not reach over the apron of " + fp);
            return;
        }
        int reach = APRON + 3;
        lay(level, fp, reach, floorY, base);
        RandomSource random = RandomSource.create(11);
        BoundingBox all = piece.getBoundingBox();
        for (int cx = all.minX() >> 4; cx <= all.maxX() >> 4; cx++) {
            for (int cz = all.minZ() >> 4; cz <= all.maxZ() >> 4; cz++) {
                ChunkPos chunk = new ChunkPos(cx, cz);
                BoundingBox chunkBox = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                        chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), random, chunkBox, chunk, pos);
            }
        }
        String err = check(level, fp, reach, base);
        if (err == null) {
            err = saved(level, templates, piece, fp);
        }
        if (err != null) {
            helper.fail(err);
            return;
        }
        helper.succeed();
    }

    /** The ground: dirt with its top at base - 1, a tuff bank to the north, a ditch to the south, a pool to the east. */
    private static void lay(ServerLevel level, BoundingBox fp, int reach, int floorY, int base) {
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (int x = fp.minX() - reach; x <= fp.maxX() + reach; x++) {
            for (int z = fp.minZ() - reach; z <= fp.maxZ() + reach; z++) {
                int top = z < fp.minZ() ? base + BANK : z > fp.maxZ() ? base - DITCH : base - 1;
                for (int y = floorY; y <= base + BANK; y++) {
                    BlockState s = y > top ? Blocks.AIR.defaultBlockState() : z < fp.minZ() && y >= base ? Blocks.TUFF.defaultBlockState() : dirt;
                    level.setBlock(new BlockPos(x, y, z), s, 2);
                }
            }
        }
        for (BlockPos p : pool(fp)) {
            level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(p.below(), Blocks.WATER.defaultBlockState(), 2);
        }
    }

    /** The pool's top water blocks (one below the base, the footprint's floor), two and three out from the east edge. */
    private static Iterable<BlockPos> pool(BoundingBox fp) {
        return BlockPos.betweenClosed(fp.maxX() + 2, fp.minY() - 1, fp.minZ() + 1, fp.maxX() + 3, fp.minY() - 1, fp.minZ() + 3);
    }

    private static boolean inPool(BoundingBox fp, int x, int z) {
        return x >= fp.maxX() + 2 && x <= fp.maxX() + 3 && z >= fp.minZ() + 1 && z <= fp.minZ() + 3;
    }

    private static String check(ServerLevel level, BoundingBox fp, int reach, int base) {
        for (int x = fp.minX() - reach; x <= fp.maxX() + reach; x++) {
            for (int z = fp.minZ() - reach; z <= fp.maxZ() + reach; z++) {
                int d = Math.max(Math.max(fp.minX() - x, x - fp.maxX()), Math.max(fp.minZ() - z, z - fp.maxZ()));
                if (d <= 0) {
                    continue;
                }
                if (inPool(fp, x, z)) {
                    if (!level.getFluidState(new BlockPos(x, base - 1, z)).isSource()) {
                        return "the pool at " + x + ", " + z + " was graded";
                    }
                    continue;
                }
                int top = top(level, x, z, base + BANK + 2, base - DITCH - 2);
                int expected = z < fp.minZ() ? base + BANK : z > fp.maxZ() ? base - DITCH : base - 1;
                if (d > APRON) {
                    if (top != expected) {
                        return "past the apron at " + x + ", " + z + " the ground moved to " + top + " from " + expected;
                    }
                    continue;
                }
                int rise = (d + 1) / 2;
                if (top > base + rise || top < base - rise) {
                    return d + " out at " + x + ", " + z + " the ground is at " + top + ", not within " + rise + " of " + base;
                }
                for (int y = top + 1; y <= top + 2; y++) {
                    if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        return "no headroom at " + x + ", " + y + ", " + z;
                    }
                }
            }
        }
        return null;
    }

    private static int top(ServerLevel level, int x, int z, int from, int to) {
        for (int y = from; y >= to; y--) {
            BlockState s = level.getBlockState(new BlockPos(x, y, z));
            if (!s.isAir() && s.getFluidState().isEmpty()) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private static String saved(ServerLevel level, StructureTemplateManager templates, TemplateSitePiece piece, BoundingBox fp) {
        CompoundTag tag = piece.createTag(StructurePieceSerializationContext.fromLevel(level));
        TemplateSitePiece loaded = new TemplateSitePiece(templates, tag);
        if (!loaded.getBoundingBox().equals(piece.getBoundingBox()) || !loaded.footprint().equals(fp)) {
            return "saved and loaded it covers " + loaded.getBoundingBox() + " on " + loaded.footprint();
        }
        tag.remove("Apron");
        TemplateSitePiece old = new TemplateSitePiece(templates, tag);
        if (!old.getBoundingBox().equals(fp)) {
            return "a piece saved before aprons loads covering " + old.getBoundingBox() + ", not its footprint " + fp;
        }
        return null;
    }
}
