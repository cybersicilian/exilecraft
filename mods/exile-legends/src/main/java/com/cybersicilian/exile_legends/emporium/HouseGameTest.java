package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HouseGameTest {
    private HouseGameTest() {}

    @GameTest(template = "empty", batch = "house_of_boul")
    public static void archiveGalleryAndInterruptedCouncil(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var house = server.getLevel(HouseOfBoul.LEVEL);
        if (house == null) { h.fail("No House of Boul dimension"); return; }
        var data = new HouseData();
        HouseRooms.furnish(house, data);
        var entry = HouseRooms.EXIT.north(2);
        h.assertTrue(HouseOfBoul.safe(house, entry) != null, "Safe archive landing");
        for (var stone : TwistedArch.FRAME.entrySet())
            h.assertTrue(house.getBlockState(HouseRooms.EXIT.offset(stone.getKey())).is(stone.getValue()), "Return arch");
        HouseRooms.DESKS.forEach((pos, station) -> h.assertFalse(house.isEmptyBlock(pos), "Missing " + station));
        var old = house.getBlockState(entry);
        try {
            house.setBlockAndUpdate(entry, Blocks.STONE.defaultBlockState());
            var shifted = HouseOfBoul.safe(house, entry);
            h.assertTrue(shifted != null && !entry.closerToCenterThan(shifted, 0.75), "Move off obstructed landing");
        } finally {
            house.setBlockAndUpdate(entry, old);
        }
        HouseRooms.chamber(house);
        var show = new PrivateFunction(UUID.randomUUID());
        var bounds = new AABB(HouseRooms.CHAMBER).inflate(12);
        try {
            h.assertTrue(show.seat(house), "Seat all delegates");
            h.assertTrue(house.getEntitiesOfClass(BoulDelegate.class, bounds).size() == 17, "Full council");
            data.performance = show;
            show.tick(server, data); // missing witness, as after a disconnect
            h.assertTrue(data.performance == null, "No active performance");
            h.assertTrue(house.getEntitiesOfClass(BoulDelegate.class, bounds).isEmpty(), "No remaining actors");
        } finally {
            show.clear();
        }
        h.succeed();
    }
}
