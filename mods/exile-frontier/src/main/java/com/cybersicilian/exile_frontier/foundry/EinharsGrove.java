package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.lore.LoreBooks;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * What stands in the Grove of Einhar by the Wake Road (docs/grove-of-einhar.md § What stands in it), built once with
 * the Foundry: Einhar's Oak and his grave, the woodward's lodge with his tally, the colliers' hearth with the last
 * burn's charcoal, and the name stone at the road's start; then {@link GroveLore}'s cant posts and boundary stone, and
 * the Urun and plain books and signs that let a reader work the order's old speech out (docs/urun.md). All of it lies in the chunks the Foundry's build has loaded
 * (x and z from -64 to 79 round the hall), clear of the road, its ruins and the Wake Grove's pad. Each piece stands on
 * its own levelled ground; one whose site is open water is left out. Coordinates are from the hall's centre.
 */
final class EinharsGrove {
    /** Einhar's Oak: its trunk's north-west column, west of the road at the arch. */
    static final int OAK_X = -24, OAK_Z = 30;
    /** The woodward's lodge: its north-west corner, east of the road, past the Wake Grove's pad. */
    static final int LODGE_X = 24, LODGE_Z = 40, LODGE = 7;
    /**
     * The colliers' hearth: its middle, west of the road, past the ruins. Its levelled ground (HEARTH_R + 1) ends about
     * 63 blocks out, inside the Grove's 64-block radius (exile_wilderness geography/privileged.json).
     */
    static final int HEARTH_X = -26, HEARTH_Z = 52, HEARTH_R = 4;
    /** The name stone: on the road's west verge, where it leaves the library's apron. */
    static final int STONE_X = -4, STONE_Z = 24;
    /** Einhar's Tally, the lore book in the lodge (exile_core/exile/books/einhar_tally.json). */
    static final String TALLY = "exile_core:einhar_tally";
    /**
     * The other books in the lodge chest (docs/grove-of-einhar.md § Lore): Hodd's words for reading the posts, and in
     * Urun the woodward's oath and the masters' last letter; and the colliers' reckoning at the hearth.
     */
    static final String[][] LODGE_BOOKS = {
            {"exile_core:grove_posts_words", "Words for the Posts"},
            {"exile_core:grove_woodward_oath", "Hunurun Eru"},
            {"exile_core:grove_masters_letter", "Einharur"}};
    static final String RECKONING = "exile_core:grove_colliers_reckoning";
    /** The book Exile Legends writes for this world from the Founding Record ({@code record/LoreBooks.GROVE_RECORD}). */
    static final String GROVE_RECORD = "exile_legends:record/0_grove_record";
    /** Its tally of the road in Urun, written the same way ({@code record/LoreBooks.GROVE_TALLY}, #3462). */
    static final String GROVE_TALLY = "exile_legends:record/0_grove_tally";

    private static final BlockState LEAVES = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);

    final FoundryBuilder b;
    final ServerLevel level;
    final int ox;
    final int oz;

    private EinharsGrove(ServerLevel level, BlockPos origin) {
        this.b = new FoundryBuilder(level);
        this.level = level;
        this.ox = origin.getX();
        this.oz = origin.getZ();
    }

    /** Builds every piece round the hall centred on {@code origin} (the world's (0, 0) in play). */
    static void build(ServerLevel level, BlockPos origin) {
        EinharsGrove g = new EinharsGrove(level, origin);
        int built = (g.oak() ? 1 : 0) + (g.lodge() ? 1 : 0) + (g.hearth() ? 1 : 0) + (g.nameStone() ? 1 : 0);
        ExileFrontier.LOG.info("Grove of Einhar: built {} of its 4 pieces by the Wake Road", built);
        GroveLore.build(g); // after the pieces, so the posts keep off them
    }

    /** The book itself: Exile Core's lore book naming Einhar's Tally. */
    static ItemStack tally() {
        return book(TALLY, "Einhar's Tally");
    }

    /** Exile Core's lore book item for the book {@code id}, named {@code title}. */
    static ItemStack book(String id, String title) {
        ItemStack book = new ItemStack(LoreBooks.BOOK.get());
        CompoundTag tag = new CompoundTag();
        tag.putString("book", id);
        book.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        book.set(DataComponents.ITEM_NAME, Component.literal(title));
        return book;
    }

    // ---- Einhar's Oak and his grave ----------------------------------------------------------------------------

    /** A great oak with a two-block trunk, a root flare, four limbs and a broad crown, and the grave at its foot. */
    private boolean oak() {
        int x0 = ox + OAK_X;
        int z0 = oz + OAK_Z;
        if (wet(x0, z0)) {
            return false;
        }
        int floor = Earthworks.bed(level, x0, z0);
        level(x0 + 2, z0 + 1, 5, floor); // a clearing round the trunk and the grave
        int height = 10 + b.roll(x0, floor, z0, 3);
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                b.set(x0 + dx, floor, z0 + dz, Blocks.ROOTED_DIRT);
                for (int y = floor + 1; y <= floor + height; y++) {
                    b.set(x0 + dx, y, z0 + dz, Blocks.OAK_LOG);
                }
            }
        }
        // The root flare: bark-sided buttresses on each side of the trunk, some two high.
        int[][] flare = {{-1, 0}, {-1, 1}, {2, 0}, {2, 1}, {0, -1}, {1, -1}, {0, 2}, {1, 2}};
        for (int[] f : flare) {
            int x = x0 + f[0];
            int z = z0 + f[1];
            if (b.roll(x, floor, z, 4) > 0) {
                b.set(x, floor + 1, z, Blocks.OAK_WOOD);
                if (b.roll(x, floor + 1, z, 3) == 0) {
                    b.set(x, floor + 2, z, Blocks.OAK_WOOD);
                }
            }
        }
        // Four limbs out and up from the top of the trunk, each ending in a crown of its own.
        int top = floor + height;
        Direction[] ways = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int i = 0; i < ways.length; i++) {
            Direction d = ways[i];
            int y = top - 3 + b.roll(x0, top, z0 + i, 3);
            int x = x0 + (d.getStepX() > 0 ? 1 : 0);
            int z = z0 + (d.getStepZ() > 0 ? 1 : 0);
            int reach = 4 + b.roll(x, y, z, 2);
            BlockState limb = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, d.getAxis());
            for (int s = 1; s <= reach; s++) {
                x += d.getStepX();
                z += d.getStepZ();
                if (s % 2 == 0) {
                    y++;
                }
                b.set(x, y, z, limb);
            }
            crown(x, y + 1, z, 3);
        }
        crown(x0, top + 1, z0, 4);
        crown(x0 + 1, top + 2, z0 + 1, 3);
        grave(x0 + 3, z0 + 1, floor);
        return true;
    }

    /** A round crown of leaves that never fall, ragged at its rim; leaves go only where nothing solid stands. */
    private void crown(int cx, int cy, int cz, int r) {
        for (int x = cx - r; x <= cx + r; x++) {
            for (int y = cy - r + 1; y <= cy + r - 1; y++) {
                for (int z = cz - r; z <= cz + r; z++) {
                    int d2 = (x - cx) * (x - cx) + 2 * (y - cy) * (y - cy) + (z - cz) * (z - cz);
                    if (d2 > r * r + 1 || d2 > r * r - 2 && b.roll(x, y, z, 3) == 0) {
                        continue;
                    }
                    BlockPos p = new BlockPos(x, y, z);
                    if (level.getBlockState(p).canBeReplaced() && level.getFluidState(p).isEmpty()) {
                        b.set(x, y, z, LEAVES);
                    }
                }
            }
        }
    }

    /** A low mound running east from a headstone by the trunk, and the sign on the stone's face to the road. */
    private void grave(int x, int z, int floor) {
        b.set(x, floor + 1, z, Blocks.MOSSY_STONE_BRICKS);
        b.set(x, floor + 2, z, Blocks.MOSSY_STONE_BRICK_SLAB);
        for (int dx = 1; dx <= 3; dx++) {
            b.set(x + dx, floor, z, Blocks.ROOTED_DIRT);
            b.set(x + dx, floor + 1, z, dx == 1 ? Blocks.AIR : dx == 2 ? Blocks.MOSS_CARPET : Blocks.CORNFLOWER);
        }
        sign(x + 1, floor + 1, z, Direction.EAST, "Einhar", "the woodward", "planted for bells", "not yet cast");
        sign(x, floor + 1, z - 1, Direction.NORTH, GroveLore.lines("grave")); // the order's words, in Urun
    }

    // ---- The woodward's lodge ---------------------------------------------------------------------------------

    /** One room on a stone footing, its north wall and half its roof fallen in, the tally in the chest. */
    private boolean lodge() {
        int x0 = ox + LODGE_X;
        int z0 = oz + LODGE_Z;
        int m = LODGE - 1;
        if (wet(x0 + m / 2, z0 + m / 2)) {
            return false;
        }
        int floor = Earthworks.bed(level, x0 + m / 2, z0 + m / 2);
        level(x0 + m / 2, z0 + m / 2, LODGE / 2 + 2, floor);
        for (int x = x0; x <= x0 + m; x++) {
            for (int z = z0; z <= z0 + m; z++) {
                boolean edge = x == x0 || x == x0 + m || z == z0 || z == z0 + m;
                b.set(x, floor, z, edge ? Blocks.MOSSY_COBBLESTONE : Blocks.COARSE_DIRT);
                if (!edge) {
                    continue;
                }
                boolean corner = (x == x0 || x == x0 + m) && (z == z0 || z == z0 + m);
                boolean door = x == x0 && (z == z0 + 3);
                int high = z == z0 ? 1 + b.roll(x, floor, z, 2) : 3; // the north wall has fallen to a course or two
                for (int y = floor + 1; y <= floor + 3; y++) {
                    if (corner) {
                        b.set(x, y, z, Blocks.STRIPPED_OAK_LOG);
                    } else if (!(door && y <= floor + 2) && y - floor <= high) {
                        b.set(x, y, z, y == floor + 1 ? Blocks.STRIPPED_OAK_WOOD : Blocks.OAK_PLANKS);
                    }
                }
            }
        }
        // The south half of the roof still stands; the north half lies on the floor.
        BlockState roof = Blocks.SPRUCE_SLAB.defaultBlockState();
        for (int x = x0; x <= x0 + m; x++) {
            for (int z = z0 + 3; z <= z0 + m; z++) {
                b.set(x, floor + 4, z, roof);
            }
        }
        b.set(x0 + 2, floor + 1, z0 + 1, roof);
        b.set(x0 + 3, floor + 1, z0 + 2, roof.setValue(SlabBlock.TYPE, SlabType.TOP));
        b.set(x0 + 4, floor + 1, z0 + 1, Blocks.OAK_PLANKS);
        // Inside: a cold hearth, a straw pallet, empty tool pegs and the chest with the tally.
        b.set(x0 + m - 1, floor + 1, z0 + 1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        b.set(x0 + m - 1, floor + 1, z0 + m - 1, Blocks.HAY_BLOCK);
        b.set(x0 + m - 1, floor + 1, z0 + m - 2, Blocks.HAY_BLOCK);
        for (int z = z0 + 2; z <= z0 + 4; z++) {
            b.set(x0 + m - 1, floor + 2, z, Blocks.TRIPWIRE_HOOK.defaultBlockState()
                    .setValue(TripWireHookBlock.FACING, Direction.WEST));
        }
        // A find, not a chest (docs/loot-finds.md): each player finds their own tally, books and sticks.
        b.set(x0 + 1, floor + 1, z0 + m - 1, com.cybersicilian.exile_core.world.rewrite.LootHolds.find(
                Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST),
                com.cybersicilian.exile_core.loot.find.FindBlock.Look.CRATE));
        if (level.getBlockEntity(new BlockPos(x0 + 1, floor + 1, z0 + m - 1))
                instanceof com.cybersicilian.exile_core.loot.find.FindBlockEntity chest) {
            chest.setFixed(0, tally());
            for (int i = 0; i < LODGE_BOOKS.length; i++) {
                chest.setFixed(1 + i, book(LODGE_BOOKS[i][0], LODGE_BOOKS[i][1]));
            }
            chest.setFixed(4, new ItemStack(Items.STICK, 6));
        }
        sign(x0 + 1, floor + 2, z0 + m - 1, Direction.NORTH, GroveLore.lines("key")); // Hodd's letters, over the chest
        sign(x0 + 2, floor + 2, z0 + m - 1, Direction.NORTH, GroveLore.lines("key_marks")); // and the marks a vowel leaves
        b.set(x0 - 2, floor + 1, z0 + 2, Blocks.STRIPPED_OAK_LOG); // the chopping block outside the door
        return true;
    }

    // ---- The colliers' hearth ---------------------------------------------------------------------------------

    /** A level ring of black earth where the pits burned, two piles from the last burn and a stack of cordwood. */
    private boolean hearth() {
        int cx = ox + HEARTH_X;
        int cz = oz + HEARTH_Z;
        if (wet(cx, cz)) {
            return false;
        }
        int floor = Earthworks.bed(level, cx, cz);
        level(cx, cz, HEARTH_R + 1, floor);
        for (int dx = -HEARTH_R; dx <= HEARTH_R; dx++) {
            for (int dz = -HEARTH_R; dz <= HEARTH_R; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 <= HEARTH_R * HEARTH_R) {
                    b.set(cx + dx, floor, cz + dz, d2 <= 5 ? Blocks.COARSE_DIRT : Blocks.PODZOL);
                }
            }
        }
        Block pile = block("exile_core:charcoal_pile");
        if (pile != null) {
            b.set(cx, floor + 1, cz, pile);
            b.set(cx + 1, floor + 1, cz - 1, pile);
        }
        BlockState cord = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int dx = -1; dx <= 1; dx++) {
            b.set(cx + dx, floor + 1, cz + 3, cord);
            if (dx < 1) {
                b.set(cx + dx, floor + 2, cz + 3, cord);
            }
        }
        // The colliers' charm cut on a board on the stack, and their reckoning in a barrel beside it.
        sign(cx, floor + 1, cz + 4, Direction.SOUTH, GroveLore.lines("charm"));
        b.set(cx - 2, floor + 1, cz + 3, com.cybersicilian.exile_core.world.rewrite.LootHolds.forLoot(
                Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP))); // a find (docs/loot-finds.md)
        if (level.getBlockEntity(new BlockPos(cx - 2, floor + 1, cz + 3))
                instanceof com.cybersicilian.exile_core.loot.find.FindBlockEntity barrel) {
            barrel.setFixed(0, book(RECKONING, "The Colliers' Reckoning"));
            // The Grove's per-world book (#2138): Exile Legends writes it from the Founding Record after the Grove
            // is built, under this id; until then, and without Legends, the copy reads as nothing.
            if (net.neoforged.fml.ModList.get().isLoaded("exile_legends")) {
                barrel.setFixed(1, book(GROVE_RECORD, "The Grove Record"));
                barrel.setFixed(2, book(GROVE_TALLY, "Terun Shayim"));   // its tally of the road, in Urun (#3462)
            }
        }
        return true;
    }

    // ---- The name stone ---------------------------------------------------------------------------------------

    private boolean nameStone() {
        int x = ox + STONE_X;
        int z = oz + STONE_Z;
        if (wet(x, z)) {
            return false;
        }
        int floor = Earthworks.bed(level, x, z);
        b.set(x, floor, z, Blocks.MOSSY_COBBLESTONE);
        b.set(x, floor + 1, z, Blocks.MOSSY_STONE_BRICKS);
        b.set(x, floor + 2, z, Blocks.MOSSY_STONE_BRICKS);
        b.set(x, floor + 3, z, Blocks.MOSSY_STONE_BRICK_SLAB);
        b.set(x + 1, floor + 2, z, Blocks.AIR);
        sign(x + 1, floor + 2, z, Direction.EAST, GroveLore.lines("name_stone")); // its name, and in Urun under it
        return true;
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    /** Whether the column's top is open water (a river or lake at the site): the piece is left out. */
    boolean wet(int x, int z) {
        return level.getFluidState(new BlockPos(x, Earthworks.sky(level, x, z), z)).is(FluidTags.WATER);
    }

    /** Levels a round patch to {@code floor}: cleared above, filled under in its own soil. */
    private void level(int cx, int cz, int r, int floor) {
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                if ((x - cx) * (x - cx) + (z - cz) * (z - cz) > r * r + 1) {
                    continue;
                }
                BlockState skin = Earthworks.skin(level, x, z);
                Earthworks.clear(b, x, z, floor + 1);
                Earthworks.found(b, x, z, floor);
                b.set(x, floor, z, skin);
            }
        }
    }

    /** A waxed wall sign on the block behind it, facing {@code facing}: the world wrote it, nobody edits it. */
    void sign(int x, int y, int z, Direction facing, String... lines) {
        Component[] text = new Component[lines.length];
        for (int i = 0; i < lines.length; i++) {
            text[i] = Component.literal(lines[i]);
        }
        sign(x, y, z, facing, text);
    }

    /** The same, with lines already styled (Urun's script, {@link GroveLore#lines}). */
    void sign(int x, int y, int z, Direction facing, Component... lines) {
        b.set(x, y, z, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        if (level.getBlockEntity(new BlockPos(x, y, z)) instanceof SignBlockEntity sign) {
            SignText text = sign.getFrontText();
            for (int i = 0; i < Math.min(4, lines.length); i++) {
                text = text.setMessage(i, lines[i]);
            }
            sign.setText(text, true);
            sign.setWaxed(true);
        }
    }

    /** A block of another mod by id, or null when that mod isn't loaded. */
    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(null);
    }
}
