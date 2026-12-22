package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.PeriodGlass;
import com.cybersicilian.exile_wilderness.block.SeaBlocks;
import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import com.cybersicilian.exile_core.spellcraft.Scan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Places at sea and on the coast (docs/oceans.md): one small landmark for each sea or coast biome that had none, and
 * the Lighthouse of the landmark table. Each shows the work its water is for (kelp cut and dried, fish run into a
 * weir, a hole kept open in the ice, a pocket of air on the sea floor), so the place teaches the verb with no text.
 * Loot goes through {@link Placer#loot}, so every holder is a take-only find (docs/loot-finds.md).
 *
 * <p>Local frames. A kind that stands on the water ({@link #kelpCuttersRaft}, {@link #fishWeir},
 * {@link #iceFishersCamp}) has its origin one above the water's top: y = -1 is the top block of water. The
 * {@link #sunkBell} lies on the sea floor ({@link LandmarkKind#seabed}): y = 0 is the first block of water over the
 * ground. The rest stand on dry ground, as every wayside landmark.
 */
final class SeaLandmarks {
    /** The longest chain a mooring or a hoist lays, in blocks. */
    private static final int LONGEST_CHAIN = 96;

    private SeaLandmarks() {}

    private static ResourceKey<LootTable> loot(String id) {
        return ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/biome_" + id));
    }

    private static BlockState barrelUp() {
        return Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
    }

    private static BlockState logAxis(Placer pl, Block log, Direction local) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(local).getAxis());
    }

    private static BlockState coldFire() {
        return Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false);
    }

    /** A chain link standing in water. */
    private static BlockState wetChain() {
        return Blocks.CHAIN.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
    }

    /** The ground under a local column, as a local y: the first free block over it. */
    private static int ground(Placer pl, int x, int z) {
        return pl.groundY(x, z) - pl.origin.getY();
    }

    /**
     * A stake driven into the bed: fence posts from local y {@code top} down to the ground (twenty-four at most), wet below
     * {@code waterTop}, the local y of the highest block of water.
     */
    private static void stake(Placer pl, int x, int z, int top, int waterTop) {
        int g = Math.max(ground(pl, x, z), top - 24);
        for (int y = top; y >= g; y--) {
            pl.set(x, y, z, Blocks.SPRUCE_FENCE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, y <= waterTop));
        }
    }

    /**
     * A mooring under something afloat: a chain from local y {@code from} down through the water to an anchor stone on
     * the bed. The origin stands one above the water, so the bed is at {@code -waterOver - 1}.
     */
    private static void mooring(Placer pl, int x, int from, int z) {
        int deep = Math.min(pl.waterOver(x, z), LONGEST_CHAIN);
        if (deep < 3) {
            return;
        }
        for (int y = from; y > -deep; y--) {
            pl.set(x, y, z, wetChain());
        }
        pl.set(x, -deep, z, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
    }

    /**
     * A marker float over something on the sea floor: a chain from local y {@code from} up through the water to a log
     * float at the surface and a lantern on it. The origin lies on the bed, so the water's top is {@code waterOver - 1}.
     * The tell that something lies below: follow the chain down (docs/oceans.md). Nothing where the water is under
     * {@code from + 3} deep.
     */
    static void markerFloat(Placer pl, int x, int from, int z) {
        int top = Math.min(pl.waterOver(x, z), LONGEST_CHAIN) - 1;
        if (top < from + 2) {
            return;
        }
        for (int y = from; y < top; y++) {
            pl.set(x, y, z, wetChain());
        }
        pl.set(x, top, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        pl.set(x, top + 1, z, Blocks.LANTERN.defaultBlockState());
    }

    /** Kelp Forest: a cutters' raft moored over the kelp, a drying rack hung with kelp, bales and a cold fire. */
    static void kelpCuttersRaft(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState floatLog = logAxis(pl, Blocks.SPRUCE_LOG, Direction.SOUTH);
        Ruin.fill(pl, -1, -1, -3, 1, -1, 3, Blocks.SPRUCE_PLANKS.defaultBlockState());
        Ruin.fill(pl, -2, -1, -3, -2, -1, 3, floatLog);
        Ruin.fill(pl, 2, -1, -3, 2, -1, 3, floatLog);
        // The rack across the stern: two posts, a beam, kelp hung under it to dry.
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        for (int x : new int[] {-2, 2}) {
            pl.set(x, 0, -2, post);
            pl.set(x, 1, -2, post);
        }
        Ruin.fill(pl, -2, 2, -2, 2, 2, -2, logAxis(pl, Blocks.STRIPPED_SPRUCE_LOG, Direction.EAST));
        Ruin.fill(pl, -1, 1, -2, 1, 1, -2, Blocks.DRIED_KELP_BLOCK.defaultBlockState());
        // Bales tied for the boat home, the cutters' fire, their crate.
        pl.set(-1, 0, 2, Blocks.DRIED_KELP_BLOCK.defaultBlockState());
        pl.set(-1, 1, 2, Blocks.DRIED_KELP_BLOCK.defaultBlockState());
        pl.set(-1, 0, 1, Blocks.DRIED_KELP_BLOCK.defaultBlockState());
        pl.set(1, 0, 0, coldFire());
        pl.loot(1, 0, 2, barrelUp(), loot("kelp_cutters_raft"), RandomSource.create(piece.seed));
        pl.set(0, 0, 3, Blocks.SPRUCE_FENCE.defaultBlockState());
        pl.set(0, 1, 3, Blocks.LANTERN.defaultBlockState());
        mooring(pl, 0, -2, 0);
    }

    /**
     * Shoals: a fish weir. Two lines of stakes close from fourteen blocks apart to a gap of one, the gap opens into a
     * staked pen with fish in it, and the keeper's stage stands on stilts beside the pen.
     */
    static void fishWeir(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        // The arms: from (7, -6) and (-7, -6) in to (1, 3) and (-1, 3).
        for (int i = 0; i <= 9; i++) {
            int x = 7 - Math.round(i * 6 / 9.0f);
            stake(pl, x, -6 + i, 0, -1);
            stake(pl, -x, -6 + i, 0, -1);
        }
        // The pen: a ring of stakes round (0, 5), open at its mouth toward the arms.
        for (int x = -1; x <= 1; x++) {
            for (int z = 4; z <= 6; z++) {
                boolean mouth = x == 0 && z == 4;
                boolean middle = x == 0 && z == 5;
                if (!mouth && !middle) {
                    stake(pl, x, z, 0, -1);
                }
            }
        }
        RandomSource fish = RandomSource.create(piece.seed);
        pl.spawn(EntityType.COD, 0, -1, 5, fish);
        pl.spawn(EntityType.COD, 0, -2, 5, fish);
        // The stage: planks one above the water on four stilts, a rack with the day's catch drying, the crate.
        Ruin.fill(pl, 3, 0, 4, 5, 0, 6, Blocks.SPRUCE_PLANKS.defaultBlockState());
        for (int x : new int[] {3, 5}) {
            for (int z : new int[] {4, 6}) {
                stake(pl, x, z, -1, -1);
            }
        }
        pl.set(5, 1, 4, Blocks.SPRUCE_FENCE.defaultBlockState());
        pl.set(5, 1, 6, Blocks.SPRUCE_FENCE.defaultBlockState());
        pl.set(5, 2, 4, Blocks.SPRUCE_SLAB.defaultBlockState());
        pl.set(5, 2, 5, Blocks.SPRUCE_SLAB.defaultBlockState());
        pl.set(5, 2, 6, Blocks.SPRUCE_SLAB.defaultBlockState());
        pl.loot(4, 1, 5, barrelUp(), loot("fish_weir"), RandomSource.create(piece.seed));
        pl.set(3, 1, 6, Blocks.LANTERN.defaultBlockState());
    }

    /**
     * Ice Shelf: an ice fishers' camp. A floor of packed ice, a hole in its middle kept open under a slab roof on four
     * posts (the roof is what keeps the freeze off it), a hide windbreak on the north side, a sledge and a cold fire.
     */
    static void iceFishersCamp(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.fill(pl, -3, -1, -3, 3, -1, 3, Blocks.PACKED_ICE.defaultBlockState());
        pl.set(0, -1, 0, Blocks.WATER.defaultBlockState());
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                pl.set(x, 0, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                pl.set(x, 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
            }
        }
        Ruin.fill(pl, -1, 2, -1, 1, 2, 1, Blocks.SPRUCE_SLAB.defaultBlockState());
        // The windbreak: hides laced between two posts.
        for (int y = 0; y <= 1; y++) {
            pl.set(-2, y, -3, Blocks.SPRUCE_FENCE.defaultBlockState());
            pl.set(2, y, -3, Blocks.SPRUCE_FENCE.defaultBlockState());
            Ruin.fill(pl, -1, y, -3, 1, y, -3, (y == 0 ? Blocks.BROWN_WOOL : Blocks.WHITE_WOOL).defaultBlockState());
        }
        // The sledge, loaded, and the fire they cooked on.
        pl.set(2, 0, 2, Blocks.SPRUCE_SLAB.defaultBlockState());
        pl.set(3, 0, 2, Blocks.SPRUCE_SLAB.defaultBlockState());
        pl.set(3, 1, 2, Blocks.BROWN_WOOL.defaultBlockState());
        pl.set(-2, 0, 2, coldFire());
        pl.loot(-3, 0, 0, barrelUp(), loot("ice_fishers_camp"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, -1, -3, 3, 2, 3, 0f, 0f, (x, z) -> Math.abs(x) <= 1 && Math.abs(z) <= 1);
    }

    /**
     * Vent Field: an Artificer diving bell left on the sea floor. A copper chamber on four legs, entered from below
     * through the pool in its deck; the air is still in it (water does not climb into a bell), with a wet light, a
     * cot and the divers' crate. Its hoist chain runs up to a float on the surface, which is how it is found.
     */
    static void sunkBell(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        RandomSource metal = RandomSource.create(piece.seed ^ 0xBE11L);
        Ruin.floor(pl, -2, -2, 2, 2, -1, Blocks.COBBLED_DEEPSLATE.defaultBlockState(), Blocks.TUFF.defaultBlockState(), 3);
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {-2, 2}) {
                pl.set(x, 0, z, Blocks.OXIDIZED_CUT_COPPER.defaultBlockState());
                pl.set(x, 1, z, Blocks.OXIDIZED_CUT_COPPER.defaultBlockState());
            }
        }
        // The deck with its pool, the walls, the roof and its crown.
        Ruin.fill(pl, -2, 2, -2, 2, 2, 2, Ruin::verdigris, metal);
        pl.set(0, 2, 0, Blocks.WATER.defaultBlockState());
        for (int y = 3; y <= 5; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.abs(x) == 2 || Math.abs(z) == 2) {
                        pl.set(x, y, z, Ruin.verdigris(metal));
                    }
                }
            }
        }
        Ruin.fill(pl, -2, 6, -2, 2, 6, 2, Ruin::verdigris, metal);
        Ruin.fill(pl, -1, 7, -1, 1, 7, 1, Blocks.OXIDIZED_CUT_COPPER.defaultBlockState());
        // The air, the ports, the light that burns wet.
        Ruin.clear(pl, -1, 3, -1, 1, 5, 1);
        pl.set(2, 4, 0, PeriodGlass.CRUDE_GLASS.get().defaultBlockState());
        pl.set(-2, 4, 0, PeriodGlass.CRUDE_GLASS.get().defaultBlockState());
        pl.set(0, 6, 0, Blocks.SEA_LANTERN.defaultBlockState());
        Ruin.bed(pl, DecorStyles.RUSTIC, -1, 3, -1, Direction.EAST, rnd, Blocks.RED_BED);
        pl.loot(1, 3, 1, barrelUp(), loot("sunk_bell"), RandomSource.create(piece.seed));
        markerFloat(pl, 0, 8, 0);
    }

    /** Tidal Flats: a clam diggers' stage on stilts over the mud, a step up to it, baskets and the dug clay below. */
    static void clamDiggersStage(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.fill(pl, -1, 1, -1, 1, 1, 1, Blocks.SPRUCE_PLANKS.defaultBlockState());
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                Ruin.post(pl, x, 0, z, Blocks.SPRUCE_FENCE.defaultBlockState(), 4);
            }
        }
        pl.set(0, 0, 2, Blocks.SPRUCE_SLAB.defaultBlockState());
        pl.footing(0, 0, 2, Blocks.MUD.defaultBlockState(), 3);
        // A rack at the back, and the crate.
        pl.set(-1, 2, -1, Blocks.SPRUCE_FENCE.defaultBlockState());
        pl.set(1, 2, -1, Blocks.SPRUCE_FENCE.defaultBlockState());
        Ruin.fill(pl, -1, 3, -1, 1, 3, -1, Blocks.SPRUCE_SLAB.defaultBlockState());
        pl.loot(0, 2, 0, barrelUp(), loot("clam_diggers_stage"), RandomSource.create(piece.seed));
        // Where they dug: clay turned up out of the mud round the stage.
        int[][] dug = {{-3, 0}, {3, -1}, {-2, 3}, {2, 3}, {0, -3}};
        for (int[] d : dug) {
            if (rnd.nextFloat() < 0.8f) {
                pl.set(d[0], ground(pl, d[0], d[1]) - 1, d[1], Blocks.CLAY.defaultBlockState());
            }
        }
    }

    /**
     * Salt Marsh: a glasswort burners' pit. A ring of mud brick round a burnt floor and a cold fire, the cut glasswort
     * stacked to dry beside it, the plant still growing round the rim, and the ash pot.
     */
    static void glasswortBurnersPit(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -3, 3, 3, 3);
        Ruin.floor(pl, -2, -2, 2, 2, -1, Blocks.MUD_BRICKS.defaultBlockState(), Blocks.PACKED_MUD.defaultBlockState(), 3);
        Ruin.fill(pl, -1, -1, -1, 1, -1, 1, Blocks.LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState());
        pl.set(0, -1, 0, Blocks.COARSE_DIRT.defaultBlockState());
        pl.set(0, 0, 0, coldFire());
        pl.set(-2, 0, -2, Blocks.MUD_BRICK_SLAB.defaultBlockState());
        pl.set(2, 0, -2, Blocks.MUD_BRICK_SLAB.defaultBlockState());
        pl.set(2, 0, 2, Blocks.HAY_BLOCK.defaultBlockState());
        pl.set(2, 1, 2, Blocks.HAY_BLOCK.defaultBlockState());
        pl.set(1, 0, 2, Blocks.HAY_BLOCK.defaultBlockState());
        pl.loot(-2, 0, 2, Blocks.DECORATED_POT.defaultBlockState(), loot("glasswort_burners_pit"), RandomSource.create(piece.seed));
        int[][] rim = {{-3, -1}, {-3, 1}, {3, 0}, {0, -3}, {1, 3}};
        for (int[] r : rim) {
            int y = ground(pl, r[0], r[1]);
            if (pl.waterOver(r[0], r[1]) == 0 && Math.abs(y) <= 1) {
                pl.set(r[0], y, r[1], SeaBlocks.GLASSWORT.get().defaultBlockState());
            }
        }
    }

    /**
     * Black Sand Coast: an iron-sand sluice. A filled head box, a plank trough between two rails with riffle slabs
     * across it, and the washed black sand heaped at its foot.
     */
    static void ironSandSluice(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -2, 0, -4, 2, 3, 4);
        Ruin.floor(pl, -1, -3, 1, 3, -1, Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.BASALT.defaultBlockState(), 4);
        BlockState rail = logAxis(pl, Blocks.STRIPPED_SPRUCE_LOG, Direction.SOUTH);
        Ruin.fill(pl, -1, 0, -2, -1, 0, 2, rail);
        Ruin.fill(pl, 1, 0, -2, 1, 0, 2, rail);
        for (int z = -2; z <= 2; z += 2) {
            pl.set(0, 0, z, Blocks.SPRUCE_SLAB.defaultBlockState());
        }
        pl.set(0, 0, -3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        BlockState sand = SeaBlocks.BLACK_SAND.get().defaultBlockState();
        pl.set(0, 0, 3, sand);
        pl.set(-1, 0, 3, sand);
        pl.set(1, 0, 3, sand);
        pl.set(0, 1, 3, sand);
        pl.loot(2, 0, 0, barrelUp(), loot("iron_sand_sluice"), RandomSource.create(piece.seed));
        pl.footing(2, 0, 0, Blocks.BASALT.defaultBlockState(), 4);
        Ruin.weather(pl, rnd, -2, -1, -4, 2, 2, 4, 0f, 0f, (x, z) -> false);
    }

    /**
     * The Lighthouse: a square tower of stone brick banded with pale calcite, twelve courses to a gallery, the lamp
     * room above it under a copper cap. The fire on the lamp's hay still burns, so its smoke stands over the coast by
     * day; the keeper's log is on a lectern by the door, and it charts what the keeper could see from the gallery.
     */
    static void lighthouse(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -2, 0, -2, 2, 17, 2);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                pl.set(x, -1, z, Ruin.stoneBrick(rnd));
                pl.footing(x, -1, z, Blocks.COBBLESTONE.defaultBlockState(), 6);
            }
        }
        for (int y = 0; y <= 11; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.abs(x) == 2 || Math.abs(z) == 2) {
                        pl.set(x, y, z, y % 4 == 3 ? Blocks.CALCITE.defaultBlockState() : Ruin.stoneBrick(rnd));
                    }
                }
            }
        }
        // The door on the south side, a slit to seaward half way up, the ladder up the north wall.
        pl.set(0, 0, 2, Placer.air());
        pl.set(0, 1, 2, Placer.air());
        pl.set(2, 6, 0, Placer.air());
        pl.set(-2, 9, 0, Placer.air());
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH));
        // The gallery: a floor two wider than the tower, the ladder coming up through it.
        Ruin.fill(pl, -3, 12, -3, 3, 12, 3, Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        Ruin.fill(pl, -2, 12, -2, 2, 12, 2, Blocks.SMOOTH_STONE.defaultBlockState());
        for (int y = 0; y <= 12; y++) {
            pl.set(0, y, -1, ladder);
        }
        // The lamp room: four copper posts, the lamp on its hay, the cap and its rod.
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                Ruin.fill(pl, x, 13, z, x, 15, z, Blocks.WEATHERED_CUT_COPPER.defaultBlockState());
            }
        }
        pl.set(0, 13, 0, Blocks.HAY_BLOCK.defaultBlockState());
        pl.set(0, 14, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
        // The keeper's removable focusing lens hangs on the inside face of a lamp-room post.
        BlockPos lensPos = pl.world(0, 15, -1);
        if (pl.inside(lensPos)) {
            ItemFrame lens = new ItemFrame(pl.level.getLevel(), lensPos, pl.turn(Direction.EAST));
            lens.setItem(new ItemStack(Scan.FOCUS_LENS.get()));
            pl.level.addFreshEntity(lens);
        }
        Ruin.fill(pl, -2, 16, -2, 2, 16, 2, Blocks.WEATHERED_CUT_COPPER_SLAB.defaultBlockState());
        Ruin.fill(pl, -1, 16, -1, 1, 16, 1, Blocks.WEATHERED_CUT_COPPER.defaultBlockState());
        pl.set(0, 17, 0, Blocks.LIGHTNING_ROD.defaultBlockState());
        // The keeper's floor: the log on its lectern, the keeper's crate.
        Ruin.lectern(pl, -1, 0, 0, Direction.EAST, LandmarkLore.lighthouseLog(piece, RandomSource.create(piece.seed)));
        pl.loot(1, 0, 0, barrelUp(), loot("lighthouse"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 11, 3, 0.04f, 0.02f, (x, z) -> Math.abs(x) <= 1 && Math.abs(z) <= 1);
    }
}
