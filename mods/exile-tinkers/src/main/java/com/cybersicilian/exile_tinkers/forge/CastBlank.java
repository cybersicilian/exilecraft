package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.forging.MeltFlaws;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * The smeltery casts a rough blank, not a finished part (#301; Materials tab, Smithing: "Cast a blank, Act 1"). A
 * part cast in a forging metal (a {@code metals/} row) on the part wheel (a {@code parts/} row) comes off the casting
 * table as that metal's ingots already under way: a {@link Work} with the part set by the cast, a head start
 * ({@link DrawGrid.Work#cast}) and the name "Steel Pick Head Blank". It is the same stack the anvil makes of a piece
 * lifted part-way, so the forge takes it as it is: lay it on an anvil, heat it, draw out the rest. The cast's metal
 * all comes back: the blank carries the ingots the cast took, and the anvil returns those the part does not use.
 * Metals with no row (cast iron) and parts not on the wheel (repair kits) still cast finished.
 */
public final class CastBlank {
    /** Molten metal in one ingot, Tinkers' {@code FluidValues.INGOT}. */
    static final int INGOT_MB = 90;

    private CastBlank() {
    }

    /** {@code cast} as a blank from a clean melt. */
    public static ItemStack of(ItemStack cast, int fluidMb) {
        return of(cast, fluidMb, MeltFlaws.WASHED);
    }

    /**
     * {@code cast} as a blank, when its part and metal are forged; else {@code cast} unchanged. An impure melt
     * ({@code purity} below {@link MeltFlaws#CLEAN}, #304) leaves slag in the blank, laid the same way every time for
     * the same part and metal, and the blank's fewest blows rise by one per flaw so working them out costs no grade.
     * Purity lives on the melt only (Ian, 2026-12-11): the ingots the anvil gives back are plain.
     */
    public static ItemStack of(ItemStack cast, int fluidMb, double purity) {
        if (!(cast.getItem() instanceof IMaterialItem)) {
            return cast;
        }
        MaterialVariantId variant = IMaterialItem.getMaterialFromStack(cast);
        String material = variant.getId().toString();
        Optional<ForgeTable.Metal> metal = ForgeTable.metals().stream()
                .filter(m -> m.material().equals(material)).findFirst();
        Optional<ForgeTable.Part> part = metal.flatMap(m -> ForgeTable.plainPartsFor(m).stream()
                .filter(p -> p.result() == cast.getItem()).findFirst());
        if (part.isEmpty()) {
            return cast;
        }
        Optional<Item> ingot = BuiltInRegistries.ITEM.getTag(metal.get().tag())
                .flatMap(set -> set.stream().findFirst()).map(h -> h.value());
        if (ingot.isEmpty()) {
            return cast;
        }
        ForgeTable.Part p = part.get();
        // Reject underpayment or a fractional ingot. Never round a short pour up into stock.
        if (fluidMb % INGOT_MB != 0 || fluidMb / INGOT_MB < p.ingots()) return ItemStack.EMPTY;
        int ingots = fluidMb / INGOT_MB;
        ItemStack blank = new ItemStack(ingot.get(), ingots);
        DrawGrid.Work draw = DrawGrid.Work.cast(p.pattern(), p.rootX(), p.rootY());
        MeltFlaws flaws = MeltFlaws.lay(draw, purity, (p.id() + "|" + material).hashCode());
        blank.set(Forge.WORK.get(), new Work(p.id(), BuiltInRegistries.ITEM.getKey(p.result()), material,
                flaws.price(draw), true, Optional.empty(), flaws.slag()));
        blank.set(DataComponents.ITEM_NAME, Component.translatable("exile_tinkers.forging.blank", cast.getHoverName()));
        return blank;
    }

    /**
     * The ingots left over once a part is off the anvil: plain ingots that stack again, keeping only their heat (a
     * blank's work and name gone; the name is reset by making the stack afresh, since every item has a default one).
     */
    static ItemStack rest(ItemStack piece, int count) {
        if (count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack rest = new ItemStack(piece.getItem(), count);
        Heat heat = piece.get(Forge.HEAT.get());
        if (heat != null) {
            rest.set(Forge.HEAT.get(), heat);
        }
        return rest;
    }
}
