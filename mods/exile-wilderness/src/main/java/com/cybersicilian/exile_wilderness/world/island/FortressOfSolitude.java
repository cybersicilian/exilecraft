package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import com.cybersicilian.exile_wilderness.world.landmark.SiteTemplate;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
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
 * <p>This class lays that template and then places what is the pack's own, each where the template marks it: the
 * throne, the treasury and the halls' chests with their loot, the garrison, and the prisoners' gibbets by the way in.
 * Every file of the fortress is conditioned on Vampirism, so the template names its blocks outright.
 */
final class FortressOfSolitude {
    /** Half the template's width: the scree at the foot of the outer curtain's towers. The island is levelled this far. */
    static final int HALF = 59;
    /** The fortress's own rock under its floor: this deep at the rim and this much deeper under the middle. */
    private static final int ROCK_RIM = 7, ROCK_MID = 24;
    /** From the floor to the spire's finial. */
    static final int HEIGHT = 54;

    /**
     * The treasury's lesser chests, one in each lieutenant's hall: each holds its lieutenant's own book and then the
     * halls' common stores ({@code chests/fortress_hall}).
     */
    static final List<ResourceKey<LootTable>> HALLS = Stream.of("fortress_chapel", "fortress_feast_hall", "fortress_gaol")
            .map(name -> ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/" + name))).toList();
    /** The ranges as the template's marks name them, in {@link #HALLS}' order, and their lieutenants' offices. */
    private static final List<String> RANGES = List.of("chapel", "cellar", "gaol");
    private static final List<String> OFFICES = List.of("confessor", "cupbearer", "castellan");

    private static final ResourceLocation TEMPLATE = ExileWilderness.id("wayworks/fortress_of_solitude");
    private static final ResourceLocation PLAN = ExileWilderness.id("fortress_of_solitude");
    private static final ResourceLocation VAMPIRE = ResourceLocation.parse("vampirism:vampire");
    private static final ResourceLocation ADVANCED = ResourceLocation.parse("vampirism:advanced_vampire");
    private static final ResourceLocation BARON = ResourceLocation.parse("vampirism:vampire_baron");

    private FortressOfSolitude() {
    }

    static void build(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SiteTemplate fortress = SiteTemplate.of(TEMPLATE, PLAN);
        if (!fortress.touches(pl)) {
            return;
        }
        // The fortress is the island: where the island's own rock stops short of a wall, the fortress carries its
        // own under it, a keel deepest at the middle, so every wall rises from rock and nothing hangs in the air.
        BlockState rock = Placer.modBlock("vampirism:dark_stone", Blocks.DEEPSLATE);
        BlockState rubble = Placer.modBlock("vampirism:cobbled_dark_stone", Blocks.COBBLED_DEEPSLATE);
        long seed = site.plan().seed();
        fortress.floor((x, z) -> {
            double out = Math.min(1, (x * x + z * z) / (double) (HALF * HALF));
            long h = (seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL) * 0xD6E8FEB86659FD93L;
            int jitter = (int) ((h >>> 40) % 5);
            pl.footing(x, 0, z, jitter == 0 ? rubble : rock, ROCK_RIM + (int) Math.round(ROCK_MID * (1 - out)) + jitter);
        });
        fortress.lay(pl);
        for (SiteTemplate.Mark m : fortress.marks()) {
            String kind = m.kind(), range = kind.substring(kind.indexOf(':') + 1);
            switch (kind.contains(":") ? kind.substring(0, kind.indexOf(':')) : kind) {
                // A lieutenant's Signet pressed into the throne calls the Dread Lich (docs/bosses/28-dread-lich.md);
                // it faces down the sanctum, and the Pale Court rises behind it.
                case "throne" -> pl.set(m.x(), m.y(), m.z(), facing(Placer.modBlock("exile_frontier:lich_throne",
                        Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS), pl.turn(m.facing())));
                case "treasury" -> pl.loot(m.x(), m.y(), m.z(), chest(pl, m), site.loot(), rnd);
                case "chest" -> pl.loot(m.x(), m.y(), m.z(), chest(pl, m), HALLS.get(RANGES.indexOf(range)), rnd);
                case "lieutenant" -> post(pl, rnd, BARON, m, "entity.exile_wilderness.fortress." + OFFICES.get(RANGES.indexOf(range)));
                case "elder" -> post(pl, rnd, ADVANCED, m, null);
                case "court" -> post(pl, rnd, VAMPIRE, m, null);
                // A prisoner in each: three blows on the lock and they walk with whoever freed them.
                case "gibbet" -> pl.set(m.x(), m.y(), m.z(), Placer.modBlock("exile_frontier:gibbet", Blocks.IRON_BARS));
                default -> { }
            }
        }
    }

    private static BlockState facing(BlockState state, Direction to) {
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, to) : state;
    }

    private static BlockState chest(Placer pl, SiteTemplate.Mark m) {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(m.facing()));
    }

    /** Posts one of the garrison at a mark, under a title if it holds an office. Nobody when Vampirism is absent. */
    private static void post(Placer pl, RandomSource rnd, ResourceLocation id, SiteTemplate.Mark m, String title) {
        Mob mob = pl.spawn(id, m.x(), m.y(), m.z(), RandomSource.create(rnd.nextLong()));
        if (mob != null && title != null) {
            mob.setCustomName(Component.translatable(title));
        }
    }
}
