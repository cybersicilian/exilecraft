package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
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
            h.assertTrue(house.getBlockState(HouseRooms.EXIT.offset(stone.getKey())).is(stone.getValue().material().get()), "Return arch");
        HouseRooms.DESKS.forEach((pos, station) -> h.assertFalse(house.isEmptyBlock(pos), "Missing " + station));
        var old = house.getBlockState(entry);
        try {
            house.setBlockAndUpdate(entry, Blocks.STONE.defaultBlockState());
            var shifted = HouseOfBoul.safe(house, entry);
            h.assertTrue(shifted != null && !entry.closerToCenterThan(shifted, 0.75), "Move off obstructed landing");
        } finally {
            house.setBlockAndUpdate(entry, old);
        }
        BoulCity.build(house);
        BoulCity.build(house);
        h.assertTrue(HouseOfBoul.safe(house,BoulCity.ARRIVAL)!=null,"Balcony landing");
        h.assertTrue(house.isEmptyBlock(BoulCity.ARRIVAL.above()),"Balcony sightline");
        for (var w:BoulCity.Ward.values()) {
            h.assertTrue(house.getBlockState(w.desk()).is(HouseFitting.DIRECTORY.block()),w.name);
            for (int i=0;i<w.signs.size();i++) h.assertFalse(house.isEmptyBlock(w.sign(i)),w.signs.get(i));
        }
        for (var scope:BoulCity.SCOPES) h.assertTrue(house.getBlockState(scope).is(HouseFitting.SCALES.block()),"Lens");
        for (var w:BoulCity.Ward.values()) {
            var room=WardRooms.plan(w);
            WardRooms.build(house,room);
            WardRooms.build(house,room);
            h.assertTrue(HouseOfBoul.safe(house,room.entry)!=null && house.isEmptyBlock(room.entry)
                    && house.isEmptyBlock(room.entry.above()),"Landing "+w.name);
            h.assertTrue(house.getBlockState(room.exit).is(HouseFitting.DIRECTORY.block()),"Street exit "+w.name);
            for (var local:room.blocks.keySet()) {
                var id=BuiltInRegistries.BLOCK.getKey(house.getBlockState(room.base.offset(local)).getBlock());
                h.assertTrue(id.getNamespace().startsWith("exile_"),"Ward material "+id);
            }
        }
        var docket = new Docket();
        for (int i=0;i<=Motions.CASES.size();i++) {
            docket.q = Math.min(i,10);
            docket.step = i==11 ? 6 : 0;
            HouseStages.build(house,docket);
            var base = HouseStages.base(docket);
            assertFittings(h,house,base,11,16);
            h.assertTrue(house.isEmptyBlock(base.offset(0,1,12)), "Clear landing " + i);
            h.assertTrue(house.getBlockState(HouseStages.desk(base)).is(HouseFitting.DIRECTORY.block()), "Exit " + i);
            if (!docket.deep()) for (var stop : docket.task().stops()) {
                if (i==4 && stop.z()==0 || i==10 && stop.z()==6) continue;
                h.assertFalse(house.isEmptyBlock(HouseStages.at(base,stop)), "Missing " + stop.cue());
            }
        }
        HouseRooms.chamber(house);
        assertFittings(h, house, HouseRooms.ARCHIVE, 13, 13);
        assertFittings(h, house, HouseRooms.CHAMBER, 9, 16);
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

    private static void assertFittings(GameTestHelper h, ServerLevel level, BlockPos base, int width, int length) {
        for (var at : BlockPos.betweenClosed(base.offset(-width, 0, -length), base.offset(width, 9, length))) {
            var state = level.getBlockState(at);
            if (state.isAir()) continue;
            var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (!key.getNamespace().startsWith("exile_")) h.fail("Unexpected " + key + " at " + at);
        }
    }
}
