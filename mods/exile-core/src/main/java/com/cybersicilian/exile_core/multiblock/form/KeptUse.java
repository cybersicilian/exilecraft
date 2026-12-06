package com.cybersicilian.exile_core.multiblock.form;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A formed machine's part passing a use on to a kept cell ({@link com.cybersicilian.exile.rules.multiblock.form.FormSpec}
 * "keep"), exactly as if the player had used that block: a formed kiln's firebox feeds its hatch, a bloomery's bellows
 * ring pumps its hearth. The kept block does the work, so the verbs, results and XP are its own.
 */
public final class KeptUse {
    private KeptUse() {}

    /** The world position of the first kept cell named {@code part}. */
    public static Optional<BlockPos> pos(FormedMachine machine, String part) {
        return machine.layout().kept().stream().filter(c -> c.part().equals(part)).findFirst().map(machine::worldPos);
    }

    /** Uses {@code stack} on the kept part's block (its {@code useItemOn}). */
    public static ItemInteractionResult item(FormedMachine machine, String part, Player player, InteractionHand hand,
                                             ItemStack stack, BlockHitResult hit) {
        Optional<BlockPos> at = pos(machine, part);
        if (at.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Level level = machine.level();
        return level.getBlockState(at.get()).useItemOn(stack, level, player, hand, hit.withPosition(at.get()));
    }

    /** An empty-hand use of the kept part's block (its {@code useWithoutItem}). */
    public static ItemInteractionResult hand(FormedMachine machine, String part, Player player, BlockHitResult hit) {
        Optional<BlockPos> at = pos(machine, part);
        if (at.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Level level = machine.level();
        InteractionResult r = level.getBlockState(at.get()).useWithoutItem(level, player, hit.withPosition(at.get()));
        if (r == InteractionResult.SUCCESS) return ItemInteractionResult.SUCCESS;
        return r.consumesAction() ? ItemInteractionResult.CONSUME : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }
}
