package com.cybersicilian.exile_core.client.keys;

import com.cybersicilian.exile.rules.keys.IdPattern;
import com.cybersicilian.exile.rules.keys.KeyWorld;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** {@link KeyWorld} answered from the local player. With no player (title screen) nothing is held, worn or ridden. */
final class PlayerKeyWorld implements KeyWorld {
    private static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<String, TagKey<Item>> ITEM_TAGS = new HashMap<>();
    private static final Map<String, TagKey<EntityType<?>>> ENTITY_TAGS = new HashMap<>();
    /**
     * Each item's answer per pattern. Contextual keys test the held and worn items against every rule each tick, and
     * the answer depends only on the item (its id and tags), so it is worked out once per item and pattern instead of
     * building the id string and a regex matcher every time. Forgotten when tags or rules reload.
     */
    private static final Map<Item, Map<IdPattern, Boolean>> ITEM_MATCHES = new IdentityHashMap<>();

    private final Minecraft mc;
    private final Map<String, KeyMapping> byName;

    PlayerKeyWorld(Minecraft mc, Map<String, KeyMapping> byName) {
        this.mc = mc;
        this.byName = byName;
    }

    @Override
    public boolean holding(Hand hand, IdPattern items) {
        LocalPlayer p = mc.player;
        if (p == null) return false;
        return (hand != Hand.OFF && is(p.getMainHandItem(), items)) || (hand != Hand.MAIN && is(p.getOffhandItem(), items));
    }

    @Override
    public boolean wearing(Slot slot, IdPattern items) {
        LocalPlayer p = mc.player;
        if (p == null) return false;
        if (slot != Slot.ANY) return is(p.getItemBySlot(ARMOUR[slot.ordinal()]), items);
        for (EquipmentSlot s : ARMOUR) if (is(p.getItemBySlot(s), items)) return true;
        return false;
    }

    @Override
    public boolean riding(IdPattern vehicles) {
        Entity v = mc.player == null ? null : mc.player.getVehicle();
        if (v == null) return false;
        EntityType<?> type = v.getType();
        return vehicles.matches(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(),
                t -> type.is(ENTITY_TAGS.computeIfAbsent(t, n -> TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(n)))));
    }

    @Override
    public boolean airborne() {
        LocalPlayer p = mc.player;
        return p != null && !p.onGround() && !p.isInWater() && !p.onClimbable() && !p.isPassenger();
    }

    @Override
    public boolean falling() {
        return airborne() && mc.player.getDeltaMovement().y < -0.08;
    }

    @Override
    public boolean inScreen() {
        return mc.screen != null;
    }

    @Override
    public boolean held(String binding) {
        KeyMapping m = byName.get(binding);
        if (m == null || m.isUnbound()) return false;
        long window = mc.getWindow().getWindow();
        InputConstants.Key key = m.getKey();
        return key.getType() == InputConstants.Type.MOUSE
                ? GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS
                : InputConstants.isKeyDown(window, key.getValue());
    }

    /** Drops the remembered item answers (tags or rules changed). */
    static void forgetItems() {
        ITEM_MATCHES.clear();
    }

    private static boolean is(ItemStack stack, IdPattern items) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        Map<IdPattern, Boolean> known = ITEM_MATCHES.get(item);
        if (known == null) ITEM_MATCHES.put(item, known = new IdentityHashMap<>());
        Boolean answer = known.get(items);
        if (answer == null) {
            answer = items.matches(BuiltInRegistries.ITEM.getKey(item).toString(),
                    t -> stack.is(ITEM_TAGS.computeIfAbsent(t, n -> TagKey.create(Registries.ITEM, ResourceLocation.parse(n)))));
            known.put(items, answer);
        }
        return answer;
    }
}
