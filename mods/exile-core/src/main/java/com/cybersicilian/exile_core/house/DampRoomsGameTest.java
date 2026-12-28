package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestRooms;
import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.Paints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DampRoomsGameTest {
    private DampRoomsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void aDampCellarChangesOnlyExposedBlocks(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos dirt = o.offset(1, 0, 1), gravel = o.offset(2, 0, 1), hidden = o.offset(0, 0, 0);
        try {
            TestRooms.stoneBox(level, o);
            for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) {
                level.setBlock(o.offset(x, 4, z), Blocks.WATER_CAULDRON.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlockAndUpdate(dirt, Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(hidden, Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(gravel, Blocks.GRAVEL.defaultBlockState());
            BlockPos bed = o.offset(2, 0, 3);
            level.setBlockAndUpdate(bed, Blocks.PODZOL.defaultBlockState());
            level.setBlockAndUpdate(bed.east(), Blocks.PODZOL.defaultBlockState());
            level.setBlockAndUpdate(bed.above(), Blocks.BROWN_MUSHROOM.defaultBlockState());
            for (int i = 1; i <= 9; i++) {
                h.assertTrue(DampRooms.pulse(level, o.offset(1, 1, 1), i * DampExposure.INTERVAL), "closed cellar is damp");
            }
            h.assertTrue(level.getBlockState(dirt).is(Blocks.MUD), "dirt becomes mud");
            h.assertTrue(level.getBlockState(gravel).is(Blocks.CLAY), "gravel becomes clay");
            h.assertTrue(level.getBlockState(hidden).is(Blocks.DIRT), "a corner behind the floor stays dry");
            h.assertTrue(level.getBlockState(bed.east().above()).is(Blocks.BROWN_MUSHROOM), "a cap grows on the next bed");
            level.removeBlock(o.offset(1, 4, 1), false);
            h.assertTrue(!DampRooms.pulse(level, o.offset(1, 1, 1), 10 * DampExposure.INTERVAL), "opening the roof stops exposure");
            h.succeed();
        } finally {
            TestRooms.clear(level, o);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void aClearFinishSurvivesPaintButNotRebuilding(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(at, Blocks.OAK_PLANKS.defaultBlockState());
        h.assertTrue(TimberSeal.seal(level, at) && !TimberSeal.seal(level, at), "only the first finish costs oil");
        Paints.set(level, at, Paint.recolour(Paints.get(level, at), Paint.colour(DyeColor.GREEN)));
        h.assertTrue(Paint.sealed(Paints.get(level, at)), "repainting preserves the finish");
        for (int i = 1; i <= 65; i++) RoomWeathering.weather(level, at, i * DampExposure.INTERVAL);
        h.assertTrue(level.getBlockState(at).is(Blocks.OAK_PLANKS), "the sealed plank survives");
        level.removeBlock(at, false);
        level.setBlockAndUpdate(at, Blocks.OAK_PLANKS.defaultBlockState());
        h.assertTrue(!Paint.sealed(Paints.get(level, at)), "new timber needs its own finish");
        Block rotten = RoomWeathering.rotten(level.getBlockState(at));
        int first = DampExposure.Material.TIMBER.minutes(at.asLong());
        for (int i = 1; i <= first; i++) RoomWeathering.weather(level, at, i * DampExposure.INTERVAL);
        if (rotten == Blocks.AIR) {
            h.assertTrue(level.getBlockState(at).is(Blocks.OAK_PLANKS), "without Spawn there is no destructive fallback");
        } else {
            h.assertTrue(level.getBlockState(at).is(rotten), "the first stage is visible");
            for (int i = 1; i <= 20; i++) RoomWeathering.weather(level, at, (first + i) * DampExposure.INTERVAL);
            h.assertTrue(level.isEmptyBlock(at), "rotten wood eventually decays");
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void oneBucketFinishesOneFace(GameTestHelper h) {
        var level = h.getLevel();
        var oil = BuiltInRegistries.ITEM.get(ResourceLocation.parse("createdieselgenerators:plant_oil_bucket"));
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.fromString("67343664-d0cd-437f-bc9a-14a4706a1ce7"), "TimberSealer"));
        BlockPos at = h.absolutePos(new BlockPos(2, 1, 2));
        player.moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1))) {
            level.setBlockAndUpdate(p, Blocks.OAK_PLANKS.defaultBlockState());
        }
        var hand = InteractionHand.MAIN_HAND;
        var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        player.setItemInHand(hand, new ItemStack(Items.HONEYCOMB, 2));
        TimberSeal.use(new PlayerInteractEvent.RightClickBlock(player, hand, at, hit));
        TimberSeal.use(new PlayerInteractEvent.RightClickBlock(player, hand, at, hit));
        h.assertTrue(player.getItemInHand(hand).getCount() == 1 && Paint.sealed(Paints.get(level, at))
                && !Paint.sealed(Paints.get(level, at.east())), "one comb for the centre, repeat costs nothing");
        if (oil != Items.AIR) {
            player.setItemInHand(hand, new ItemStack(oil));
            TimberSeal.use(new PlayerInteractEvent.RightClickBlock(player, hand, at, hit));
            h.assertTrue(player.getItemInHand(hand).is(Items.BUCKET), "returns the bucket");
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1))) {
                h.assertTrue(Paint.sealed(Paints.get(level, p)), "all nine are sealed");
            }
        }
        h.succeed();
    }
}
