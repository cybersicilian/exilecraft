package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile_core.stock.Machining;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

/** A fixed bill of metal. Eligibility is narrower than a tool head and applies equally
 * to the anvil wheel, automatic dies, recipe display and the actual Tinkers pour. */
final class WorkshopBlank extends ToolPartItem implements Machining.Blank {
    private final Map<String, Cut> cuts;

    WorkshopBlank(Map<String, Cut> cuts) {
        super(new Item.Properties(), HeadMaterialStats.ID);
        this.cuts = Map.copyOf(cuts);
    }

    @Override
    public boolean canUseMaterial(MaterialId material) {
        return cuts.containsKey(material.toString()) && super.canUseMaterial(material);
    }

    @Override
    public ItemStack finish(ItemStack input) {
        Forged stamp = input.get(Forge.FORGED.get());
        if (stamp == null || input.has(Forge.WORK.get())) return ItemStack.EMPTY;
        var metal = ForgeTable.metal(stamp.metal()).orElse(null);
        var material = IMaterialItem.getMaterialFromStack(input).getId();
        if (metal == null || !metal.material().equals(material.toString()) || !canUseMaterial(material)
                || metal.treatment() == ForgeTable.Treatment.QUENCH
                && stamp.temper().orElse(Temper.SOFT) == Temper.SOFT) return ItemStack.EMPTY;
        return cuts.get(metal.material()).stack();
    }

    record Cut(String output, int count) {
        ItemStack stack() {
            return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(output))
                    .map(item -> new ItemStack(item, count)).orElse(ItemStack.EMPTY);
        }
    }

    /** Cast-only metals have no forge stamp and no material stats. Keep their identities separate. */
    static final class CastOnly extends Item implements Machining.Blank {
        private final Cut cut;

        CastOnly(Cut cut) {
            super(new Item.Properties());
            this.cut = cut;
        }

        @Override
        public ItemStack finish(ItemStack input) {
            return cut.stack();
        }
    }
}
