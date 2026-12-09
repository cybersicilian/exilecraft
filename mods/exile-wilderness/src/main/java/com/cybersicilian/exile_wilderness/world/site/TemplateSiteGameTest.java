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
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A template site laid chunk by chunk matches the same template laid whole (#2262). The small lopsided test template
 * (tools/structures/test_site.py) is centred on a chunk corner, so it straddles four chunks, in each quarter turn, on a
 * floor of earth three blocks below its base with a mound of dirt standing in its plot. Each chunk's pass is run as
 * world generation runs it; then every block of the box from the base up must equal the whole template laid in open
 * air beside it (no seams, the mound cleared), every column the base fills stands on a diorite foundation down to the
 * floor while the open bay's column stays open, the site is centred where it was asked, and the piece saved and
 * loaded again covers the same box with the same turn.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class TemplateSiteGameTest {
    private static final ResourceLocation TEST = ExileWilderness.id("sites/test_site");

    private TemplateSiteGameTest() {
    }

    @GameTest(template = "empty", batch = "template_site")
    public static void templateSitesLayWhole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplateManager templates = level.getStructureManager();
        StructureTemplate template = templates.get(TEST).orElse(null);
        if (template == null) {
            helper.fail("no template " + TEST);
            return;
        }
        BlockPos start = helper.absolutePos(BlockPos.ZERO).offset(400, 0, 400);
        int floorY = level.getMinBuildHeight() + 10;
        int slot = 0;
        for (Rotation rotation : Rotation.values()) {
            // a chunk corner, so the site straddles four chunks
            BlockPos centre = new BlockPos(((start.getX() >> 4) + 4 * slot) << 4, floorY + 3, (start.getZ() >> 4) << 4);
            slot++;
            String err = check(level, templates, template, centre, rotation, floorY);
            if (err != null) {
                helper.fail(rotation + ": " + err);
                return;
            }
        }
        helper.succeed();
    }

    private static String check(ServerLevel level, StructureTemplateManager templates, StructureTemplate template, BlockPos centre,
                                Rotation rotation, int floorY) {
        BlockState diorite = Blocks.POLISHED_DIORITE.defaultBlockState();
        BlockPos pos = TemplateSitePiece.origin(template.getSize(), centre);
        TemplateSitePiece piece = new TemplateSitePiece(templates, TEST, pos, rotation, true, Optional.of(diorite));
        BoundingBox box = piece.getBoundingBox();
        // the ground: an earth floor under the plot, and a mound of dirt rising through it from the base
        for (BlockPos p : BlockPos.betweenClosed(box.minX() - 3, floorY - 2, box.minZ() - 3, box.maxX() + 3, floorY - 1, box.maxZ() + 3)) {
            level.setBlock(p, Blocks.DIRT.defaultBlockState(), 2);
        }
        for (BlockPos p : BlockPos.betweenClosed(centre.getX() - 2, centre.getY(), centre.getZ() - 2, centre.getX() + 1, centre.getY() + 3, centre.getZ() + 1)) {
            level.setBlock(p, Blocks.DIRT.defaultBlockState(), 2);
        }
        // each chunk's share, as generation lays it
        RandomSource random = RandomSource.create(7);
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                ChunkPos chunk = new ChunkPos(cx, cz);
                BoundingBox chunkBox = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                        chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), random, chunkBox, chunk, pos);
            }
        }
        // the whole template, once, in open air beside it
        int shift = 32;
        StructurePlaceSettings whole = TemplateSitePiece.settings(templates, TEST, rotation);
        template.placeInWorld(level, pos.above(shift), pos.above(shift), whole, random, 2);
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState laid = level.getBlockState(p);
            BlockState ref = level.getBlockState(p.above(shift));
            if (!laid.equals(ref)) {
                return "at " + p.toShortString() + " laid " + laid + " but whole " + ref;
            }
        }
        // foundations under the filled base, none under the open bay
        int open = 0;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                boolean filled = !level.getBlockState(new BlockPos(x, box.minY(), z)).isAir();
                for (int y = floorY; y < box.minY(); y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (filled && !s.equals(diorite)) {
                        return "no foundation at " + p.toShortString() + ": " + s;
                    }
                    if (!filled && !s.isAir()) {
                        return "the open bay is filled at " + p.toShortString() + ": " + s;
                    }
                }
                open += filled ? 0 : 1;
            }
        }
        if (open != 1) {
            return open + " open base columns, not the bay's one";
        }
        if (Math.abs(box.getCenter().getX() - centre.getX()) > 1 || Math.abs(box.getCenter().getZ() - centre.getZ()) > 1) {
            return "centred at " + box.getCenter().toShortString() + ", not " + centre.toShortString();
        }
        CompoundTag tag = piece.createTag(StructurePieceSerializationContext.fromLevel(level));
        TemplateSitePiece loaded = new TemplateSitePiece(templates, tag);
        if (!loaded.getBoundingBox().equals(box) || loaded.getRotation() != rotation) {
            return "saved and loaded it covers " + loaded.getBoundingBox() + " turned " + loaded.getRotation();
        }
        return null;
    }
}
