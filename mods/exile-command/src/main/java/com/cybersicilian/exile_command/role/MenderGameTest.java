package com.cybersicilian.exile_command.role;

import static com.cybersicilian.exile_command.role.RoleGameTest.barrel;
import static com.cybersicilian.exile_command.role.RoleGameTest.count;
import static com.cybersicilian.exile_command.role.RoleGameTest.floor;
import static com.cybersicilian.exile_command.role.RoleGameTest.person;
import static com.cybersicilian.exile_command.role.RoleGameTest.town;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Menders and the post's repair panel against real stores (#898, #899) and fire as damage (#900). Each test mends a
 * block no other test uses, so a mender from a neighbouring test can't fill its gap or empty its barrel.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class MenderGameTest {
    private MenderGameTest() {
    }

    /** A zombie takes the block at {@code at} out of the town (through the mixin, so the ledger records it). */
    private static void broken(GameTestHelper h, BlockPos at, Block block) {
        h.setBlock(at, block);
        Zombie z = h.spawn(EntityType.ZOMBIE, at.east());
        h.getLevel().destroyBlock(h.absolutePos(at), false, z);
        z.discard();
    }

    /** #898: the mender walks to the barrel for the block before it carries it to the gap. */
    @GameTest(template = "field", timeoutTicks = 500)
    public static void aMenderFetchesFromTheStoreItWalksTo(GameTestHelper h) {
        floor(h);
        town(h, "Fetchley");
        BlockPos wall = new BlockPos(9, 1, 9);
        broken(h, wall, Blocks.CHISELED_STONE_BRICKS);
        BlockPos at = new BlockPos(1, 1, 1);
        BarrelBlockEntity stores = barrel(h, at, new ItemStack(Items.CHISELED_STONE_BRICKS, 1));
        TownspersonEntity mender = person(h, new BlockPos(9, 1, 7), "builder");
        Vec3 chest = Vec3.atCenterOf(h.absolutePos(at));
        AtomicBoolean visited = new AtomicBoolean(), fetching = new AtomicBoolean();
        h.onEachTick(() -> {
            if (mender.distanceToSqr(chest) <= 3.5 * 3.5) visited.set(true);
            if (Roles.task(mender) == Task.FETCHING) fetching.set(true);
        });
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.CHISELED_STONE_BRICKS, wall);
            if (count(stores, Items.CHISELED_STONE_BRICKS) != 0) h.fail("the bricks should have come from the barrel");
            if (!visited.get()) h.fail("the mender should have walked to the barrel for the bricks");
            if (!fetching.get()) h.fail("the roster should have shown the mender fetching");
        });
    }

    /**
     * #899: the panel counts the stores menders reach from the gap, not the post's own box: a barrel by the gap but
     * outside the post's box covers the need; emptied, the need shows.
     */
    @GameTest(template = "field")
    public static void thePanelCountsTheStoresMendersReach(GameTestHelper h) {
        floor(h);
        town(h, "Lackwell");
        BlockPos wall = new BlockPos(9, 1, 9);
        broken(h, wall, Blocks.MOSSY_STONE_BRICKS);
        BarrelBlockEntity stores = barrel(h, new BlockPos(6, 1, 9), new ItemStack(Items.MOSSY_STONE_BRICKS, 1));
        BlockPos gap = h.absolutePos(wall);
        BlockPos post = gap.east(30); // its 31-block box reaches the gap but not the barrel, 33 blocks west
        ResourceLocation bricks = BuiltInRegistries.ITEM.getKey(Items.MOSSY_STONE_BRICKS);
        try {
            if (Repairs.pending(h.getLevel(), post, 31) < 1) h.fail("the post should see the broken wall");
            if (Repairs.missing(h.getLevel(), post, 31).containsKey(bricks))
                h.fail("the barrel by the wall should cover it: " + Repairs.missing(h.getLevel(), post, 31));
            stores.clearContent();
            if (Repairs.missing(h.getLevel(), post, 31).getOrDefault(bricks, 0) != 1)
                h.fail("with the barrel empty the panel should lack one brick: " + Repairs.missing(h.getLevel(), post, 31));
            h.succeed();
        } finally {
            DamageLedger.get(h.getLevel()).clear(gap);
        }
    }

    /**
     * #900: fire burning planks out in town puts them in the ledger. The GameTest server keeps fire off, so this turns
     * doFireTick on for its own run and back as it was after.
     */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void fireBurningPlanksOutIsRecorded(GameTestHelper h) {
        GameRules.BooleanValue fireTick = h.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean was = fireTick.get();
        Runnable restore = () -> fireTick.set(was, h.getLevel().getServer());
        fireTick.set(true, h.getLevel().getServer());
        h.runAfterDelay(590, restore);
        floor(h);
        town(h, "Cinderby");
        for (int x = 4; x <= 6; x++) {
            for (int z = 4; z <= 6; z++) {
                h.setBlock(x, 1, z, Blocks.OAK_PLANKS);
                h.setBlock(x, 2, z, Blocks.FIRE);
            }
        }
        DamageLedger ledger = DamageLedger.get(h.getLevel());
        h.succeedWhen(() -> {
            for (int x = 4; x <= 6; x++) {
                for (int z = 4; z <= 6; z++) {
                    var d = ledger.at(h.absolutePos(new BlockPos(x, 1, z)));
                    if (d.isPresent() && d.get().state().is(Blocks.OAK_PLANKS)) {
                        restore.run();
                        return;
                    }
                }
            }
            h.fail("a burnt-out plank should be in the ledger");
        });
    }
}
