package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Farmer's Delight's pot used by hand through its own block use (#704, mixin/CookingPotHandUseMixin): an ingredient
 * lands in its inputs instead of a screen opening, an empty hand takes it back, and on the fire stirs it (#1097). Names
 * the pot by id only, so it passes (skips) without Farmer's Delight (run with {@code -PwithFarmersDelight}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CookingPotHandGameTest {
    private static final ResourceLocation POT = ResourceLocation.fromNamespaceAndPath("farmersdelight", "cooking_pot");
    private static final GameProfile COOK =
            new GameProfile(java.util.UUID.fromString("4a7e0000-0000-4000-8000-000000000704"), "pot_hand_test");

    private CookingPotHandGameTest() {}

    @GameTest(template = "empty")
    public static void potTakesAndGivesByHand(GameTestHelper helper) {
        Block pot = BuiltInRegistries.BLOCK.get(POT);
        if (pot == Blocks.AIR) {
            helper.succeed();
            return;
        }
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(3, 3, 3), () -> {
            BlockPos rel = new BlockPos(1, 2, 1), pos = helper.absolutePos(rel);
            helper.setBlock(rel, pot);
            ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), COOK);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 3));
            use(helper, pos, player);
            IItemHandler top = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
            if (top == null || !top.getStackInSlot(0).is(Items.CARROT) || player.getMainHandItem().getCount() != 2) {
                helper.fail("Using a carrot on the pot should lay one in its first input, not open a screen");
                return;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            use(helper, pos, player);
            if (!player.getMainHandItem().is(Items.CARROT) || !top.getStackInSlot(0).isEmpty()) {
                helper.fail("An empty hand should take the carrot back");
                return;
            }
            helper.succeed();
        });
    }

    /**
     * On the fire, an empty hand stirs the pot (#1097): the stir's sound plays at the pot, and the ingredient stays in
     * it and out of the hand.
     */
    @GameTest(template = "empty")
    public static void potStirsOnTheFire(GameTestHelper helper) {
        Block pot = BuiltInRegistries.BLOCK.get(POT);
        if (pot == Blocks.AIR) {
            helper.succeed();
            return;
        }
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(3, 3, 3), () -> {
            BlockPos rel = new BlockPos(1, 2, 1), pos = helper.absolutePos(rel);
            helper.setBlock(rel.below(), Blocks.CAMPFIRE);
            helper.setBlock(rel, pot);
            ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), COOK);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT));
            use(helper, pos, player);
            AtomicBoolean heard = new AtomicBoolean();
            Consumer<PlayLevelSoundEvent.AtPosition> ear = e -> heard.compareAndSet(false, e.getSound() != null
                    && e.getSound().value() == Cue.STIR && BlockPos.containing(e.getPosition()).equals(pos));
            NeoForge.EVENT_BUS.addListener(ear);
            try {
                use(helper, pos, player);
            } finally {
                NeoForge.EVENT_BUS.unregister(ear);
            }
            IItemHandler top = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
            if (!heard.get()) helper.fail("An empty hand on a pot over a campfire should play the stir");
            else if (!player.getMainHandItem().isEmpty() || top == null || top.getStackInSlot(0).getCount() != 1)
                helper.fail("Stirring should leave the carrot in the pot and the hand empty");
            else helper.succeed();
        });
    }

    /** The block's own use, as a click would run it. */
    private static void use(GameTestHelper helper, BlockPos pos, ServerPlayer player) {
        BlockState state = helper.getLevel().getBlockState(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        state.useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
    }
}
