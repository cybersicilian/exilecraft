package com.cybersicilian.exile_core.fishing.trap;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import com.cybersicilian.exile_core.fishing.CritterBait;
import com.cybersicilian.exile_core.fishing.Tackle;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Set traps ({@link Traps}): a baited fish pot in still water lifts fish for bait and nothing dry, unbaited or in
 * running water; a box trap takes a ground critter whole, gives it to a net or lets it go, and never takes a flier.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TrapsGameTest {
    private TrapsGameTest() {}

    @GameTest(template = "empty", batch = "traps")
    public static void aBaitedPotLiftsFishFromStillWater(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, Traps.FISH_POT.get().defaultBlockState().setValue(FishPotBlock.WATERLOGGED, true));
        FishPotBlockEntity pot = (FishPotBlockEntity) level.getBlockEntity(h.absolutePos(at));
        h.assertTrue(pot != null, "a fish pot has its block entity");
        level.getChunkAt(h.absolutePos(at)).removeData(CompatAttachments.TRAP_WATER);   // a full stock, whatever a neighbouring test fished
        h.assertTrue(pot.lift(level, p -> List.of(new ItemStack(Items.COD)), true) == 0, "an unbaited pot lifts nothing");
        ItemStack bait = new ItemStack(Tackle.MADE_BAIT.get(Tackle.BAITS.indexOf("cut_bait")).get(), 3);
        h.assertTrue(CritterBait.of(bait).isPresent() && pot.bait(bait) && bait.isEmpty(), "bait a hook takes goes in the pot, the whole stack");
        h.assertTrue(pot.period() <= FishPotBlockEntity.CYCLE_TICKS && pot.period() >= FishPotBlockEntity.CYCLE_TICKS / 2,
                "quicker bait shortens the wait, to half at most: " + pot.period());
        h.assertTrue(pot.lift(level, p -> List.of(new ItemStack(Items.COD)), false) == 0, "running water is the weir's");
        h.assertTrue(pot.lift(level, p -> List.of(new ItemStack(Items.CHEST), new ItemStack(Items.STICK)), true) == 0 && pot.bait().getCount() == 3,
                "crates and junk stay down, and cost no bait");
        h.assertTrue(pot.lift(level, p -> List.of(new ItemStack(Items.COD)), true) == 1, "a baited pot in still water lifts a fish");
        h.assertTrue(pot.caught().size() == 1 && pot.caught().get(0).is(Items.COD), "the fish waits in the pot");
        h.assertTrue(pot.bait().getCount() == (CritterBait.keep(pot.bait()) > 0 ? pot.bait().getCount() : 2), "a fish uses a piece of bait");
        h.assertTrue(level.getBlockState(h.absolutePos(at)).getValue(FishPotBlock.FULL), "a pot with a catch shows it");
        List<ItemStack> out = pot.takeOne();
        h.assertTrue(out.size() == 1 && out.get(0).is(Items.COD) && !pot.bait().isEmpty(), "an empty hand lifts the catch and leaves the bait");
        h.assertTrue(!level.getBlockState(h.absolutePos(at)).getValue(FishPotBlock.FULL), "an emptied pot shows empty");
        for (int i = 0; i < FishPotBlockEntity.ROOM + 2; i++) pot.lift(level, p -> List.of(new ItemStack(Items.COD)), true);
        h.assertTrue(pot.caught().stream().filter(s -> s.is(Items.COD)).count() <= FishPotBlockEntity.ROOM, "a pot holds no more than its room");

        BlockPos dry = new BlockPos(3, 2, 1);
        h.setBlock(dry, Traps.FISH_POT.get().defaultBlockState());
        FishPotBlockEntity ashore = (FishPotBlockEntity) level.getBlockEntity(h.absolutePos(dry));
        ashore.bait(new ItemStack(Tackle.MADE_BAIT.get(0).get()));
        h.assertTrue(ashore.lift(level, p -> List.of(new ItemStack(Items.COD)), true) == 0, "a pot on dry land lifts nothing");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "traps")
    public static void aBoxTrapTakesAGroundCritterWhole(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at.below(), Blocks.STONE);
        h.setBlock(at, Traps.BOX_TRAP.get());
        BoxTrapBlockEntity trap = (BoxTrapBlockEntity) level.getBlockEntity(h.absolutePos(at));
        h.assertTrue(trap != null, "a box trap has its block entity");
        Rabbit rabbit = h.spawn(EntityType.RABBIT, at.above());
        Bee bee = h.spawn(EntityType.BEE, at.above(2));
        h.assertTrue(BoxTrapBlockEntity.takes(rabbit), "a rabbit is a ground critter");
        h.assertTrue(!BoxTrapBlockEntity.takes(bee), "a flier is a net's catch, not a trap's");
        bee.discard();
        h.assertTrue(!trap.check(level) && !trap.holds(), "an unbaited trap takes nothing");
        ItemStack carrots = new ItemStack(Items.CARROT, 4);
        h.assertTrue(carrots.is(Traps.BOX_BAIT) && trap.bait(carrots) && carrots.getCount() == 3, "one piece of bait sets the trap");
        h.assertTrue(level.getBlockState(h.absolutePos(at)).getValue(BoxTrapBlock.BAITED), "a baited trap shows its bait");
        h.assertTrue(!trap.bait(carrots), "a set trap takes no second bait");
        var foodsWas = BoxTrapBlockEntity.foods;
        try {
            BoxTrapBlockEntity.foods = id -> id.equals("minecraft:rabbit") ? List.of("minecraft:carrot") : List.of();
            h.assertTrue(trap.likes(rabbit) && trap.calls(rabbit) == BoxTrapBlockEntity.DRAW_LIKED, "bait a critter likes calls it from farther");
            BoxTrapBlockEntity.foods = id -> List.of("minecraft:wheat");
            h.assertTrue(!trap.likes(rabbit) && trap.calls(rabbit) == BoxTrapBlockEntity.DRAW, "other bait calls it from near");
        } finally {
            BoxTrapBlockEntity.foods = foodsWas;
        }
        h.assertTrue(Traps.isBoxBait(new ItemStack(Items.COOKED_BEEF)) && !Traps.isBoxBait(new ItemStack(Items.STICK)), "anything edible baits a trap");
        h.assertTrue(trap.spring(level, rabbit) && trap.holds() && !rabbit.isAlive(), "the box drops and holds the rabbit");
        h.assertTrue(trap.bait().isEmpty() && level.getBlockState(h.absolutePos(at)).getValue(BoxTrapBlock.SPRUNG), "the bait is eaten and the box is down");
        h.assertTrue(!trap.check(level), "a sprung trap takes nothing more");

        ItemStack full = trap.intoNet(new ItemStack(Items.STICK, 2));
        NettedCritterItem.Netted netted = full.get(CritterNet.NETTED.get());
        h.assertTrue(netted != null && netted.net().getCount() == 1 && netted.net().is(Items.STICK), "a net takes the critter as a swing would");
        h.assertTrue(EntityType.by(netted.entity().copyTag()).orElse(null) == EntityType.RABBIT, "the netted critter is the rabbit");
        h.assertTrue(!trap.holds() && !level.getBlockState(h.absolutePos(at)).getValue(BoxTrapBlock.SPRUNG), "the trap stands open again");

        Rabbit second = h.spawn(EntityType.RABBIT, at.above());
        trap.bait(carrots);
        trap.spring(level, second);
        AABB box = new AABB(h.absolutePos(at)).inflate(2);
        int before = level.getEntitiesOfClass(Rabbit.class, box).size();
        h.assertTrue(trap.release(level) && !trap.holds(), "an empty hand lets the critter go");
        h.assertTrue(level.getEntitiesOfClass(Rabbit.class, box).size() == before + 1, "the rabbit is back in the world");
        h.assertTrue(!trap.release(level), "an empty trap has nothing to let go");
        h.succeed();
    }

    /** A fishing errand's done-tag has a prize table, and its roll is tackle. */
    @GameTest(template = "empty", batch = "traps")
    public static void aFishingErrandPaysInTackle(GameTestHelper h) {
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        for (String tag : List.of("errands:fished_for_town", "errands:anglers_due")) {
            h.assertTrue(com.cybersicilian.exile_core.ask.ErrandPrizes.prizes(h.getLevel().getServer()).containsKey(tag), tag + " has a prize");
            List<ItemStack> won = com.cybersicilian.exile_core.ask.ErrandPrizes.roll(player, List.of(tag));
            h.assertTrue(!won.isEmpty(), tag + " pays something");
            for (ItemStack s : won) {
                h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals(ExileCore.MODID),
                        "the prize is our tackle: " + s);
            }
        }
        h.assertTrue(com.cybersicilian.exile_core.ask.ErrandPrizes.roll(player, List.of("errands:carried_for_town")).isEmpty(), "other errands pay no prize");
        h.succeed();
    }
}
