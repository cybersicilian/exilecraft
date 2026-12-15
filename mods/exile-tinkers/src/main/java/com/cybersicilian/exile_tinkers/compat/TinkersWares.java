package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_core.gear.Wares;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.IMaterialRegistry;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Made Tinkers tools ({@link Wares}): a tool handed over by a shopkeeper or forged into a relic is built from
 * everyday materials, iron where it bites or guards (heads, plating) and wood elsewhere, falling back through
 * string and leather to whatever the slot takes; a tool part is made of the first of them it takes. A tool whose
 * slots none of these fit is left to the plain stack.
 */
public final class TinkersWares {
    private static final List<String> HARD = List.of("tconstruct:iron", "tconstruct:wood", "tconstruct:string",
            "tconstruct:leather", "exile_tinkers:starglass", "exile_tinkers:shardglass");
    private static final List<String> SOFT = List.of("tconstruct:wood", "tconstruct:string", "tconstruct:leather",
            "tconstruct:iron", "exile_tinkers:starglass", "exile_tinkers:shardglass");

    private TinkersWares() {}

    public static void register() {
        Wares.register(new Wares.Maker() {
            @Override
            public Optional<ItemStack> make(Item item, int count) { return TinkersWares.make(item, count, List.of()); }

            @Override
            public Optional<ItemStack> make(Item item, int count, List<String> prefer) { return TinkersWares.make(item, count, prefer); }
        });
    }

    /** {@code prefer} goes before the everyday materials, where a tool bites or guards and in a part. */
    static Optional<ItemStack> make(Item item, int count, List<String> prefer) {
        List<String> hard = new ArrayList<>(prefer);
        hard.addAll(HARD);
        if (item instanceof IMaterialItem part) return part(part, count, hard);
        if (!(item instanceof IModifiable tool)) return Optional.empty();
        List<MaterialStatsId> slots = ToolMaterialHook.stats(tool.getToolDefinition());
        if (slots.isEmpty()) return Optional.empty();
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        List<MaterialVariant> materials = new ArrayList<>(slots.size());
        for (MaterialStatsId slot : slots) {
            String path = slot.getPath();
            List<String> order = path.contains("head") || path.contains("plating") || path.contains("limb") || path.contains("crystal")
                    ? hard : SOFT;
            Optional<MaterialVariantId> fit = order.stream().map(MaterialVariantId::parse)
                    .filter(m -> registry.getMaterialStats(m.getId(), slot).isPresent()).findFirst();
            if (fit.isEmpty()) return Optional.empty();
            materials.add(MaterialVariant.of(fit.get()));
        }
        ItemStack made = ToolBuildHandler.buildItemFromMaterials(tool, new MaterialNBT(materials));
        made.setCount(Math.min(count, made.getMaxStackSize()));
        return Optional.of(made);
    }

    /** A tool part (a pick head, a handle) of the first of {@code hard} it takes. */
    private static Optional<ItemStack> part(IMaterialItem part, int count, List<String> hard) {
        return hard.stream().map(MaterialVariantId::parse).filter(m -> part.canUseMaterial(m.getId())).findFirst()
                .map(m -> part.withMaterial(m).copyWithCount(count));
    }
}
