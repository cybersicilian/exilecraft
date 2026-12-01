package net.saksolm.monsterexpansion.event;

import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.UUID;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.item.ModItems;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class IgnathosSetBonusEvents {
   private static final UUID BLOCK_REACH_UUID = UUID.fromString("d4e7a2f1-6c3b-4a89-b5d2-1f8e9c0a7b3d");
   private static final UUID ENTITY_REACH_UUID = UUID.fromString("d4e7a2f1-6c3b-4a89-b5d2-1f8e9c0a7b3e");
   private static final double SWEET_ZONE_MIN = 3.5;
   private static final double SWEET_ZONE_MAX = 5.0;
   private static final float PHYSICAL_BONUS = 0.3F;
   private static final float ELEMENTAL_BONUS = 0.5F;

   @SubscribeEvent
   public static void onMonsterPreDamage(MonsterPreDamageEvent event) {
      if (event.getAttacker() instanceof Player player) {
         if (isFullSetWorn(player)) {
            Vec3 eye = player.getEyePosition();
            AABB bb = event.getPart().getBoundingBox();
            double dx = Math.max(bb.minX - eye.x, Math.max(0.0, eye.x - bb.maxX));
            double dy = Math.max(bb.minY - eye.y, Math.max(0.0, eye.y - bb.maxY));
            double dz = Math.max(bb.minZ - eye.z, Math.max(0.0, eye.z - bb.maxZ));
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance >= 3.5 && distance <= 5.0) {
               event.setRawAmount(event.getRawAmount() * 1.3F);
               if (event.getElementalDamage() > 0.0F) {
                  event.setElementalDamage(event.getElementalDamage() * 1.5F);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onLivingEquipmentChange(LivingEquipmentChangeEvent event) {
      if (event.getEntity() instanceof Player player) {
         AttributeInstance var4 = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
         AttributeInstance entityReach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
         if (isFullSetWorn(player)) {
            if (var4 != null && var4.getModifier(BLOCK_REACH_UUID) == null) {
               var4.addTransientModifier(new AttributeModifier(BLOCK_REACH_UUID, "Ignathos Set Bonus", 1.0, Operation.ADD_VALUE));
            }

            if (entityReach != null && entityReach.getModifier(ENTITY_REACH_UUID) == null) {
               entityReach.addTransientModifier(new AttributeModifier(ENTITY_REACH_UUID, "Ignathos Set Bonus", 1.0, Operation.ADD_VALUE));
            }
         } else {
            if (var4 != null) {
               var4.removeModifier(BLOCK_REACH_UUID);
            }

            if (entityReach != null) {
               entityReach.removeModifier(ENTITY_REACH_UUID);
            }
         }
      }
   }

   private static boolean isFullSetWorn(Player player) {
      return player.getItemBySlot(EquipmentSlot.HEAD).is((Item)ModItems.IGNATHOS_HELMET.get())
         && player.getItemBySlot(EquipmentSlot.CHEST).is((Item)ModItems.IGNATHOS_CHESTPLATE.get())
         && player.getItemBySlot(EquipmentSlot.LEGS).is((Item)ModItems.IGNATHOS_LEGGINGS.get())
         && player.getItemBySlot(EquipmentSlot.FEET).is((Item)ModItems.IGNATHOS_BOOTS.get());
   }
}
