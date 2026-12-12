package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The summits' other landmarks (docs/welkin.md, "Summits"), beside the cairn and the storm-watch: a signal beacon,
 * an eagles' eyrie, a trig station, a lost expedition's last camp and a Starwatch dome. Each stands on a great peak's top and takes the
 * peak's name. Local frame: y 0 is the first free block over the summit, the front faces south.
 */
final class SummitFinds {
    static final ResourceKey<LootTable> HOARD = loot("chests/eyrie_hoard");
    static final ResourceKey<LootTable> EXPEDITION = loot("chests/lost_expedition");
    private static final ResourceLocation EAGLE = ResourceLocation.parse("alexsmobs:bald_eagle");

    private SummitFinds() {
    }

    private static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id(path));
    }

    /**
     * A signal beacon: a stepped stone base holding a basin, and in it a campfire laid on a hay bale, unlit, so a
     * lit one sends up the tall smoke of a signal fire, seen from the peaks round about; a woodpile and spare hay
     * beside it. Verb: signal.
     */
    static void beacon(LandmarkPiece piece, Placer p, RandomSource rnd) {
        Block[] stones = {Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE};
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (x * x + z * z > 5) {
                    continue;
                }
                boolean ring = Math.max(Math.abs(x), Math.abs(z)) == 2;
                p.footing(x, 0, z, pick(stones, rnd).defaultBlockState(), 8);
                p.set(x, 0, z, ring ? SummitBuilders.stair(p, Blocks.STONE_BRICK_STAIRS, SummitBuilders.inward(x, z))
                        : pick(stones, rnd).defaultBlockState());
                if (!ring && (x != 0 || z != 0)) {
                    p.set(x, 1, z, pick(stones, rnd).defaultBlockState());
                    p.set(x, 2, z, x == 0 || z == 0 ? Blocks.STONE_BRICK_WALL.defaultBlockState() : Placer.air());
                }
            }
        }
        p.set(0, 1, 0, Blocks.HAY_BLOCK.defaultBlockState());
        p.set(0, 2, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false)
                .setValue(CampfireBlock.SIGNAL_FIRE, true));
        // The woodpile: logs stacked on their sides to one side; spare hay on the other.
        for (int z = -1; z <= 1; z++) {
            int y = p.groundY(3, z) - piece.origin().getY();
            for (int h = 0; h < 2 - Math.abs(z); h++) {
                p.set(3, y + h, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            }
        }
        int hy = p.groundY(-3, 1) - piece.origin().getY();
        p.set(-3, hy, 1, Blocks.HAY_BLOCK.defaultBlockState());
        p.set(-3, hy, 0, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
    }

    /**
     * The eagles' eyrie: a great nest of roots and sticks heaped on the top, lined with hay, a skull and bones from
     * past meals, down on the lining, a pair of bald eagles at home, and under the lining the hoard of bright things
     * they carried up. Verb: rob (with the eagles to answer).
     */
    static void eyrie(LandmarkPiece piece, Placer p, RandomSource rnd) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r >= 3.6) {
                    continue;
                }
                p.footing(x, 0, z, Blocks.PACKED_MUD.defaultBlockState(), 6);
                if (r >= 2.5) {
                    p.set(x, 0, z, (rnd.nextInt(3) == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.MANGROVE_ROOTS).defaultBlockState());
                    if (rnd.nextFloat() < 0.65f) {
                        p.set(x, 1, z, (rnd.nextBoolean() ? Blocks.MANGROVE_ROOTS : Blocks.SPRUCE_FENCE).defaultBlockState());
                    }
                } else {
                    p.set(x, 0, z, (rnd.nextInt(3) == 0 ? Blocks.COARSE_DIRT : Blocks.HAY_BLOCK).defaultBlockState());
                }
            }
        }
        p.set(-1, 1, 1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rnd.nextInt(16)));
        p.set(1, 1, -1, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        p.set(0, 1, 1, Blocks.WHITE_CARPET.defaultBlockState());
        p.set(-1, 1, -1, Blocks.WHITE_CARPET.defaultBlockState());
        RandomSource pair = RandomSource.create(rnd.nextLong());
        p.spawn(EAGLE, 0, 1, -1, pair);
        p.spawn(EAGLE, 1, 2, 2, pair);
        // Last: the loot draws from the random only in the barrel's own chunk.
        p.loot(1, 0, 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), HOARD, rnd);
    }

    /**
     * An Artificer trig station: a stone pillar with its copper mount on a paved base, the peak's name and height on
     * a plate, and on a lectern the trig log, whose sightings chart the nearest places on the reader's map. Verb:
     * chart.
     */
    static void trigStation(LandmarkPiece piece, Placer p, RandomSource rnd) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 2; z++) {
                p.footing(x, 0, z, Blocks.COBBLESTONE.defaultBlockState(), 8);
                p.set(x, 0, z, (rnd.nextInt(4) == 0 ? Blocks.ANDESITE : Blocks.POLISHED_ANDESITE).defaultBlockState());
            }
        }
        p.set(0, 1, 0, Blocks.SMOOTH_STONE.defaultBlockState());
        p.set(0, 2, 0, Blocks.SMOOTH_STONE.defaultBlockState());
        p.set(0, 3, 0, Blocks.WEATHERED_CHISELED_COPPER.defaultBlockState());
        int height = piece.origin().getY() - 1;
        p.sign(0, 2, 1, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, p.turn(Direction.SOUTH)),
                SignLines.of(piece.name(), String.format(Locale.ROOT, "Height %,d", height)));
        LandmarkPages.Book log = LandmarkPages.trigLog(piece.story(), String.format(Locale.ROOT, "%,d", height));
        Ruin.lectern(p, 0, 1, 2, Direction.SOUTH, Charting.mark(LandmarkLore.item(log), piece, 3));
    }

    /**
     * A lost expedition's last camp, only on the summits high in the thin air: one tent still standing, one fallen
     * flat, a dead fire, a bedroll, snow drifted over all of it, and the pack they left. Verb: recover.
     */
    static void lostExpedition(LandmarkPiece piece, Placer p, RandomSource rnd) {
        int base = piece.origin().getY();
        BlockState canvas = Blocks.WHITE_WOOL.defaultBlockState();
        // The standing tent: an A of canvas over a crawl space, open at both ends.
        for (int z = -1; z <= 2; z++) {
            int y = p.groundY(3, z) - base;
            p.set(2, y, z, canvas);
            p.set(4, y, z, canvas);
            p.set(3, y + 1, z, canvas);
            p.set(3, y, z, Placer.air());
        }
        // The fallen one: its pole on the ground under the canvas.
        for (int x = -4; x <= -1; x++) {
            for (int z = -2; z <= 1; z++) {
                int y = p.groundY(x, z) - base;
                if (x == -2) {
                    p.set(x, y, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                    p.set(x, y + 1, z, Blocks.WHITE_CARPET.defaultBlockState());
                } else if (rnd.nextFloat() < 0.8f) {
                    p.set(x, y, z, (rnd.nextInt(4) == 0 ? Blocks.LIGHT_GRAY_CARPET : Blocks.WHITE_CARPET).defaultBlockState());
                }
            }
        }
        int fy = p.groundY(0, -3) - base;
        p.set(0, fy, -3, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        int by = p.groundY(0, 2) - base;
        p.set(0, by, 2, Blocks.BROWN_CARPET.defaultBlockState());
        p.set(0, by, 3, Blocks.WHITE_CARPET.defaultBlockState());
        // Snow drifted over the camp.
        for (int i = 0; i < 18; i++) {
            int x = rnd.nextInt(13) - 6;
            int z = rnd.nextInt(13) - 6;
            int y = p.groundY(x, z) - base;
            if (p.inside(p.world(x, y, z)) && p.get(x, y, z).isAir()) {
                p.set(x, y, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + rnd.nextInt(3)));
            }
        }
        int py = p.groundY(1, 3) - base;
        p.loot(1, py, 3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), EXPEDITION, rnd);
    }

    /**
     * A Starwatch dome (#3393): the Starwatch's high observatory, ruined. A paved floor, the north half of its wall
     * standing and the south half broken to stubs, two copper ribs of the dome still arched over it and a third fallen
     * across the paving, the telescope on its mount still aimed at the northern sky, and on a lectern the keeper's chart
     * log, a Starwatch chart page. Up here the sky is never shut. Verb: observe.
     */
    static void starwatchDome(LandmarkPiece piece, Placer p, RandomSource rnd) {
        int r = 4;
        // The floor: stone bricks, cracked and mossy here and there, on its own footing.
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z > r * r + 1) {
                    continue;
                }
                p.footing(x, 0, z, Blocks.STONE_BRICKS.defaultBlockState(), 8);
                int roll = rnd.nextInt(6);
                p.set(x, 0, z, (roll == 0 ? Blocks.CRACKED_STONE_BRICKS : roll == 1 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS)
                        .defaultBlockState());
            }
        }
        // The wall: two high on the north half, broken to stubs on the south.
        for (int a = 0; a < 32; a++) {
            double t = a * Math.PI * 2 / 32;
            int x = (int) Math.round(Math.cos(t) * r), z = (int) Math.round(Math.sin(t) * r);
            int high = z < 0 ? 2 : rnd.nextInt(3) == 0 ? 1 : 0;
            for (int y = 1; y <= high; y++) {
                p.set(x, y, z, (rnd.nextInt(5) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState());
            }
        }
        // Two ribs of the dome still arched over the north half, west and east; the third lies fallen to the south.
        BlockState rib = Blocks.WEATHERED_CUT_COPPER.defaultBlockState();
        for (int side : new int[] {-1, 1}) {
            for (int i = 0; i <= 8; i++) {
                double t = i * Math.PI / 16;   // a quarter circle from the wall top to the crown
                int x = side * (int) Math.round(Math.cos(t) * r * 0.6), z = -(int) Math.round(Math.cos(t) * r * 0.8);
                p.set(x, 3 + (int) Math.round(Math.sin(t) * 4), z, rib);
            }
        }
        for (int z = 1; z <= r - 1; z++) {
            p.set(z % 2 == 0 ? 1 : 2, 1, z, Blocks.OXIDIZED_CUT_COPPER_SLAB.defaultBlockState());
        }
        // The telescope: a copper tube on a stone mount, still aimed north and up.
        p.set(0, 1, 0, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        p.set(0, 2, 0, Blocks.STONE_BRICK_WALL.defaultBlockState());
        BlockState tube = Blocks.WAXED_COPPER_BLOCK.defaultBlockState();
        for (int t = -1; t <= 4; t++) {
            p.set(0, 3 + t, -t, t == 4 ? Blocks.TINTED_GLASS.defaultBlockState() : tube);
        }
        p.set(0, 3, 1, Blocks.LIGHTNING_ROD.defaultBlockState());   // the eyepiece
        // Snow drifted against the standing wall.
        for (int i = 0; i < 10; i++) {
            int x = rnd.nextInt(2 * r - 1) - (r - 1);
            int z = -rnd.nextInt(r);
            if (p.get(x, 1, z).isAir()) {
                p.set(x, 1, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + rnd.nextInt(2)));
            }
        }
        int height = piece.origin().getY() - 1;
        p.sign(2, 1, -3, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, p.turn(Direction.SOUTH)),
                SignLines.of(piece.name(), String.format(Locale.ROOT, "Height %,d", height)));
        LandmarkPages.Book log = LandmarkPages.starwatchChart(piece.story(), String.format(Locale.ROOT, "%,d", height),
                new java.util.SplittableRandom(rnd.nextLong()));
        Ruin.lectern(p, -2, 1, 1, Direction.SOUTH, Charting.mark(LandmarkLore.item(log), piece, 3));
    }

    private static Block pick(Block[] blocks, RandomSource rnd) {
        return blocks[rnd.nextInt(blocks.length)];
    }
}
