package com.cybersicilian.exile_legends.emporium;

import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** A defect goes with the object, including through a gift or resale. Never modifies a unique artefact. */
enum BoulSnags {
    LEAD("Lead Lining", "Slows you while held or worn."),
    HUNGRY("Peckish", "Makes you hungry while held or worn."),
    RATTLE("Bell Inside", "Makes you glow through walls while held or worn."),
    DULL("Butterfingers", "Slows mining while held or worn."),
    FRAIL("Borrowed Muscle", "Weakens melee attacks while held or worn.");

    final String name, effect;
    private static final String KEY = "exile_boul_snag";
    BoulSnags(String name, String effect) { this.name = name; this.effect = effect; }

    static void stamp(ItemStack stack, Random random) {
        if (random.nextInt(5) >= 3) return;
        var snag = values()[random.nextInt(values().length)];
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(KEY, snag.name()));
        var lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        stack.set(DataComponents.LORE, lore.withLineAdded(Component.literal(snag.description()).withStyle(ChatFormatting.RED)));
    }

    String description() { return name + " – " + effect; }

    static BoulSnags read(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(KEY)) return null;
        String id = data.copyTag().getString(KEY);
        for (var snag : values()) if (snag.name().equals(id)) return snag;
        return null;
    }

    static void tick(ServerPlayer player) {
        if (player.tickCount % 20 != 0 || player.isSpectator()) return;
        for (var stack : player.getAllSlots()) {
            var snag = read(stack);
            if (snag == null) continue;
            player.addEffect(new MobEffectInstance(switch (snag) {
                case LEAD -> MobEffects.MOVEMENT_SLOWDOWN;
                case HUNGRY -> MobEffects.HUNGER;
                case RATTLE -> MobEffects.GLOWING;
                case DULL -> MobEffects.DIG_SLOWDOWN;
                case FRAIL -> MobEffects.WEAKNESS;
            }, 32, 0, false, false, true));
        }
    }
}
