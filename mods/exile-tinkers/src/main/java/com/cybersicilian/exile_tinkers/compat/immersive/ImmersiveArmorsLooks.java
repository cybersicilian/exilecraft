package com.cybersicilian.exile_tinkers.compat.immersive;

import com.mojang.blaze3d.vertex.PoseStack;
import immersive_armors.item.ExtendedArmorItem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Immersive Armors' sets as looks (client only; loaded only when the mod is). Look {@code immersive_armors:<set>} on a
 * piece worn in {@code slot} draws the set's own pieces for that slot (its layered shells, capes, gears, the
 * prismarine fins), exactly as the mod draws its armor, through a stand-in stack of {@code <set>_<slot item>}: the
 * mod's pieces read the set, its textures and its default dye from that item. The worn piece lends the stand-in its
 * enchantment glint; everything else (stats, modifiers, durability) stays the Tinkers build's.
 */
public final class ImmersiveArmorsLooks {
    private static final Map<Item, ItemStack> PLAIN = new HashMap<>();
    private static final Map<Item, ItemStack> GLINTING = new HashMap<>();
    /** Each look's piece per armour slot ({@code <set>_<slot item>}), looked up once instead of every frame (#1880). */
    private static final Map<ResourceLocation, Item[]> PIECES = new HashMap<>();

    private ImmersiveArmorsLooks() {
    }

    public static boolean draw(ResourceLocation look, ItemStack worn, LivingEntity entity, EquipmentSlot slot,
                               PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<LivingEntity> body,
                               float partialTick) {
        Item item = PIECES.computeIfAbsent(look, l -> new Item[4])[slot.getIndex()];
        if (item == null) {
            item = BuiltInRegistries.ITEM.get(look.withPath(look.getPath() + "_" + suffix(slot)));
            PIECES.get(look)[slot.getIndex()] = item;
        }
        if (!(item instanceof ExtendedArmorItem armor) || armor.getEquipmentSlot() != slot) {
            return false;
        }
        if (hiddenHelmet(entity, slot)) {
            return true;
        }
        ItemStack standIn = (worn.hasFoil() ? GLINTING : PLAIN).computeIfAbsent(item, i -> standIn(i, worn.hasFoil()));
        armor.getExtendedMaterial().getPieces(slot)
                .forEach(piece -> piece.render(pose, buffers, light, entity, standIn, partialTick, slot, body));
        return true;
    }

    private static ItemStack standIn(Item item, boolean glint) {
        ItemStack stack = new ItemStack(item);
        if (glint) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        return stack;
    }

    private static String suffix(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> "helmet";
            case CHEST -> "chestplate";
            case LEGS -> "leggings";
            default -> "boots";
        };
    }

    /** The mod hides its helmet pieces from your own first-person camera; so does the look. */
    private static boolean hiddenHelmet(LivingEntity entity, EquipmentSlot slot) {
        Minecraft client = Minecraft.getInstance();
        return slot == EquipmentSlot.HEAD && client.screen == null && entity == client.getCameraEntity()
                && client.options.getCameraType().isFirstPerson();
    }
}
