package com.cybersicilian.exile_wilderness.block.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.SkyCritter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The isles' own plants and the mere skater's footing (docs/sky-life.md, "Each isle's own plant and creature"), as far
 * as a server can check: the parasol bloom's rules, a ripe head picked, a beaded reed tapped, kitegrass that keeps its
 * lean and falls with its soil, and where a skater can stand. How they look is a client check.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class IslePlantsGameTest {
    private IslePlantsGameTest() {
    }

    private static BlockHitResult hit(GameTestHelper h, BlockPos rel) {
        BlockPos at = h.absolutePos(rel);
        return new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
    }

    @GameTest(template = "empty")
    public static void aParasolBloomRipensAloftByDay(GameTestHelper h) {
        h.assertTrue(ParasolBloomBlock.ripens(true, true, true), "a bloom in the Welkin's daylight should ripen");
        h.assertFalse(ParasolBloomBlock.ripens(false, true, true), "a bloom below the Welkin ripened");
        h.assertFalse(ParasolBloomBlock.ripens(true, false, true), "a bloom ripened at night");
        h.assertFalse(ParasolBloomBlock.ripens(true, true, false), "a bloom ripened under a roof");
        h.assertTrue(ParasolBloomBlock.room(ParasolBloomBlock.CROWD - 1), "a thin stand should take one more");
        h.assertFalse(ParasolBloomBlock.room(ParasolBloomBlock.CROWD), "a full stand took one more");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aRipeHeadIsPickedAndStartsAgain(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at.below(), Blocks.GRASS_BLOCK);
        BlockState ripe = SkyBlocks.PARASOL_BLOOM.get().defaultBlockState().setValue(ParasolBloomBlock.RIPE, true);
        h.setBlock(at, ripe);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        h.getBlockState(at).useWithoutItem(h.getLevel(), player, hit(h, at));
        h.assertBlockProperty(at, ParasolBloomBlock.RIPE, false);
        h.assertItemEntityPresent(SkyBlocks.PARASOL_BLOOM.get().asItem(), at, 2.0);
        h.setBlock(at.below(), Blocks.AIR);
        h.assertBlockNotPresent(SkyBlocks.PARASOL_BLOOM.get(), at);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aBeadedReedFillsABottle(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at.below(), Blocks.MUD);
        h.setBlock(at, SkyBlocks.MISTREED.get().defaultBlockState().setValue(MistreedBlock.BEADED, true));
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        h.getBlockState(at).useItemOn(player.getMainHandItem(), h.getLevel(), player, InteractionHand.MAIN_HAND, hit(h, at));
        h.assertBlockProperty(at, MistreedBlock.BEADED, false);
        h.assertTrue(player.getMainHandItem().is(Items.POTION), "the bottle should come away full");
        // A dry reed gives nothing.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        h.getBlockState(at).useItemOn(player.getMainHandItem(), h.getLevel(), player, InteractionHand.MAIN_HAND, hit(h, at));
        h.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "a dry reed filled a bottle");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void kitegrassKeepsItsLean(GameTestHelper h) {
        BlockState east = SkyBlocks.KITEGRASS.get().defaultBlockState().setValue(KitegrassBlock.FACING, Direction.EAST);
        h.assertTrue(east.rotate(Rotation.CLOCKWISE_90).getValue(KitegrassBlock.FACING) == Direction.SOUTH,
                "a turned kitegrass should lean the turned way");
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at.below(), Blocks.STONE);
        h.assertFalse(east.canSurvive(h.getLevel(), h.absolutePos(at)), "kitegrass stood on bare stone");
        h.setBlock(at.below(), Blocks.GRASS_BLOCK);
        h.assertTrue(east.canSurvive(h.getLevel(), h.absolutePos(at)), "kitegrass should stand on turf");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aMereSkaterKeepsToTheWater(GameTestHelper h) {
        BlockPos pool = new BlockPos(1, 1, 1);
        // A walled pool, so the water stays where it is put.
        for (Direction side : Direction.Plane.HORIZONTAL) h.setBlock(pool.relative(side), Blocks.STONE);
        h.setBlock(pool, Blocks.WATER);
        // The empty template is a barrier box: clear the air a critter needs over the pool and over the bank.
        for (BlockPos at : new BlockPos[] {pool, pool.east()}) {
            h.setBlock(at.above(), Blocks.AIR);
            h.setBlock(at.above(2), Blocks.AIR);
        }
        SkyCritter.Kind skater = SkyCritter.Kind.MERE_SKATER, petal = SkyCritter.Kind.PETAL_SKIMMER;
        h.assertTrue(SkyCritter.spot(skater, h.getLevel(), h.absolutePos(pool.above())), "a skater should stand on water: below "
                + h.getLevel().getBlockState(h.absolutePos(pool)) + ", at " + h.getLevel().getBlockState(h.absolutePos(pool.above()))
                + ", above " + h.getLevel().getBlockState(h.absolutePos(pool.above(2))));
        h.assertFalse(SkyCritter.spot(skater, h.getLevel(), h.absolutePos(pool.east().above())), "a skater stood on stone");
        h.assertTrue(SkyCritter.spot(petal, h.getLevel(), h.absolutePos(pool.east().above())), "a skimmer should fly over land");
        h.succeed();
    }
}
