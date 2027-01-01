package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.PlanSource;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * Salvage is assembly run backwards on any assembly bench (#2415, Ian's card 2026-12-06; the vanilla grindstone is
 * cut). Sneak-use a finished Tinkers piece on a bench top and it lies in an assembly on its own; the same hammer blows
 * that seat a tool knock it apart, and its parts come off the bench, each of its own material. Modifiers are lost,
 * and a broken piece loses its first part (the head, the part that broke). Trains Smithing, as assembly does. A piece
 * laid with anything else is no salvage: the plan matches the piece alone. It also trains Salvage, one level a part
 * that comes off (#1008).
 */
public final class Salvage implements PlanSource {
    public static final Salvage INSTANCE = new Salvage();
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileTinkers.MODID, "salvage");

    private Salvage() {}

    /** A single Tinkers piece built from parts: ammo and other stacking tools would come apart into more than went in. */
    static boolean salvageable(ItemStack stack) {
        if (stack.getItem() instanceof com.cybersicilian.exile_tinkers.vessel.VesselItem item) {
            var frame=item.frame(stack);
            if (!frame.valid() || !frame.build().parts().isEmpty()
                    || !com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.cards(stack).isEmpty()) return false;
        }
        return stack.getItem() instanceof IModifiable modifiable && stack.getMaxStackSize() == 1
                && !ToolPartsHook.parts(modifiable.getToolDefinition()).isEmpty();
    }

    /**
     * The parts a piece comes apart into: each part its definition lists, of the material at that index. A broken
     * piece loses its first part.
     */
    static List<ItemStack> parts(ItemStack stack) {
        if (!salvageable(stack)) return List.of();
        ToolStack tool = ToolStack.from(stack);
        List<IToolPart> parts = ToolPartsHook.parts(tool.getDefinition());
        MaterialNBT materials = tool.getMaterials();
        List<ItemStack> out = new ArrayList<>();
        for (int i = tool.isBroken() ? 1 : 0; i < Math.min(parts.size(), materials.size()); i++) {
            ItemStack part = parts.get(i).withMaterial(materials.get(i).getVariant());
            com.cybersicilian.exile_tinkers.forge.PartState.recover(stack, tool, i, part);
            out.add(part);
        }
        return out;
    }

    @Override
    public boolean starts(ItemStack stack) {
        return salvageable(stack);
    }

    @Override
    public boolean lays(ItemStack stack, List<ItemStack> laid) {
        return laid.isEmpty() && salvageable(stack);
    }

    @Override
    public List<Plan> plans(Level level, List<ItemStack> laid) {
        if (laid.size() != 1 || parts(laid.getFirst()).isEmpty()) return List.of();
        return List.of(new SalvagePlan(laid.getFirst().copy()));
    }

    /** One piece knocked apart: the first part is the output, the rest come off with it. */
    record SalvagePlan(ItemStack piece) implements Plan {
        @Override
        public ResourceLocation id() {
            return ID;
        }

        @Override
        public Item output() {
            return build().getItem();
        }

        @Override
        public List<ItemStack> ordered() {
            return List.of(piece);
        }

        /** The ghost over the bench: the first part it comes apart into. */
        @Override
        public ItemStack build() {
            List<ItemStack> parts = parts(piece);
            return parts.isEmpty() ? ItemStack.EMPTY : parts.getFirst();
        }

        @Override
        public ItemStack finish(ForgeQuality fit) {
            return build();
        }

        @Override
        public List<ItemStack> byproducts() {
            List<ItemStack> parts = parts(piece);
            return parts.size() <= 1 ? List.of() : parts.subList(1, parts.size());
        }

        /** Broken tools normally lose the first part. Intact tools already give everything back. */
        @Override
        public List<ItemStack> byproducts(net.minecraft.server.level.ServerPlayer maker) {
            List<ItemStack> extra = new ArrayList<>(byproducts());
            ToolStack tool = ToolStack.from(piece);
            if (!tool.isBroken()) return extra;
            double chance = ExileSkills.bonus(maker, "salvage.parts_salvage");
            if (chance > 0 && maker.getRandom().nextDouble() < chance) {
                var parts = ToolPartsHook.parts(tool.getDefinition());
                var materials = tool.getMaterials();
                if (!parts.isEmpty() && materials.size() > 0)
                    extra.add(com.cybersicilian.exile_tinkers.forge.PartState.recover(piece,tool,0,
                            parts.getFirst().withMaterial(materials.get(0).getVariant())));
            }
            return extra;
        }

        /** Salvage trains the Salvage skill as well as Smithing (#1008): act {@code exile_tinkers:salvage}. */
        @Override
        public java.util.Optional<ResourceLocation> act() {
            return java.util.Optional.of(ID);
        }
    }
}
