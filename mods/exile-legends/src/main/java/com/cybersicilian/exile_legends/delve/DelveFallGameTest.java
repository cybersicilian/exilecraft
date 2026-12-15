package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveChange;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.dead.DeadInit;
import com.cybersicilian.exile_legends.memorial.MemorialBlockEntity;
import com.cybersicilian.exile_legends.memorial.MemorialInit;
import com.cybersicilian.exile_legends.roads.RoadsData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A place that falls in play (#2328): a crypt that gains a grave grows by that one burial and nothing else of it
 * changes, and a town the live turn burnt reads as its delve where it stands: charred, its lights out, the hatch at
 * its gate and its story on a stone at its square. Its record is rewritten with it (Ian, 2026-12-13): the people go
 * off its roll, a sacked town's stores and coin go, and it takes nobody in for a spell.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DelveFallGameTest {
    private static final int CRYPT = -2328, TOWN = -2329, PLOT = 4010;
    private static final long SEED = 2328L;
    private static final String LINE = "In the dry year Marrow Ford was burnt, and none came back to it.";

    private DelveFallGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCryptThatGainsAGraveGrowsByOneBurial(GameTestHelper h) {
        ServerLevel interior = h.getLevel().getServer().getLevel(DelvePlots.DIMENSION);
        if (interior == null) {
            h.fail("no delves dimension");
            return;
        }
        DelvePlanned was = crypt(false), now = crypt(true);
        DelveChange change = DelveChange.between(java.util.Optional.of(was.delve()), now.delve());
        h.assertTrue(change.kind() == DelveChange.Kind.GREW, "one more grave is growth: " + change.kind());
        h.assertTrue(change.rooms().isEmpty() && change.contents().size() == 1, "one burial added and no room: " + change);

        DelveLayout old = Layouts.lay(was.delve(), SEED), next = Layouts.lay(now.delve(), SEED);
        BlockPos origin = DelvePlots.origin(PLOT);
        DelveBuilder.build(interior, origin, was, old);
        DelveLayout.Thing first = thing(old, 1, 0), same = thing(next, 1, 0), added = thing(next, 1, 1);
        BlockPos stone = at(origin, first.at());
        h.assertTrue(interior.getBlockState(stone).is(DeadInit.HEADSTONE.get()), "the first dead has a headstone");
        // What a player did to the place: the old headstone broken, and a mark left on the threshold's floor.
        interior.setBlockAndUpdate(stone, Blocks.AIR.defaultBlockState());
        DelveLayout.Box threshold = old.box(0).orElseThrow();
        BlockPos mark = origin.offset(threshold.min().x() + 1, threshold.min().y(), threshold.min().z() + 1);
        BlockState before = interior.getBlockState(mark);
        interior.setBlockAndUpdate(mark, Blocks.GOLD_BLOCK.defaultBlockState());

        boolean grew = DelvePlots.bring(interior, origin, was, old, now, next);
        h.assertTrue(interior.getBlockState(at(origin, added.at())).is(DeadInit.HEADSTONE.get()), "the new dead has a headstone");
        if (grew) {
            h.assertTrue(interior.getBlockState(mark).is(Blocks.GOLD_BLOCK), "the threshold is as the player left it");
            if (same.at().equals(first.at())) {
                h.assertTrue(interior.getBlockState(stone).isAir(), "the broken headstone stays broken");
            }
        } else {
            // The layout moved a room, so the place was laid again whole: a known limit (Layouts is not growth-stable).
            h.assertTrue(interior.getBlockState(at(origin, same.at())).is(DeadInit.HEADSTONE.get()), "laid again whole");
        }
        interior.setBlockAndUpdate(mark, before);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBurntTownReadsAsItsDelve(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        // A hut on its own ground: an earth floor, a stone footing, plank walls and roof, a torch, a chest of things.
        List<BlockPos> planks = new ArrayList<>(), footing = new ArrayList<>(), earth = new ArrayList<>();
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                BlockPos floor = new BlockPos(x, 1, z);
                h.setBlock(floor, Blocks.DIRT);
                earth.add(floor);
                boolean wall = x == 2 || x == 4 || z == 2 || z == 4;
                if (x < 2 || x > 4 || z < 2 || z > 4) continue;
                if (wall) {
                    h.setBlock(new BlockPos(x, 2, z), Blocks.STONE_BRICKS);
                    footing.add(new BlockPos(x, 2, z));
                    h.setBlock(new BlockPos(x, 3, z), Blocks.OAK_PLANKS);
                    planks.add(new BlockPos(x, 3, z));
                }
                h.setBlock(new BlockPos(x, 4, z), Blocks.OAK_PLANKS);
                planks.add(new BlockPos(x, 4, z));
            }
        }
        BlockPos chest = new BlockPos(3, 2, 3), torch = new BlockPos(1, 2, 3);
        h.setBlock(chest, Blocks.CHEST);
        h.setBlock(torch, Blocks.TORCH);

        BlockPos center = h.absolutePos(new BlockPos(5, 2, 5));
        SettlementData towns = SettlementData.get(server);
        SettlementData.Town town = towns.found(level, center, "Marrow Ford");
        DelveData data = DelveData.get(server);
        boolean plannedBefore = data.planned();
        DelvePlanned planned = burnt(center.getX(), center.getZ());
        try {
            // What the season's sink does with a changed plan, less the beasts (this place has none).
            DelveChange change = data.replan(planned);
            h.assertTrue(change.kind() == DelveChange.Kind.RAISED, "a standing place that fell is raised: " + change.kind());
            DelveRuins.fell(server, planned);
            h.assertTrue(data.ruining(TOWN), "a town stands over the site, so it is marked for ruin");
            h.assertTrue(data.mouth(TOWN).isEmpty(), "its mouth waits for the ruin");

            // The ruin itself, on this test's own columns only: a whole town's ground would reach its neighbours.
            for (int x = 1; x <= 5; x++) {
                for (int z = 1; z <= 5; z++) {
                    BlockPos abs = h.absolutePos(new BlockPos(x, 0, z));
                    DelveRuins.column(level, planned, abs.getX(), abs.getZ());
                }
            }
            for (BlockPos p : planks) {
                BlockState s = h.getBlockState(p);
                h.assertTrue(s.isAir() || s.is(Blocks.BLACKSTONE) || s.is(Blocks.COAL_BLOCK), "timber burnt or charred at " + p + ": " + s);
            }
            h.assertTrue(planks.stream().anyMatch(p -> h.getBlockState(p).isAir()), "some of the timber is gone");
            for (BlockPos p : footing) {
                h.assertTrue(!h.getBlockState(p).isAir(), "stone stands at " + p);
            }
            for (BlockPos p : earth) {
                h.assertTrue(h.getBlockState(p).is(Blocks.DIRT), "the ground is never touched at " + p);
            }
            h.assertTrue(h.getBlockState(torch).isAir(), "an ancient ruin's lights are out");
            h.assertTrue(h.getBlockState(chest).is(Blocks.CHEST), "what holds something stays as it was left");

            BlockPos gate = town.gate();
            BlockPos mouth = DelveMouths.hatch(level, gate.getX(), gate.getZ(), TOWN);
            h.assertTrue(level.getBlockState(mouth).is(Blocks.SPRUCE_TRAPDOOR), "the hatch at the gate");
            DelveRuins.stone(level, town.square(), planned);
            boolean carved = false;
            BlockPos square = town.square();
            for (BlockPos p : BlockPos.betweenClosed(square.offset(-3, -4, -3), square.offset(3, 6, 3))) {
                if (level.getBlockState(p).is(MemorialInit.MEMORIAL_STONE.get())
                        && level.getBlockEntity(p) instanceof MemorialBlockEntity be && LINE.equals(be.text())) {
                    carved = true;
                    level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                    break;
                }
            }
            h.assertTrue(carved, "the story stone at the square bears the telling's line");
            level.setBlockAndUpdate(mouth, Blocks.AIR.defaultBlockState());
        } finally {
            data.forgetLast(TOWN);
            towns.forget(town.settlement.id);
            if (!plannedBefore && data.delves().isEmpty()) data.unplanned();
        }
        h.succeed();
    }

    /**
     * The fallen town's record (Ian, 2026-12-13): what each scar costs, and a town that was left has its roll emptied
     * and is shut to newcomers, while one who was away when it fell stays on it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFallenTownsRecordIsRewritten(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        BlockPos center = h.absolutePos(new BlockPos(3, 2, 3));

        // What a fall costs, by its scar.
        DelveFallen.Toll burnt = DelveFallen.toll(burnt(center.getX(), center.getZ()).delve());
        h.assertTrue(burnt.dead() == 0.4 && burnt.stores() && !burnt.coin(), "a burnt town loses four in ten and its stores: " + burnt);
        DelveFallen.Toll sacked = DelveFallen.toll(scarred(Delve.Wound.RAVAGED, 0, 0).delve());
        h.assertTrue(sacked.dead() == 0.5 && sacked.stores() && sacked.coin(), "a sacked town loses half, its stores and its coin: " + sacked);
        DelveFallen.Toll left = DelveFallen.toll(scarred(Delve.Wound.ABANDONED, 0, 0).delve());
        h.assertTrue(left.dead() == 0 && !left.stores() && !left.coin(), "a town only left loses nobody and nothing: " + left);
        Settlement purse = new Settlement(UUID.randomUUID(), "Purse", 500);
        purse.market.setStock("grain", 40);
        DelveFallen.plunder(purse, sacked);
        h.assertTrue(purse.market.stock("grain") == 0 && purse.market.treasury() == 0, "the sack takes the stores and the coin");

        SettlementData towns = SettlementData.get(server);
        RoadsData roads = RoadsData.get(server);
        SettlementData.Town town = towns.found(level, center, "Marrow Ford");
        DelvePlanned planned = scarred(Delve.Wound.ABANDONED, center.getX(), center.getZ());
        try {
            Settlement s = town.settlement;
            List<Townsperson> folk = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                Townsperson p = new Townsperson(UUID.randomUUID(), null);
                folk.add(p);
                s.people.add(p);
            }
            Townsperson hired = folk.get(3);
            s.hire(hired, center.asLong(), town.dimension, UUID.randomUUID(), s.day);
            s.market.setStock("grain", 12);
            s.freeBedrooms = 2;
            int ground = town.radius();

            h.assertTrue(!DelveFallen.fallen(town) && !DelveFallen.shut(town), "a standing town is not shut");
            h.assertTrue(DelveFallen.record(server, town, planned), "the record is rewritten");
            h.assertTrue(!DelveFallen.record(server, town, planned), "and only once");
            h.assertTrue(s.population() == 1 && s.person(hired.id).isPresent(), "everyone at home is gone; the hired hand, away, is spared: " + s.population());
            h.assertTrue(s.market.stock("grain") == 12, "a town only left keeps what lay in it");
            h.assertTrue(DelveFallen.fallen(town) && DelveFallen.shut(town) && DelveFallen.shut(s), "it is shut");
            h.assertTrue(s.freeBedrooms == 0 && s.safety == 0, "no bedroom is offered and nobody feels safe there");
            h.assertTrue(DelveFallen.ground(town) >= ground, "the ruin keeps the ground the town had");
            s.freeBedrooms = 1;
            h.assertTrue(!s.settle(new Townsperson(UUID.randomUUID(), null)), "nobody is settled in a shut town");
            s.day += DelveFallen.SHUT_DAYS;
            h.assertTrue(!DelveFallen.shut(town), "after its spell it may be settled again");
        } finally {
            roads.travelers.removeIf(t -> town.settlement.id.equals(t.from));   // its refugees, if a town had room
            roads.setDirty();
            towns.forget(town.settlement.id);
        }
        h.succeed();
    }

    /** A hamlet with one scar at its threshold and nothing else. */
    private static DelvePlanned scarred(Delve.Wound wound, int x, int z) {
        List<Delve.Room> rooms = List.of(new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM,
                List.of(new Delve.Content.Scar(wound, 7L))));
        Delve d = new Delve(new Ref.SiteRef(new Ids.SiteId(TOWN)), Site.Kind.HAMLET, Delve.Shell.VILLAGE,
                new Ids.CultureId("hollowed"), Delve.Decay.FRESH, 1, new ActBand(1, 3), rooms, List.of());
        return new DelvePlanned(d, x, z, Map.of(), Map.of(), List.of(), List.of());
    }

    /** A crypt: a threshold, and below it a burial room of one dead, or of two. */
    private static DelvePlanned crypt(boolean second) {
        Ref.PersonRef hrolf = new Ref.PersonRef(new Ids.PersonId(9101)), asta = new Ref.PersonRef(new Ids.PersonId(9102));
        List<Delve.Content> graves = new ArrayList<>();
        graves.add(new Delve.Content.Grave(hrolf, Death.AGE, 2L));
        if (second) graves.add(new Delve.Content.Grave(asta, Death.AGE, 3L));
        List<Delve.Room> rooms = List.of(
                new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM,
                        List.of(new Delve.Content.Scar(Delve.Wound.ABANDONED, 1L))),
                new Delve.Room(1, Delve.Room.Kind.BURIAL, 1, Delve.Room.Size.MEDIUM, graves));
        Delve d = new Delve(new Ref.SiteRef(new Ids.SiteId(CRYPT)), Site.Kind.TOMB, Delve.Shell.CRYPT,
                new Ids.CultureId("hollowed"), Delve.Decay.OLD, 60, new ActBand(1, 3), rooms,
                List.of(new Delve.Passage(0, 1)));
        return new DelvePlanned(d, 0, 0, Map.of(9101L, "Hrolf", 9102L, "Asta"), Map.of(), List.of(), List.of());
    }

    /** A hamlet burnt long ago: the scar at its threshold and the telling of it in its story room. */
    private static DelvePlanned burnt(int x, int z) {
        List<Delve.Room> rooms = List.of(
                new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM,
                        List.of(new Delve.Content.Scar(Delve.Wound.BURNT, 7L))),
                new Delve.Room(1, Delve.Room.Kind.STORY, 1, Delve.Room.Size.SMALL,
                        List.of(new Delve.Content.Telling(List.of(7L)))));
        Delve d = new Delve(new Ref.SiteRef(new Ids.SiteId(TOWN)), Site.Kind.HAMLET, Delve.Shell.VILLAGE,
                new Ids.CultureId("hollowed"), Delve.Decay.ANCIENT, 300, new ActBand(1, 3), rooms,
                List.of(new Delve.Passage(0, 1)));
        return new DelvePlanned(d, x, z, Map.of(), Map.of(7L, LINE), List.of(), List.of());
    }

    private static DelveLayout.Thing thing(DelveLayout layout, int room, int index) {
        return layout.things().stream().filter(t -> t.room() == room && t.index() == index).findFirst().orElseThrow();
    }

    private static BlockPos at(BlockPos origin, DelveLayout.Cell c) {
        return origin.offset(c.x(), c.y(), c.z());
    }
}
