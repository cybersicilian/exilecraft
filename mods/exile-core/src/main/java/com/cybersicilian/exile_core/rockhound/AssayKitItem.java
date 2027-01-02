package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.api.OffhandUse;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * The assay kit (#983): use it on an ore face or a set-out specimen to assay that block, or in the air to assay the
 * stone held in the other hand. {@link Assay} does the test.
 */
public class AssayKitItem extends Item implements OffhandUse.Tool {
    @Override
    public String offhandNote() { return "exile_core.ledger.offhand.assay"; }

    public AssayKitItem(Properties props) { super(props); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        ItemStack sample = new ItemStack(level.getBlockState(ctx.getClickedPos()).getBlock().asItem());
        return Assay.test(level, ctx.getPlayer(), sample, ctx.getItemInHand(), ctx.getHand(), ctx.getClickLocation())
                ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack kit = player.getItemInHand(hand);
        ItemStack sample = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        return Assay.test(level, player, sample, kit, hand, player.getEyePosition().add(player.getLookAngle().scale(0.6)))
                ? InteractionResultHolder.sidedSuccess(kit, level.isClientSide) : InteractionResultHolder.pass(kit);
    }
}
