package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landmark.Defences;
import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import com.cybersicilian.exile_wilderness.world.landmark.SiteTemplate;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Fortress of Solitude (docs/places/fortress-of-solitude.md; Ian, 2026-12-17: "a dark, ominous floating fortress
 * where the Lich Lord and his vampire lieutenants reign", and "The fortress should have some wayworks shit going on").
 * It stands on the crown of its own island over the Hardlands, in the Blood Courts' dark stone.
 *
 * <p>The fortress is its island (Ian: "The fortress itself should pretty much occupy the entire island"): the island
 * is levelled under it ({@link IslandBuilding.Siting#CROWN}) and is smaller than the outer curtain, so the walls stand
 * at the rim and past it on the fortress's own rock.
 *
 * <p>Wayworks compiles it ({@code site_fortress.py} there, the Court tradition): a twelve-sided outer curtain with its
 * gate to the south, graveyards and dead outbuildings in the outer ward, and to the north the ring of piers that
 * carries the Pale Court; then the inner ward, a curtain with machicolations and
 * four corner towers, one fallen; an octagonal keep, the great hall at its foot and the sanctum under the belfry; and
 * a range against the curtain for each lieutenant, drawn as a floor plan and furnished: the Confessor's chapel to the
 * west, the Cupbearer's cellar to the east, the Castellan's gaol to the north. Local frame: y 0 is the pad's top, the
 * gate faces south (+z).
 *
 * <p>Under it, inside the island's rock, is the labyrinth (Ian, 2026-12-18: "I'd like it to have a labyrinthine
 * basement"): three levels of passages and chambers, the Undercroft, the Catacombs and the Reliquary, reached by a
 * winding stair in the cellar, the gaol and the keep, one in the ossuary under the Pale Court, and the yard's well.
 * Wayworks compiles {@link #LABYRINTHS} of them under the one fortress and a world's island draws one by its seed. The
 * island's own rock is thin toward its rim, so the fortress's keel is laid through it ({@link Placer#underpin}).
 *
 * <p>Round it stand the lieutenants' three castles (Ian, 2026-12-18: "each vampire lord in the fortress should have a
 * smaller castle connected by a sky bridge to the main fortress and be a "mini boss area""): the Castellan's Lockhouse
 * north, the Cupbearer's Red Table east, the Confessor's Shriving House west, each on an islet of its own rock
 * {@code 104} blocks from the island's middle, across a sky bridge from a postern in the outer curtain. Wayworks
 * compiles each with its islet and bridge as a template of its own ({@code fortress_castles.py}) in the fortress's
 * frame, so they turn with it; nothing reaches past {@link #REACH}, inside the eight chunks a structure may span.
 * Each lieutenant is posted in his castle; his old range in the inner ward is his office, kept by a steward.
 *
 * <p>This class lays those templates and then places what is the pack's own, each where the template marks it: the
 * throne, the treasury and the halls' chests with their loot, the garrison, and the prisoners' gibbets by the way in.
 * Every file of the fortress is conditioned on Vampirism, so the template names its blocks outright.
 */
final class FortressOfSolitude {
    /** Half the template's width: the scree at the foot of the outer curtain's towers. The island is levelled this far. */
    static final int HALF = 59;
    /** The fortress's own rock under its floor: this deep at the rim and this much deeper under the middle. */
    private static final int ROCK_RIM = 7, ROCK_MID = 24;
    /**
     * The farthest anything of the complex stands from the island's middle: the far side of a castle's islet
     * ({@code fortress_castles.REACH}). A structure is only known to chunks within eight of its start, 128 blocks.
     */
    static final int REACH = 124;
    /** The castles as their templates and marks name them: the Confessor's, the Cupbearer's, the Castellan's. */
    static final List<String> CASTLES = List.of("chapel", "cellar", "gaol");
    /** From the floor to the spire's finial. */
    static final int HEIGHT = 70;
    /** The labyrinths Wayworks compiled under the fortress ({@code site_fortress.VARIANTS}); an island draws one by its seed. */
    static final int LABYRINTHS = 4;
    /** The keel is laid through the island's own rock this far from the middle: the labyrinth's reach and its walls. */
    private static final int KEEL = 50;

    /**
     * The lieutenants' chests, one in each castle's boss chamber: each holds its lieutenant's own book and then the
     * halls' common stores ({@code chests/fortress_hall}). His old range in the fortress keeps a plain cache.
     */
    static final List<ResourceKey<LootTable>> HALLS = Stream.of("fortress_chapel", "fortress_feast_hall", "fortress_gaol")
            .map(FortressOfSolitude::chests).toList();
    /** The ranges as the template's marks name them, in {@link #HALLS}' order, and their lieutenants' offices. */
    private static final List<String> RANGES = List.of("chapel", "cellar", "gaol");
    private static final List<String> OFFICES = List.of("confessor", "cupbearer", "castellan");

    private static final ResourceLocation TEMPLATE = ExileWilderness.id("wayworks/fortress_of_solitude");
    private static final ResourceLocation PLAN = ExileWilderness.id("fortress_of_solitude");
    private static final ResourceLocation VAMPIRE = ResourceLocation.parse("vampirism:vampire");
    private static final ResourceLocation ADVANCED = ResourceLocation.parse("vampirism:advanced_vampire");
    private static final ResourceLocation BARON = ResourceLocation.parse("vampirism:vampire_baron");
    /** The dead below: Ice and Fire's dread undead where that mod is in, the plain dead where it is not. */
    private static final ResourceLocation THRALL = ResourceLocation.parse("iceandfire:dread_thrall");
    private static final ResourceLocation GHOUL = ResourceLocation.parse("iceandfire:dread_ghoul");
    private static final ResourceLocation KNIGHT = ResourceLocation.parse("iceandfire:dread_knight");
    private static final ResourceKey<LootTable> CACHE = chests("fortress_hall"), VESTRY = chests("fortress_vestry"),
            RELIQUARY = chests("fortress_reliquary");

    private FortressOfSolitude() {
    }

    private static ResourceKey<LootTable> chests(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/" + name));
    }

    /** The labyrinth under the fortress of an island with this seed. */
    static int labyrinth(long seed) {
        return (int) Math.floorMod(seed * 0x9E3779B97F4A7C15L >> 32, (long) LABYRINTHS);
    }

    /** How deep the fortress's own rock goes under a column: deepest at the middle, {@code jitter} more, 0 to 4. */
    static int keel(int x, int z, int jitter) {
        double out = Math.min(1, (x * x + z * z) / (double) (HALF * HALF));
        return ROCK_RIM + (int) Math.round(ROCK_MID * (1 - out)) + jitter;
    }

    static void build(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SiteTemplate fortress = SiteTemplate.of(TEMPLATE, PLAN);
        List<SiteTemplate> castles = CASTLES.stream().map(FortressOfSolitude::castle).toList();
        // The alarm's bell is the Castellan's, in his Lockhouse: every defender of the complex is told his post, so
        // the bell is rung on any wall until he is dead and on none after (Defences, "A warden who lives apart").
        BlockPos bell = castles.get(CASTLES.indexOf("gaol")).marks().stream().filter(m -> m.kind().equals("lieutenant:gaol"))
                .findFirst().map(m -> pl.world(m.x(), m.y(), m.z())).orElse(null);
        for (SiteTemplate castle : castles) {       // each carries its own rock and bridge, and lies clear of the fortress
            if (castle.touches(pl)) {
                castle.lay(pl);
                place(pl, rnd, site, castle, bell);
            }
        }
        if (!fortress.touches(pl)) {
            return;
        }
        // The fortress is the island: where the island's own rock stops short of a wall, the fortress carries its
        // own under it, a keel deepest at the middle, so every wall rises from rock and nothing hangs in the air.
        BlockState rock = Placer.modBlock("vampirism:dark_stone", Blocks.DEEPSLATE);
        BlockState rubble = Placer.modBlock("vampirism:cobbled_dark_stone", Blocks.COBBLED_DEEPSLATE);
        long seed = site.plan().seed();
        // Over the labyrinth the keel goes through the island's rock and fills what it lacks, so no passage is cut
        // into air; outside it the footing stops at the island, as it did.
        fortress.floor((x, z) -> {
            long h = (seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL) * 0xD6E8FEB86659FD93L;
            int jitter = (int) ((h >>> 40) % 5);
            if (x * x + z * z <= KEEL * KEEL) {
                pl.underpin(x, 0, z, jitter == 0 ? rubble : rock, keel(x, z, jitter));
            } else {
                pl.footing(x, 0, z, jitter == 0 ? rubble : rock, keel(x, z, jitter));
            }
        });
        String name = "wayworks/fortress_of_solitude_labyrinth_" + labyrinth(seed);
        SiteTemplate below = SiteTemplate.of(ExileWilderness.id(name), ExileWilderness.id(name.substring(name.indexOf('/') + 1)));
        below.lay(pl);
        fortress.lay(pl);
        place(pl, rnd, site, fortress, bell);
        place(pl, rnd, site, below, bell);
    }

    /** A lieutenant's castle with its islet and its sky bridge, in the fortress's frame. */
    private static SiteTemplate castle(String name) {
        return SiteTemplate.of(ExileWilderness.id("wayworks/fortress_of_solitude_castle_" + name),
                ExileWilderness.id("fortress_of_solitude_castle_" + name));
    }

    private static void place(Placer pl, RandomSource rnd, IslandBuilding.Site site, SiteTemplate template, BlockPos bell) {
        for (SiteTemplate.Mark m : template.marks()) {
            if (Defences.place(pl, rnd, m, bell)) {      // the walls' archers, the roosts and the traps (docs/defences.md)
                continue;
            }
            String kind = m.kind(), range = kind.substring(kind.indexOf(':') + 1);
            switch (kind.contains(":") ? kind.substring(0, kind.indexOf(':')) : kind) {
                // A lieutenant's Signet pressed into the throne calls the Dread Lich (docs/bosses/28-dread-lich.md);
                // it faces down the sanctum, and the Pale Court rises behind it.
                case "throne" -> pl.set(m.x(), m.y(), m.z(), facing(Placer.modBlock("exile_frontier:lich_throne",
                        Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS), pl.turn(m.facing())));
                case "treasury" -> pl.loot(m.x(), m.y(), m.z(), chest(pl, m), site.loot(), rnd);
                case "chest" -> pl.loot(m.x(), m.y(), m.z(), chest(pl, m), HALLS.get(RANGES.indexOf(range)), rnd);
                case "lieutenant" -> post(pl, rnd, BARON, m, "entity.exile_wilderness.fortress." + OFFICES.get(RANGES.indexOf(range)), bell);
                case "elder" -> post(pl, rnd, ADVANCED, m, null, bell);
                case "court" -> post(pl, rnd, VAMPIRE, m, null, bell);
                // A prisoner in each: three blows on the lock and they walk with whoever freed them.
                case "gibbet" -> pl.set(m.x(), m.y(), m.z(), Placer.modBlock("exile_frontier:gibbet", Blocks.IRON_BARS));
                // The labyrinth's: a cache at a dead end, the vestry's chest with the sexton's rounds, the reliquary's
                // hoard, and the dead that keep them.
                case "cache" -> pl.loot(m.x(), m.y(), m.z(), chest(pl, m), CACHE, rnd);
                case "lectern" -> pl.loot(m.x(), m.y(), m.z(), chest(pl, m), VESTRY, rnd);
                case "reliquary" -> pl.loot(m.x(), m.y(), m.z(), chest(pl, m), RELIQUARY, rnd);
                case "thrall" -> dead(pl, rnd, THRALL, EntityType.SKELETON, m, bell);
                case "ghoul" -> dead(pl, rnd, GHOUL, EntityType.ZOMBIE, m, bell);
                case "knight" -> dead(pl, rnd, KNIGHT, EntityType.WITHER_SKELETON, m, bell);
                default -> { }
            }
        }
    }

    private static BlockState facing(BlockState state, Direction to) {
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, to) : state;
    }

    private static BlockState chest(Placer pl, SiteTemplate.Mark m) {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(m.facing() == null ? Direction.SOUTH : m.facing()));
    }

    /** One of the dead at a mark: the dread kind, or the plain one where Ice and Fire is absent. */
    private static void dead(Placer pl, RandomSource rnd, ResourceLocation dread, EntityType<? extends Mob> plain, SiteTemplate.Mark m,
                             BlockPos bell) {
        RandomSource own = RandomSource.create(rnd.nextLong());
        Mob mob = pl.spawn(dread, m.x(), m.y(), m.z(), own);
        Defences.enlist(mob != null ? mob : pl.spawn(plain, m.x(), m.y(), m.z(), own), bell);
    }

    /** Posts one of the garrison at a mark, under a title if it holds an office. Nobody when Vampirism is absent. */
    private static void post(Placer pl, RandomSource rnd, ResourceLocation id, SiteTemplate.Mark m, String title, BlockPos bell) {
        Mob mob = Defences.enlist(pl.spawn(id, m.x(), m.y(), m.z(), RandomSource.create(rnd.nextLong())), bell);
        if (mob != null && title != null) {
            mob.setCustomName(Component.translatable(title));
            if (title.endsWith("castellan")) {
                Defences.warden(mob, bell);       // the Castellan holds the alarm: with him dead no bell is rung anywhere in the complex
            }
        }
    }
}
