package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Who founds a town (#2744): a settlement's settler founds one where it stands and a villager inside a town's ground
 * joins it, as before; a lone villager away from any village (a tavern's, a camp's, a fort's) founds none, but goes on
 * the nearest town's books without a bedroom and keeps to where it stood.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillagerConversionGameTest {
    private static final ResourceLocation FARMER = ResourceLocation.withDefaultNamespace("farmer");

    private VillagerConversionGameTest() {}

    /** The centre of the test's town, and how far east of it the lone villager stands: past the town's ground. */
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final int OUT = SettlementData.TOWN_RADIUS + 16;

    @GameTest(template = "empty", batch = "villager_conversion")
    public static void onlySettlersAndVillagesFoundTowns(GameTestHelper helper) {
        // The lone villager's post is seven chunks from the template, in ground the runner never loads: set down
        // there, its body was in no loaded entity section, so level.getEntity did not find it and its home could not
        // be read. The post's chunk is made to tick first (a villager converts as its chunk loads, so in play it is).
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(helper, AT.east(OUT), AT.east(OUT), () -> foundsTowns(helper));
    }

    private static void foundsTowns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos at = helper.absolutePos(AT);
        int reach = SettlementData.TOWN_RADIUS;
        // Towns of tests run before this batch linger in the test world; this batch runs alone, so any near is litter:
        // cleared past where the lone villager below stands, so this test's town is the nearest to it (#2917).
        for (SettlementData.Town old; (old = data.nearest(level, at, reach * 3 + 64).orElse(null)) != null; ) {
            data.forget(old.settlement.id);
        }
        int before = count(data);
        // 1: a settler founds its town where it stands
        SettlementData.Town town = VillagerConversion.convert(level, pending(level, at, true));
        if (town == null || count(data) != before + 1 || town.center.distSqr(at) > 48 * 48) {
            helper.fail("a settler should found a town at " + at.toShortString());
            return;
        }
        // 2: a villager inside the town's ground joins it, takes a bedroom and lives at its centre
        BlockPos inside = at.offset(2, 0, 2);
        Townsperson joined = last(VillagerConversion.convert(level, pending(level, inside, false)), town);
        if (joined == null || !joined.ownsBedroom || count(data) != before + 1) {
            helper.fail("a villager in the town's ground should join it with a bedroom of their own");
            return;
        }
        if (!homeIs(level, joined, town.center)) {
            helper.fail("a villager who joined should live at the town's centre");
            return;
        }
        // 3: a lone villager past the town's ground founds nothing: it keeps its post on the nearest town's books
        int x = at.getX() + OUT, z = at.getZ();
        BlockPos post = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        Townsperson outlier = last(VillagerConversion.convert(level, pending(level, post, false)), town);
        if (outlier == null || count(data) != before + 1) {
            helper.fail("a lone villager should found no town but join the nearest one's books: towns "
                    + (count(data) - before) + " new");
            return;
        }
        Entity body = level.getEntity(outlier.id);
        String seen = body instanceof TownspersonEntity t ? "its home is " + (t.home() == null ? "nowhere" : t.home().toShortString())
                : "its body is not in the level (to be placed later: " + outlier.spawnPending + "; the post's chunk ticks entities: "
                        + level.isPositionEntityTicking(post) + ")";
        if (outlier.ownsBedroom || !homeIs(level, outlier, post)) {
            helper.fail("a lone villager should keep its post (home there, no bedroom in town): post " + post.toShortString()
                    + ", " + seen + ", owns a bedroom " + outlier.ownsBedroom);
            return;
        }
        helper.succeed();
    }

    private static VillagerConversion.Pending pending(ServerLevel level, BlockPos pos, boolean settler) {
        return new VillagerConversion.Pending(level.dimension(), pos, FARMER, null, 0F, "plains", settler);
    }

    private static int count(SettlementData data) {
        int n = 0;
        for (SettlementData.Town ignored : data.towns()) n++;
        return n;
    }

    /** The person just added to {@code expected}, or null when the conversion went to another town or none. */
    private static Townsperson last(SettlementData.Town got, SettlementData.Town expected) {
        if (got != expected) return null;
        List<Townsperson> people = got.settlement.people;
        return people.isEmpty() ? null : people.get(people.size() - 1);
    }

    /** True when their entity's home is {@code home}; an entity that could not be placed is DailyTick's (no check). */
    private static boolean homeIs(ServerLevel level, Townsperson person, BlockPos home) {
        Entity e = level.getEntity(person.id);
        if (!(e instanceof TownspersonEntity t)) return person.spawnPending;
        boolean ok = home.equals(t.home());
        t.discard();
        return ok;
    }
}
