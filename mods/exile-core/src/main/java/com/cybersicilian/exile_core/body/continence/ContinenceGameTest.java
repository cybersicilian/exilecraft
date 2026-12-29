package com.cybersicilian.exile_core.body.continence;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

/**
 * Going into a composter fills it with compost; spare waste drops as night soil; an accident soils you and drops
 * night soil at your feet; night soil and rot are compostable; fed livestock leave night soil once per feeding.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ContinenceGameTest {
    private static final BlockPos SPOT = new BlockPos(1, 2, 1);
    private static final GameProfile GOER =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-00000000c071"), "continence_test");

    private ContinenceGameTest() {}

    // a FakePlayer, not makeMockServerPlayerInLevel: the mock's connection rejects NeoForge's attachment sync
    private static ServerPlayer goer(GameTestHelper helper, double fill) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), GOER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(SPOT.east(2)));
        p.moveTo(at.x, at.y, at.z);
        p.removeAllEffects();
        ContinenceEvents.state(p).set(fill);
        return p;
    }

    /**
     * Night soil lying within two blocks of {@code rel}. Earlier batches reuse these spots and leave their drops, so a
     * test counts before and after its own go and compares the two.
     */
    private static int nightSoilNear(GameTestHelper helper, BlockPos rel) {
        AABB box = new AABB(helper.absolutePos(rel)).inflate(2);
        return helper.getLevel().getEntities(EntityType.ITEM, box, e -> e.getItem().is(ExileContinence.NIGHT_SOIL.get()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void useTop(ServerPlayer p, BlockPos at) {
        var hit = new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, at, hit));
    }

    @GameTest(template = "empty")
    public static void openGroundWorksAsSoonAsThePotAppears(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            double minimum = ContinenceEvents.CFG.minimumToGo();
            ServerPlayer p = goer(helper, minimum - 0.01);
            BlockPos at = helper.absolutePos(SPOT);
            helper.setBlock(SPOT, Blocks.GRASS_BLOCK);
            helper.setBlock(SPOT.above(), Blocks.AIR);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            int before = nightSoilNear(helper, SPOT.above());
            p.setShiftKeyDown(true);
            try {
                useTop(p, at);
                helper.assertTrue(ContinenceEvents.state(p).meter().fill() == minimum - 0.01, "Too early to go");
                ContinenceEvents.state(p).set(minimum);
                p.setShiftKeyDown(false);
                useTop(p, at);
                helper.assertTrue(ContinenceEvents.state(p).meter().fill() == minimum, "Standing use must pass");
                p.setShiftKeyDown(true);
                helper.setBlock(SPOT.above(), Blocks.STONE);
                useTop(p, at);
                helper.assertTrue(ContinenceEvents.state(p).meter().fill() == minimum, "Ground must be open");
                helper.setBlock(SPOT.above(), Blocks.AIR);
                useTop(p, at);
                helper.assertTrue(ContinenceEvents.state(p).meter().fill() == 0, "Bare ground should empty the meter");
                helper.assertTrue(!p.hasEffect(ExileContinence.SOILED), "Going outside is not an accident");
                helper.assertTrue(nightSoilNear(helper, SPOT.above()) == before + 1, "Expected one Night Soil");
            } finally {
                p.setShiftKeyDown(false);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void goingIntoAComposterAddsLayers(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            helper.setBlock(SPOT, Blocks.COMPOSTER);
            ServerPlayer p = goer(helper, 1.0);
            BlockPos at = helper.absolutePos(SPOT);
            int added = ContinenceEvents.goIntoComposter(p, at, helper.getLevel().getBlockState(at));
            helper.assertBlockProperty(SPOT, ComposterBlock.LEVEL, 4);
            if (added != 4 || ContinenceEvents.state(p).meter().fill() != 0) {
                helper.fail("A full meter added " + added + " layers and left fill " + ContinenceEvents.state(p).meter().fill());
                return;
            }
            // a nearly full composter takes what fits; the rest drops as night soil
            helper.setBlock(SPOT, Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, 5));
            ContinenceEvents.state(p).set(1.0);
            int lying = nightSoilNear(helper, SPOT);
            ContinenceEvents.goIntoComposter(p, at, helper.getLevel().getBlockState(at));
            helper.assertBlockProperty(SPOT, ComposterBlock.LEVEL, 7);
            int spare = nightSoilNear(helper, SPOT) - lying;
            if (spare != 2) {
                helper.fail("Expected 2 spare night soil beside a level-5 composter, found " + spare);
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void anAccidentSoilsAndDropsNightSoil(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            ServerPlayer p = goer(helper, 1.0);
            int lying = nightSoilNear(helper, SPOT.east(2));
            ContinenceEvents.update(p);
            if (!p.hasEffect(ExileContinence.SOILED)) {
                helper.fail("A full meter did not soil the player");
                return;
            }
            if (ContinenceEvents.state(p).meter().fill() != 0) {
                helper.fail("The accident left fill " + ContinenceEvents.state(p).meter().fill());
                return;
            }
            int dropped = nightSoilNear(helper, SPOT.east(2)) - lying;
            if (dropped != 4) {
                helper.fail("Expected 4 night soil at the player's feet, found " + dropped);
                return;
            }
            p.removeAllEffects();
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void nightSoilAndRotCompost(GameTestHelper helper) {
        for (ItemStack s : new ItemStack[] {new ItemStack(ExileContinence.NIGHT_SOIL.get()),
                new ItemStack(com.cybersicilian.exile_core.food.ExileFood.ROT.get())}) {
            if (s.getItemHolder().getData(NeoForgeDataMaps.COMPOSTABLES) == null) {
                helper.fail(s.getItem() + " is not compostable");
                return;
            }
        }
        helper.succeed();
    }

    /** A toilet holds two full goes, spills the third, gives its night soil out of the bottom, and is fired in the kiln. */
    @GameTest(template = "empty")
    public static void aToiletHoldsNightSoilForAHopper(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            BlockPos rel = SPOT.south(2);
            helper.setBlock(rel, ExileContinence.TOILET.get().defaultBlockState());
            BlockPos at = helper.absolutePos(rel);
            ServerPlayer p = goer(helper, 1.0);
            ContinenceEvents.goIntoToilet(p, at, helper.getLevel().getBlockState(at));
            helper.assertBlockProperty(rel, ToiletBlock.NIGHT_SOIL, 4);
            ContinenceEvents.state(p).set(1.0);
            ContinenceEvents.goIntoToilet(p, at, helper.getLevel().getBlockState(at));
            ContinenceEvents.state(p).set(1.0);
            int lying = nightSoilNear(helper, rel);
            ContinenceEvents.goIntoToilet(p, at, helper.getLevel().getBlockState(at));
            helper.assertBlockProperty(rel, ToiletBlock.NIGHT_SOIL, ToiletBlock.CAPACITY);
            int spilled = nightSoilNear(helper, rel) - lying;
            if (spilled != 4) {
                helper.fail("A full toilet should spill the third go's 4 night soil, spilled " + spilled);
                return;
            }
            var outlet = ExileContinence.TOILET.get().getContainer(helper.getLevel().getBlockState(at), helper.getLevel(), at);
            ItemStack taken = outlet.removeItem(0, 1);
            outlet.setChanged();
            if (!taken.is(ExileContinence.NIGHT_SOIL.get()) || taken.getCount() != 1) {
                helper.fail("The outlet gave " + taken);
                return;
            }
            helper.assertBlockProperty(rel, ToiletBlock.NIGHT_SOIL, ToiletBlock.CAPACITY - 1);
            if (com.cybersicilian.exile_core.pottery.PotteryTables.firing(new ItemStack(ExileContinence.UNFIRED_TOILET.get())) == null) {
                helper.fail("No pit kiln firing for the unfired toilet");
                return;
            }
            helper.succeed();
        });
    }

    /** A cow fed wheat leaves one night soil; fed again while in love it takes nothing and leaves nothing (#439). */
    @GameTest(template = "empty")
    public static void fedLivestockLeavesNightSoilOnce(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            BlockPos rel = SPOT.north().east();
            var cow = helper.spawn(EntityType.COW, rel);
            ServerPlayer p = goer(helper, 0);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 2));
            p.interactOn(cow, InteractionHand.MAIN_HAND);
            p.interactOn(cow, InteractionHand.MAIN_HAND);
            int left = p.getMainHandItem().getCount(), soil = nightSoilNear(helper, rel);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (left != 1 || soil != 1) {
                helper.fail("Two feeds should take 1 wheat and leave 1 night soil; " + left + " wheat left, " + soil + " soil");
                return;
            }
            helper.succeed();
        });
    }
}
