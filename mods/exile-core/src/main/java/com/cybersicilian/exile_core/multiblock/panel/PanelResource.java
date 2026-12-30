package com.cybersicilian.exile_core.multiblock.panel;

import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import java.util.Objects;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A snapshot of one public machine channel, never an ingredient prediction. A missing snapshot
 * means unknown. A present snapshot with amount zero is an observed empty vessel or slot.
 * Port indices refer to this panel's ordered, server-resolved port band. -1 identifies an
 * internal channel. Components stay with the stack, including temperature and item damage.
 */
public record PanelResource(String key, Kind kind, int port, int slot, int amount, int capacity,
                            ItemStack item, FluidStack fluid, @Nullable ResourceLocation energy) {
    public enum Kind { ITEM, FLUID, ENERGY }
    public static final int MAX=64, MAX_PORTS=MachinePanelCodec.MAX_PORTS;
    private static final Pattern ID=Pattern.compile("[a-z][a-z0-9_.-]{0,63}");

    public static boolean validKey(String key) { return key!=null && ID.matcher(key).matches(); }

    public PanelResource {
        Objects.requireNonNull(kind);
        if (!validKey(key) || amount<0 || capacity<0 || port< -1 || port>=MAX_PORTS
                || slot<0 || slot>65535 || (kind==Kind.ENERGY)!=(energy!=null)
                || (kind==Kind.ITEM && amount>0)==item.isEmpty()
                || (kind==Kind.FLUID && amount>0)==fluid.isEmpty())
            throw new IllegalArgumentException("Invalid machine resource "+key);
        // Some beds store more than an ItemStack can hold. Send one exemplar and the real quantity.
        item=item.copyWithCount(1);
        fluid=fluid.copyWithAmount(amount);
    }

    public static PanelResource item(String key,int port,int slot,ItemStack item,int count,int capacity) {
        return new PanelResource(key,Kind.ITEM,port,slot,count,capacity,item,FluidStack.EMPTY,null);
    }

    public static PanelResource tank(String key,int port,int tank,FluidStack fluid,int capacity) {
        return new PanelResource(key,Kind.FLUID,port,tank,fluid.getAmount(),capacity,ItemStack.EMPTY,fluid,null);
    }

    public static PanelResource energy(String key,int port,int slot,ResourceLocation type,int stored,int capacity) {
        return new PanelResource(key,Kind.ENERGY,port,slot,stored,capacity,ItemStack.EMPTY,FluidStack.EMPTY,type);
    }

    @Override public ItemStack item() { return item.copy(); }
    @Override public FluidStack fluid() { return fluid.copy(); }
    /** Do not attach a cached tank or slot to a different kind of replacement connection. */
    public boolean matches(MachinePanel.Link link) {
        return switch (link) {
            case POWER_IN, POWER_OUT, POWER -> kind==Kind.ENERGY;
            case FLUID, FLUID_IN, FLUID_OUT, WATER, TRITIUM, ACID -> kind==Kind.FLUID;
            case ITEM_IN, ITEM_OUT, ITEMS, SHELF, CHUTE -> kind==Kind.ITEM;
            case FUEL -> kind!=Kind.ENERGY;
            default -> true;
        };
    }

    public boolean empty() { return amount==0; }

    @Nullable public ResourceLocation id() {
        if (kind==Kind.ENERGY) return energy;
        if (empty()) return null;
        return kind==Kind.FLUID?BuiltInRegistries.FLUID.getKey(fluid.getFluid()):BuiltInRegistries.ITEM.getKey(item.getItem());
    }

    /** Emptying a known tank is a real last transfer. Replacing one medium with another is not. */
    public boolean sameChannel(PanelResource next) {
        if (kind!=next.kind || port!=next.port || slot!=next.slot || capacity!=next.capacity
                || !key.equals(next.key) || !Objects.equals(energy,next.energy)) return false;
        return empty() || next.empty() || switch(kind) {
            case ITEM -> ItemStack.isSameItemSameComponents(item,next.item);
            case FLUID -> FluidStack.isSameFluidSameComponents(fluid,next.fluid);
            case ENERGY -> true;
        };
    }

    /** Preserve the component-specific display name when present. An unbound fluid type or
     * unavailable client extension must not prevent a player from reading or stopping a machine. */
    public static Component fluidName(FluidStack stack) {
        if (stack.isEmpty()) return Component.translatable("exile_core.machine.empty");
        var custom=stack.get(DataComponents.CUSTOM_NAME);
        if (custom!=null) return custom;
        try {
            var name=stack.getHoverName();
            if (name!=null && !name.getString().isBlank()) return name;
        } catch (RuntimeException | LinkageError missing) {
            // Registry IDs are still useful during resource reload and for partial installations.
        }
        var id=BuiltInRegistries.FLUID.getKey(stack.getFluid());
        return id!=null?Component.literal(id.toString())
                :Component.translatableWithFallback("exile_core.machine.medium.unknown","Contents Unknown");
    }
}
