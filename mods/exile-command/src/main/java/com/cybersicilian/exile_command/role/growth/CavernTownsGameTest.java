package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Cavern towns 2 (#2662), what can be checked without a generated Undergarden: the Undergarden's site settings read
 * from JSON; lava by the floor is read as heat, which draws the Runehands and is no need; a hub's hall is open about
 * 120 across and 40 high over a flat floor, with its great lamps hung under the roof; the deep peoples follow the site;
 * and the lamps are light blocks the lamp-day turns from night to full day.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CavernTownsGameTest {
    private CavernTownsGameTest() {
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void theUndergardensSettingsReadFromJson(GameTestHelper h) {
        String json = "{\"min_floor\": 12, \"max_floor\": 160, \"ceiling\": true, \"sun_scale\": 4, \"ruin_hall\": true,"
                + " \"wall\": {\"Name\": \"minecraft:stone\"}, \"paving\": {\"Name\": \"minecraft:cobblestone\"}}";
        CavernSite.Settings s = CavernSite.Settings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
        h.assertTrue(s.ceiling() && s.ruinHall() && s.sunScale() == 4 && s.minFloor() == 12 && s.maxFloor() == 160,
                "the Undergarden's band, roof, sun scale and ruin hall were not read: " + s);
        h.assertTrue(s.wall().is(Blocks.STONE) && s.paving().is(Blocks.COBBLESTONE), "the layer's rock was not read");
        CavernSite.Settings bare = CavernSite.Settings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow();
        h.assertTrue(!bare.ceiling() && bare.sunScale() == 1 && bare.wall().is(Blocks.DEEPSLATE), "the overworld's defaults changed");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void lavaByTheFloorIsHeatNotANeed(GameTestHelper h) {
        CavernSite.Rock base = CavernSiteGameTest.dry(CavernSiteGameTest.rock(0));
        CavernSite.Rock hot = (x, y, z) -> x == 0 && z == 0 && y == -2 ? CavernSite.Cell.LAVA : base.at(x, y, z);
        CavernSite.Score s = CavernSite.score(hot, 0, 0, 0, false);
        h.assertTrue(s.heat(), "lava under the floor was not read as heat");
        h.assertTrue((s.marks() & CavernSite.Score.HEAT) != 0, "heat is not in the marks");
        h.assertFalse(s.enough(Settlements.Size.STEADING), "heat alone sited a steading: it is a draw, not a need");
        h.assertFalse(CavernSite.score(base, 0, 0, 0, false).heat(), "a cold room was read as hot");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aHubsHallIsOpenAboutAHundredAndTwentyAcrossOverAFlatFloor(GameTestHelper h) {
        HubHollow hall = new HubHollow(0, 40, 0, 12345L);
        h.assertFalse(hall.open(0, 39, 0), "the hall's floor is not rock");
        for (int y = 40; y < 40 + 30; y++) h.assertTrue(hall.open(0, y, 0), "the hall's middle is shut at y " + y);
        int west = 0, east = 0;
        while (hall.open(west - 1, 42, 0)) west--;
        while (hall.open(east + 1, 42, 0)) east++;
        int across = east - west + 1;
        h.assertTrue(across >= 95 && across <= 140, "the hall is " + across + " across at the floor, not about " + HubHollow.ACROSS);
        h.assertFalse(hall.open(HubHollow.RADIUS + 1, 42, 0), "the hall opened past its radius");
        int roof = hall.roof(0, 0) - 40;
        h.assertTrue(roof >= 32 && roof <= 48, "the hall's roof is " + roof + " over the floor, not about 40");
        h.assertTrue(hall.open(30, 40, 0) == hall.open(30, 41, 0), "the floor near the wall is not flat");
        List<int[]> lamps = hall.lamps();
        h.assertTrue(lamps.size() >= 9, "a hub's hall should hang a grid of great lamps, got " + lamps.size());
        for (int[] l : lamps) {
            h.assertTrue(hall.open(l[0], l[1], l[2]) && l[1] > 44, "a great lamp is not hung in the open over the floor");
        }
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void theDeepPeoplesFollowTheSite(GameTestHelper h) {
        Map<String, Integer> forge = DeepPeoples.weights(CavernSite.Score.HEAT, Settlements.Size.HAMLET);
        h.assertTrue(forge.get(DeepPeoples.RUNEHAND) > forge.get(DeepPeoples.MYRMID), "heat should draw the Runehands");
        h.assertTrue(forge.get(DeepPeoples.SPORELING) == 0, "a hot, dry site should not draw the Myconi: they dry out");
        Map<String, Integer> damp = DeepPeoples.weights(CavernSite.Score.WATER | CavernSite.Score.HEAT, Settlements.Size.HAMLET);
        h.assertTrue(damp.get(DeepPeoples.SPORELING) > damp.get(DeepPeoples.GRAVEN), "water should draw the Myconi");
        Map<String, Integer> ruin = DeepPeoples.weights(CavernSite.Score.SHELTER | CavernSite.Score.CROSSING, Settlements.Size.HUB);
        h.assertTrue(ruin.get(DeepPeoples.GRAVEN) > ruin.get(DeepPeoples.RUNEHAND), "a ruin should draw the Lithari");
        h.assertTrue(ruin.get(DeepPeoples.MYRMID) > ruin.get(DeepPeoples.SPORELING), "a crossing should draw the Formici");
        h.assertTrue(ruin.get(DeepPeoples.GNAWLING) > DeepPeoples.weights(0, Settlements.Size.STEADING).get(DeepPeoples.GNAWLING),
                "a crowded hub should draw more Skritchi than a steading");
        h.assertTrue(forge.size() == 6, "the deep peoples are the six on the creation sheet");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void theLampsAreLightsTheLampDayTurns(GameTestHelper h) {
        h.assertTrue(LampDay.level(0.0) == LampDay.DAY, "the lamps are not full at noon");
        h.assertTrue(LampDay.level(0.5) == LampDay.NIGHT, "the lamps are not down at midnight");
        h.assertTrue(LampDay.level(0.75) > LampDay.NIGHT && LampDay.level(0.75) < LampDay.DAY, "the lamps do not come up through dawn");
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        BoundingBox box = new BoundingBox(o.getX(), o.getY(), o.getZ(), o.getX() + 10, o.getY() + 6, o.getZ() + 10);
        CavernPiece chamber = new CavernPiece(CavernPiece.Kind.CHAMBER, box, o.getY() + 1, o.getY() + 1, 0, 4,
                Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        chamber.chamber(h.getLevel(), box);
        List<BlockPos> lamps = chamber.lamps();
        h.assertTrue(!lamps.isEmpty(), "the chamber has no lamps");
        for (BlockPos lamp : lamps) {
            BlockState s = h.getLevel().getBlockState(lamp);
            h.assertTrue(s.is(Blocks.LIGHT) && s.getValue(LightBlock.LEVEL) == LampDay.NIGHT, "a lamp is not a light at night's level: " + lamp.toShortString());
            h.assertTrue(h.getLevel().getBlockState(lamp.below()).is(Blocks.STONE), "a lamp's post is not the layer's wall rock");
            LampDay.turn(h.getLevel(), lamp, LampDay.DAY);
            h.assertTrue(h.getLevel().getBlockState(lamp).getValue(LightBlock.LEVEL) == LampDay.DAY, "the lamp-day did not turn a lamp up");
        }
        h.assertTrue(h.getLevel().getBlockState(new BlockPos(o.getX() + 5, o.getY(), o.getZ() + 5)).is(Blocks.COBBLESTONE),
                "the chamber's floor is not the layer's paving");
        h.succeed();
    }
}
