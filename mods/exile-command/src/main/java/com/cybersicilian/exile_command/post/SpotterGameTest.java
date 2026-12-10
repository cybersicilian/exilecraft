package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CoreTurrets;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The spotter's glass (#2983) on a command post: it fits once, the post gives it back when broken, and a call with no
 * fire control in range shells nothing. Fire control laying a real cannon on the spot needs Create Big Cannons, which
 * the dev run lacks; Core's TurretGameTest shows a fire control with no mount refuses the call.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class SpotterGameTest {
    private SpotterGameTest() {
    }

    private static ItemInteractionResult use(GameTestHelper h, BlockPos at, Player p, ItemStack held) {
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        BlockPos abs = h.absolutePos(at);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        return h.getLevel().getBlockState(abs).useItemOn(held, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
    }

    @GameTest(template = "field")
    public static void theGlassFitsAPostOnceAndComesBackWhenItIsBroken(GameTestHelper h) {
        BlockPos post = new BlockPos(6, 1, 6);
        h.setBlock(post, CommandRegistries.COMMAND_POST.get());
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack glass = new ItemStack(CommandRegistries.SPOTTERS_GLASS.get());
        use(h, post, p, glass);
        if (!CommandPostBlock.spotter(h.getLevel(), h.absolutePos(post))) h.fail("the glass should fit the post");
        if (!glass.isEmpty()) h.fail("fitting the glass should take it from the hand");
        ItemStack second = new ItemStack(CommandRegistries.SPOTTERS_GLASS.get());
        if (use(h, post, p, second) != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION || second.isEmpty()) {
            h.fail("a post with a glass should not take a second");
        }
        if (CoreTurrets.shell(h.getLevel(), Vec3.atCenterOf(h.absolutePos(post.offset(0, 0, 4)))) != 0) {
            h.fail("a call with no fire control in range should shell nothing");
        }
        BlockState fitted = h.getLevel().getBlockState(h.absolutePos(post));
        List<ItemStack> drops = Block.getDrops(fitted, h.getLevel(), h.absolutePos(post), null);
        if (drops.stream().noneMatch(s -> s.is(CommandRegistries.SPOTTERS_GLASS.get()))) h.fail("a broken post should give its glass back: " + drops);
        h.succeed();
    }
}
