package com.cybersicilian.exile_core.gadget;

import com.cybersicilian.exile.rules.gadget.Jetpacks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A jetpack ({@link Jetpacks}): worn on the back; its bar is its fuel. */
public final class JetpackItem extends Item {
    private static final int BAR = 0xE0863A; // ember orange: fuel, apart from charge's amber and wear's green
    private final Jetpacks.Pack pack;

    public JetpackItem(Jetpacks.Pack pack, Properties props) {
        super(props);
        this.pack = pack;
    }

    public Jetpacks.Pack pack() { return pack; }

    public static int fuel(ItemStack stack) { return stack.getOrDefault(Gadgets.FUEL.get(), 0); }

    public static void setFuel(ItemStack stack, int fuel) { stack.set(Gadgets.FUEL.get(), Math.max(0, fuel)); }

    @Override
    public boolean isBarVisible(ItemStack stack) { return true; }

    @Override
    public int getBarWidth(ItemStack stack) { return Jetpacks.bar(pack, fuel(stack), 13); }

    @Override
    public int getBarColor(ItemStack stack) { return BAR; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(getDescriptionId() + ".fuel", fuel(stack), pack.tank()).withStyle(ChatFormatting.GRAY));
    }
}
