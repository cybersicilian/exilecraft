package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The crime skills' own things (#1552): a firebomb's 3x3, a fuse trail's run, a full plunder sack's slow. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CrimeItemsGameTest {
    private CrimeItemsGameTest() {}

    @GameTest(template="empty", batch="perk_verbs")
    public static void rejectedHoldKeepsEveryItem(GameTestHelper h) {
        var stack=new ItemStack(Items.IRON_INGOT,9);
        var box=new net.minecraft.world.SimpleContainer(1);
        box.setItem(0,stack.copyWithCount(61));
        var slot=net.minecraft.world.entity.SlotAccess.forContainer(box,0);
        int remaining=Stores.stow(List.of(net.minecraft.world.entity.SlotAccess.NULL,slot),stack,9);
        h.assertTrue(remaining==6 && slot.get().getCount()==64,"A refusal or full slot consumed plunder");
        h.assertTrue(stack.getCount()==9,"The accounting snapshot was mutated");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void containerDiffKeepsOrderAndComponents(GameTestHelper h) {
        ItemStack renamed = new ItemStack(Items.APPLE, 3);
        renamed.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Orchard"));
        var before = List.of(new ItemStack(Items.APPLE, 8), new ItemStack(Items.STICK, 1));
        var after = List.of(renamed, new ItemStack(Items.STICK, 4), new ItemStack(Items.APPLE, 2), renamed.copy());
        var change = Stores.difference(before, after);
        h.assertTrue(change.lost() && change.gained().size() == 2, "missed swapped goods");
        h.assertTrue(ItemStack.matches(change.gained().get(0), renamed.copyWithCount(6)), "lost name or count");
        h.assertTrue(ItemStack.matches(change.gained().get(1), new ItemStack(Items.STICK, 3)), "wrong order");
        h.assertTrue(renamed.getCount() == 3 && !Stores.difference(after, after).lost(), "changed snapshot");
        h.succeed();
    }

    private static void floor(GameTestHelper h, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, 2, z)), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static int fires(ServerLevel level, BlockPos at, int r) {
        int n = 0;
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-r, 0, -r), at.offset(r, 0, r))) {
            if (level.getBlockState(b).getBlock() instanceof BaseFireBlock) n++;
        }
        return n;
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aFirebombSetsAThreeByThreeAlight(GameTestHelper h) {
        floor(h, 1, 1, 5, 5);
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        int set = Firebomb.burst(h.getLevel(), null, at, at.below());
        int lit = fires(h.getLevel(), at, 1), wide = fires(h.getLevel(), at, 2) - lit;
        floor(h, 1, 1, 5, 5);
        if (set < 9 || lit < 9) h.fail("a firebomb set " + lit + " of a 3x3 alight");
        else if (wide > 0) h.fail("a firebomb with no bonus burnt past its 3x3");
        else h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFuseTrailRunsItsLength(GameTestHelper h) {
        floor(h, 1, 2, 6, 2);
        ServerPlayer p = CrimePerksGameTest.player(h, "ci_fuse", "arson", 30, FuseTrail.PERK);
        h.runAfterDelay(1, () -> {
            ServerLevel level = h.getLevel();
            List<BlockPos> line = new ArrayList<>();
            for (int x = 1; x <= 6; x++) {
                BlockPos c = h.absolutePos(new BlockPos(x, 2, 2));
                level.setBlockAndUpdate(c, CrimeItems.ETHANOL_TRAIL.get().defaultBlockState());
                line.add(c);
            }
            FuseTrail.burn(level, line.get(0));
            h.runAfterDelay(FuseTrail.RUN_TICKS * 6 + 4, () -> {
                long left = line.stream().filter(c -> level.getBlockState(c).is(CrimeItems.ETHANOL_TRAIL.get())).count();
                floor(h, 1, 2, 6, 2);
                BlockPos from = h.absolutePos(new BlockPos(1, 1, 2));
                int poured = FuseTrail.pour(level, p, from, Direction.EAST);
                boolean laid = level.getBlockState(from.above()).is(CrimeItems.ETHANOL_TRAIL.get());
                floor(h, 1, 2, 6, 2);
                CrimePerksGameTest.done(h, left > 0 ? left + " of the line never caught" : poured == 0 || !laid ? "nothing poured" : null, p);
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFullPlunderSackSlowsItsCarrier(GameTestHelper h) {
        ServerPlayer p = CrimePerksGameTest.player(h, "ci_sack", "plundering", 0);
        ItemStack sack = new ItemStack(CrimeItems.PLUNDER_SACK.get());
        List<ItemStack> goods = new ArrayList<>();
        for (int i = 0; i < PlunderSack.SLOTS; i++) goods.add(new ItemStack(Items.COBBLESTONE));
        sack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(goods));
        ItemStack carried = sack.copy();
        p.getInventory().add(sack);
        // In the game a player ticks from their connection; a mock player's connection is never ticked, so the sack's
        // weight (read on PlayerTickEvent, once a second) would never be felt. Tick them as their connection would.
        h.onEachTick(p::doTick);
        h.runAfterDelay(25, () -> {
            AttributeModifier slow = p.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(PlunderSack.SLOWED);
            CrimePerksGameTest.done(h, !PlunderSack.full(carried) ? "27 stacks did not fill the sack"
                    : slow == null || slow.amount() > -0.19 ? "a full sack did not slow its carrier" : null, p);
        });
    }
}
