package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.wiring.WireColour;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;

/**
 * One colour of energy wire, or of signal wire (#3382). Used on a wire tile of its own kind that lacks its colour (or
 * on a block face with such a tile in front) it joins that tile; otherwise it places a new tile, as a block item does.
 * The four energy wires place one block and the four signal wires another, so the two kinds never share a tile.
 */
public final class WireItem extends BlockItem {
    public final WireColour colour;
    /** A signal wire rather than an energy wire. */
    public final boolean signal;

    public WireItem(WireColour colour, Properties props) {
        this(colour, false, props);
    }

    public WireItem(WireColour colour, boolean signal, Properties props) {
        super(signal ? Wiring.SIGNAL_BUNDLE.get() : Wiring.BUNDLE.get(), props);
        this.colour = colour;
        this.signal = signal;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos clicked = ctx.getClickedPos();
        if (join(ctx, clicked)) return InteractionResult.sidedSuccess(level.isClientSide);
        if (!(level.getBlockEntity(clicked) instanceof WireBundleBlockEntity)
                && join(ctx, clicked.relative(ctx.getClickedFace()))) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useOn(ctx);
    }

    private boolean join(UseOnContext ctx, BlockPos pos) {
        if (!(ctx.getLevel().getBlockEntity(pos) instanceof WireBundleBlockEntity be) || be.isSignal() != signal || be.has(colour)) return false;
        if (ctx.getPlayer() != null && !ctx.getPlayer().mayUseItemAt(pos, ctx.getClickedFace(), ctx.getItemInHand())) return false;
        if (!ctx.getLevel().isClientSide) {
            be.add(colour);
            be.pluck();
            if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
            SoundType s = SoundType.COPPER;
            ctx.getLevel().playSound(null, pos, s.getPlaceSound(), SoundSource.BLOCKS, s.getVolume(), s.getPitch());
        }
        return true;
    }

    @Override
    public String getDescriptionId() { return getOrCreateDescriptionId(); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (signal) {
            tooltip.add(Component.translatable("tooltip.exile_core.signal_wire.carries").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.exile_core.energy_wire.rate", EnergyUnits.watts(Wiring.RATE))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.exile_core.energy_wire.colour").withStyle(ChatFormatting.DARK_GRAY));
    }
}
