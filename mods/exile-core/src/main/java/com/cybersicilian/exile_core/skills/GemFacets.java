package com.cybersicilian.exile_core.skills;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** A facet is part of the stone. Only the bonus from wearing both halves depends on the wearer. */
final class GemFacets {
    static final String ORIGIN = "exile_parent_stone";
    private static final String[] LABELS = {"+1 health", "+2% movement speed", "+4% attack speed", "+1 luck"};
    private static final ResourceLocation[] IDS = {
        id("vitality"), id("swiftness"), id("focus"), id("luck")
    };
    private GemFacets() {}

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "gem/" + name);
    }

    static int index(ItemStack stone) {
        String facet = PerkAction.tag(stone).getString(GemcuttingPerks.FACET_KEY);
        return switch (facet) {
            case "vitality" -> 0;
            case "swiftness" -> 1;
            case "focus" -> 2;
            case "luck" -> 3;
            default -> -1;
        };
    }

    static String description(ItemStack stone) {
        int i = index(stone);
        return i < 0 ? "" : " · " + LABELS[i];
    }

    static void count(int[] totals, int facet, boolean pair) {
        if (facet >= 0) totals[facet]++;
        if (pair) totals[(facet + 1) % totals.length]++;
    }

    static void apply(ServerPlayer p, List<ItemStack> gems) {
        var origins = new HashMap<UUID, Integer>();
        if (ExileSkills.has(p, GemcuttingPerks.MATCHED_SET)) {
            for (ItemStack gem : gems) {
                var data = PerkAction.tag(gem);
                if (data.hasUUID(ORIGIN)) origins.merge(data.getUUID(ORIGIN), 1, Integer::sum);
            }
        }
        int[] totals = new int[4];
        for (ItemStack gem : gems) {
            var data = PerkAction.tag(gem);
            boolean pair = data.hasUUID(ORIGIN) && origins.getOrDefault(data.getUUID(ORIGIN), 0) > 1;
            count(totals, index(gem), pair);
        }
        adjust(p, 0, Attributes.MAX_HEALTH, totals[0], false);
        adjust(p, 1, Attributes.MOVEMENT_SPEED, totals[1] * 0.02, true);
        adjust(p, 2, Attributes.ATTACK_SPEED, totals[2] * 0.04, true);
        adjust(p, 3, Attributes.LUCK, totals[3], false);
    }

    private static void adjust(ServerPlayer p, int slot, Holder<Attribute> key, double value, boolean relative) {
        var attr = p.getAttribute(key);
        if (attr == null) return;
        var id = IDS[slot];
        var old = attr.getModifier(id);
        if (old != null && old.amount() == value) return;
        if (old != null) attr.removeModifier(id);
        if (value != 0) attr.addTransientModifier(new AttributeModifier(id, value, relative
                ? AttributeModifier.Operation.ADD_MULTIPLIED_BASE : AttributeModifier.Operation.ADD_VALUE));
        if (slot == 0 && p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }
}
