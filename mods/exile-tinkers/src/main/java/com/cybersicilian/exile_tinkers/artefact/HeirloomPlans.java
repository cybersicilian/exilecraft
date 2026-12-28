package com.cybersicilian.exile_tinkers.artefact;

import com.cybersicilian.exile.rules.artifact.ArtRecipe.Wear;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.artefact.HeirloomData;
import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.PlanSource;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/** The donor is consumed at lock. Use the player's actual tool so its progression, parts and modifiers survive. */
public final class HeirloomPlans implements PlanSource {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "inherit");

    private static final String WEAR = "exile_heirloom_wear";

    /** A found item's recipe records its whole life. Older transfers only kept one remembered deed. */
    public static Wear wear(ItemStack stack) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains(WEAR, Tag.TAG_STRING)) {
            for (Wear state : Wear.values()) if (state.name().equals(tag.getString(WEAR))) return state;
        }
        var art = tag.getList("exile_artifact_art", Tag.TAG_STRING);
        for (int i = 0; i < art.size(); i++) {
            String part = art.getString(i);
            if (part.endsWith("/wear/battered")) return Wear.BATTERED;
            if (part.endsWith("/wear/tarnished")) return Wear.TARNISHED;
            if (part.endsWith("/wear/worn")) return Wear.WORN;
        }
        if (!art.isEmpty()) return Wear.FINE;
        return HeirloomData.read(stack).flatMap(roll -> roll.memory()).map(deed -> switch (deed) {
            case WAR, PLUNDERED -> Wear.BATTERED;
            case LOST -> Wear.TARNISHED;
            default -> Wear.WORN;
        }).orElse(Wear.FINE);
    }

    @Override public boolean starts(ItemStack stack) {
        return donor(stack);
    }

    // Consuming a genuine one-of-a-kind piece here would strand its server claim forever.
    private static boolean donor(ItemStack stack) {
        return HeirloomData.read(stack).isPresent() && Artefacts.mark(stack).isEmpty();
    }

    private static boolean host(ItemStack stack) {
        return Artefacts.mark(stack).map(mark -> !mark.pending()).orElse(stack.getItem() instanceof IModifiable);
    }

    public static boolean accepts(ItemStack target, List<ItemStack> laid) {
        return laid.size() == 1 && host(target)
                && !target.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(HeirloomData.ID)
                && donor(laid.getFirst())
                && lore(target).size() + story(laid.getFirst()).size() < 256;
    }

    private static List<Component> lore(ItemStack stack) {
        return stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
    }

    private static List<Component> story(ItemStack donor) {
        var lines = lore(donor);
        var tag = donor.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        // Only pass down the recorded history. A previous host's traits and extra lore belong to that host.
        int count = tag.contains(HeirloomData.HISTORY) ? tag.getInt(HeirloomData.HISTORY) : lines.size();
        return lines.subList(lines.size() - Math.clamp(count, 0, lines.size()), lines.size());
    }

    @Override public boolean lays(ItemStack stack, List<ItemStack> laid) {
        return laid.isEmpty() ? starts(stack) : accepts(stack, laid);
    }

    @Override public List<Plan> plans(Level level, List<ItemStack> laid) {
        if (laid.size() != 2 || !accepts(laid.getLast(), laid.subList(0, 1))) return List.of();
        return List.of(new Inherit(laid.getFirst(), laid.getLast()));
    }

    private record Inherit(ItemStack donor, ItemStack target) implements Plan {
        @Override public ResourceLocation id() { return ID; }
        @Override public Item output() { return target.getItem(); }
        @Override public List<ItemStack> ordered() { return List.of(target); }
        @Override public ItemStack finish(ForgeQuality fit) { return build(); }

        @Override public ItemStack build() {
            var roll = HeirloomData.read(donor).orElseThrow();
            int id = donor.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(HeirloomData.ID);
            ItemStack result = target.copyWithCount(1);
            CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> {
                tag.putInt(HeirloomData.ID, id);
                tag.putString(HeirloomData.FORM, roll.power().form.name());
                tag.putString(HeirloomData.POWER, roll.encode());
                tag.putString(WEAR, wear(donor).name());
                tag.putInt(HeirloomData.HISTORY, story(donor).size());
            });
            boolean keepName = target.has(DataComponents.CUSTOM_NAME) || Artefacts.mark(target).isPresent();
            if (!keepName) result.set(DataComponents.CUSTOM_NAME, donor.getHoverName());
            var lines = new ArrayList<>(lore(target));
            if (keepName) lines.add(donor.getHoverName());
            lines.addAll(story(donor));
            result.set(DataComponents.LORE, new ItemLore(lines));
            return result;
        }
    }
}
