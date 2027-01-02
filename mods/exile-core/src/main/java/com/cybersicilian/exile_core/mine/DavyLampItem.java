package com.cybersicilian.exile_core.mine;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile.rules.world.MineAir.Flame;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * The Davy lamp (#321): a flame behind iron gauze, so it is no naked flame and never sets firedamp off. Held in either
 * hand while you dig, its flame shows the air at the face: tall and blue in firedamp, sunk low in blackdamp, steady in
 * good air ({@link MineGas#lamp}). The flame is set on the stack when a block is mined and drawn by the model's
 * {@link #FLAME_PROPERTY} overrides.
 */
public final class DavyLampItem extends Item implements OffhandUse.Tool {
    @Override
    public String offhandNote() { return "exile_core.ledger.offhand.lamp"; }

    /** The item property the model overrides read: the flame's ordinal (0 steady, 1 blue, 2 low). */
    public static final ResourceLocation FLAME_PROPERTY = DeepMine.id("flame");

    public DavyLampItem(Properties properties) {
        super(properties);
    }

    public static Flame flame(ItemStack stack) {
        Integer f = stack.get(DeepMine.FLAME.get());
        Flame[] all = Flame.values();
        return f == null || f < 0 || f >= all.length ? Flame.STEADY : all[f];
    }

    /** Sets the flame; returns true when it changed. */
    static boolean setFlame(ItemStack stack, Flame flame) {
        if (flame(stack) == flame) return false;
        if (flame == Flame.STEADY) stack.remove(DeepMine.FLAME.get());
        else stack.set(DeepMine.FLAME.get(), flame.ordinal());
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_core.davy_lamp.desc").withStyle(ChatFormatting.GRAY));
    }
}
