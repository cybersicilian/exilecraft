package com.cybersicilian.exile_tinkers.act0;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.api.FieldAssembly;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** The same knapping, whittling, binding recipes and bench plans used by hand. No bare tool shells or metal grants. */
@EventBusSubscriber(modid = ExileTinkers.MODID)
public final class FieldTools {
    private FieldTools() {}

    private static ItemStack cut(String pattern, Item stock) {
        var p = KnapTable.pattern(ExileTinkers.id(pattern));
        var held = new ItemStack(stock);
        var row = KnapTable.stoneFor(held).orElse(null);
        if (p == null || row == null || !row.knappable()) return ItemStack.EMPTY;
        var material = KnapTable.materialOf(row, held);
        if (material.isEmpty() || !p.accepts(material, row.medium())) return ItemStack.EMPTY;
        return TinkersParts.part(p.result(), material);
    }

    @SubscribeEvent
    public static void quote(FieldAssembly request) {
        var key = BuiltInRegistries.ITEM.getKey(request.target);
        if (!key.getNamespace().equals("tconstruct")) return;
        boolean wooden = request.blank == Items.STICK || new ItemStack(request.blank).is(net.minecraft.tags.ItemTags.PLANKS);
        String pattern = switch (key.getPath()) {
            case "small_blade" -> "knife_blade";
            case "hand_axe" -> wooden ? "carved_small_axe_head" : "axe_head";
            case "pickaxe" -> wooden ? "carved_pick_head" : "pick_head";
            case "kama" -> wooden ? "carved_small_blade" : "knife_blade";
            default -> "";
        };
        if (pattern.isEmpty()) return;
        var head = cut(pattern, request.blank);
        if (head.isEmpty()) return;
        if (head.is(request.target)) {
            request.offer(head);
            return;
        }
        var handle = cut("tool_handle", Items.STICK);
        if (handle.isEmpty()) return;
        var tie = request.binding == null ? Act0.CORDAGE.get() : request.binding;
        if (tie != Act0.CORDAGE.get() && tie != Act0.BARK_STRIP.get()) return;
        var input = CraftingInput.of(1, 2, List.of(new ItemStack(tie), new ItemStack(tie)));
        var level = request.level;
        for (var recipe : level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level)) {
            var binding = recipe.value().assemble(input, level.registryAccess());
            if (!BuiltInRegistries.ITEM.getKey(binding.getItem()).equals(ResourceLocation.parse("tconstruct:tool_binding"))) continue;
            for (var plan : ToolPlans.TINKERS.plans(level, List.of(head, handle, binding))) {
                if (plan.output() != request.target) continue;
                request.offer(plan.finish(ForgeQuality.PLAIN));
                return;
            }
        }
    }
}
