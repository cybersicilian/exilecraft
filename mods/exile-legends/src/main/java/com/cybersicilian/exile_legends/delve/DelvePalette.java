package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.story.delve.Delve;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * What a delve's interior is made of (docs/emergent-dungeons.md): the shell sets the kind of place (a crypt is deepslate,
 * a barrow mud and earth, a vault blackstone), and the people who built it ({@link Delve#style()}) set the masonry of
 * what they raised (keeps, villages, towers, cloisters) and the wood of every floor and timber. The cultures follow
 * their capitals ({@code exile/capitals/*.json}): the Hollowed build in deepslate and dark oak, the Settlers in stone
 * brick and spruce, the Starwatch in stone brick, andesite and birch, the Artificers in brick and oak. Any other people
 * (and {@code wild}) gets the shell's own look. Vanilla blocks only, and nothing that falls: a delve's floor has the
 * void under it.
 *
 * @param wall    the lowest course of each wall
 * @param upper   the wall above it
 * @param floor   the floor under the rooms and corridors
 * @param ceiling the ceiling over them
 * @param stairs  a stair block, where a corridor climbs
 * @param pillar  the ribs along the walls, when {@code ribbed}
 * @param rubble  what lies fallen on the floor
 * @param ribbed  whether the walls have ribs (timbers, posts) every few blocks
 */
public record DelvePalette(Block wall, Block upper, Block floor, Block ceiling, Block stairs, Block pillar, Block rubble,
                           boolean ribbed) {

    /** A people's dressed and rough masonry, with their stairs. */
    private record Masonry(Block dressed, Block dressedStairs, Block rough, Block roughStairs) {
    }

    /** A people's wood. */
    private record Wood(Block planks, Block log, Block stairs) {
    }

    /** The cracked (worn) face of a block, where it has one. */
    private static final Map<Block, Block> CRACKED = Map.ofEntries(
            Map.entry(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS),
            Map.entry(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS),
            Map.entry(Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES),
            Map.entry(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS),
            Map.entry(Blocks.POLISHED_BLACKSTONE, Blocks.BLACKSTONE),
            Map.entry(Blocks.MUD_BRICKS, Blocks.PACKED_MUD),
            Map.entry(Blocks.PACKED_MUD, Blocks.MUD),
            Map.entry(Blocks.CALCITE, Blocks.DIORITE),
            Map.entry(Blocks.QUARTZ_BRICKS, Blocks.CALCITE),
            Map.entry(Blocks.STONE, Blocks.COBBLESTONE),
            Map.entry(Blocks.SMOOTH_STONE, Blocks.STONE),
            Map.entry(Blocks.POLISHED_ANDESITE, Blocks.ANDESITE),
            Map.entry(Blocks.ANDESITE, Blocks.COBBLESTONE),
            Map.entry(Blocks.BRICKS, Blocks.TERRACOTTA));

    /** The mossy (damp, overgrown) face of a block, where it has one; else its cracked face. */
    private static final Map<Block, Block> MOSSY = Map.ofEntries(
            Map.entry(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS),
            Map.entry(Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS),
            Map.entry(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE),
            Map.entry(Blocks.STONE, Blocks.MOSSY_COBBLESTONE),
            Map.entry(Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE),
            Map.entry(Blocks.POLISHED_ANDESITE, Blocks.MOSSY_COBBLESTONE),
            Map.entry(Blocks.TUFF, Blocks.MOSS_BLOCK),
            Map.entry(Blocks.MUD_BRICKS, Blocks.MUD),
            Map.entry(Blocks.PACKED_MUD, Blocks.ROOTED_DIRT),
            Map.entry(Blocks.COARSE_DIRT, Blocks.MOSS_BLOCK),
            Map.entry(Blocks.BRICKS, Blocks.MOSSY_COBBLESTONE));

    public static Block cracked(Block b) {
        return CRACKED.getOrDefault(b, b);
    }

    public static Block mossy(Block b) {
        Block m = MOSSY.get(b);
        return m != null ? m : cracked(b);
    }

    /** The palette for a delve of this shell, built by this people. */
    public static DelvePalette of(Delve.Shell shell, CultureId style) {
        String people = style == null ? "" : style.v();
        Masonry m = masonry(people);
        Wood w = wood(people);
        return switch (shell) {
            case VILLAGE -> new DelvePalette(m.dressed(), w.planks(), w.planks(), w.planks(), w.stairs(), w.log(),
                    Blocks.COBBLESTONE_SLAB, true);
            case TOWER -> new DelvePalette(m.rough(), m.rough(), w.planks(), w.planks(), m.roughStairs(), w.log(),
                    Blocks.COBBLESTONE_SLAB, true);
            case CLOISTER -> new DelvePalette(m.dressed(), m.dressed(), Blocks.SMOOTH_STONE, m.dressed(),
                    m.dressedStairs(), w.log(), Blocks.COBBLESTONE_SLAB, false);
            case CRYPT -> new DelvePalette(Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES,
                    Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.CHISELED_DEEPSLATE,
                    Blocks.COBBLED_DEEPSLATE_SLAB, false);
            case BARROW -> new DelvePalette(Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.PACKED_MUD, Blocks.ROOTED_DIRT,
                    Blocks.MUD_BRICK_STAIRS, w.log(), Blocks.MUD_BRICK_SLAB, true);
            case DEN -> new DelvePalette(Blocks.STONE, Blocks.TUFF, Blocks.TUFF, Blocks.STONE, Blocks.STONE_STAIRS,
                    Blocks.STONE, Blocks.GRAVEL, false);
            case VAULT -> new DelvePalette(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS,
                    Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS,
                    Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.BLACKSTONE_SLAB,
                    false);
            case SHRINE -> new DelvePalette(Blocks.CALCITE, Blocks.CALCITE, Blocks.QUARTZ_BRICKS, Blocks.CALCITE,
                    Blocks.QUARTZ_STAIRS, Blocks.QUARTZ_PILLAR, Blocks.DIORITE_SLAB, true);
            case CAMP -> new DelvePalette(w.planks(), w.planks(), Blocks.COARSE_DIRT, w.planks(), w.stairs(), w.log(),
                    Blocks.COBBLESTONE_SLAB, true);
            case WORKINGS -> new DelvePalette(Blocks.STONE, Blocks.STONE, Blocks.COBBLESTONE, Blocks.STONE,
                    Blocks.COBBLESTONE_STAIRS, w.log(), Blocks.GRAVEL, true);
            // KEEP, and any shell added later: a keep's stone over its wooden floors
            default -> new DelvePalette(m.dressed(), m.dressed(), w.planks(), m.dressed(), m.dressedStairs(), w.log(),
                    Blocks.COBBLESTONE_SLAB, false);
        };
    }

    private static Masonry masonry(String people) {
        return switch (people) {
            case "hollowed" -> new Masonry(Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICK_STAIRS,
                    Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE_STAIRS);
            case "starwatch" -> new Masonry(Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.POLISHED_ANDESITE,
                    Blocks.POLISHED_ANDESITE_STAIRS);
            case "artificer" -> new Masonry(Blocks.BRICKS, Blocks.BRICK_STAIRS, Blocks.COBBLESTONE,
                    Blocks.COBBLESTONE_STAIRS);
            default -> new Masonry(Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.COBBLESTONE,
                    Blocks.COBBLESTONE_STAIRS);
        };
    }

    private static Wood wood(String people) {
        return switch (people) {
            case "hollowed" -> new Wood(Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS);
            case "starwatch" -> new Wood(Blocks.BIRCH_PLANKS, Blocks.BIRCH_LOG, Blocks.BIRCH_STAIRS);
            case "artificer" -> new Wood(Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.OAK_STAIRS);
            default -> new Wood(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_STAIRS);
        };
    }
}
