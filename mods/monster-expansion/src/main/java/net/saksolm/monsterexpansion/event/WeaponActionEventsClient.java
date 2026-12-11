package net.saksolm.monsterexpansion.event;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.input.KeyInit;
import net.saksolm.monsterexpansion.item.ActionWeaponItem;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.WeaponActionPacket;
import net.saksolm.monsterexpansion.item.MonsterWeapons;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT}
)
public class WeaponActionEventsClient {
   private static boolean wasKeyDown = false;
   private static boolean wasRightClickDown = false;
   private static int holdDuration = 0;

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent.Post event) {
      if (true) {
         Minecraft mc = Minecraft.getInstance();
         Player player = mc.player;
         if (player != null) {
            ItemStack mainHandItem = player.getMainHandItem();
            if (!(MonsterWeapons.of(mainHandItem) instanceof ActionWeaponItem)) {
               wasKeyDown = false;
               wasRightClickDown = false;
               holdDuration = 0;
            } else {
               boolean isRightClickDown = mc.options.keyUse.isDown();
               ActionWeaponItem weapon = (ActionWeaponItem)mainHandItem.getItem();
               if (weapon.useVanillaLeftClick()) {
                  if (isRightClickDown != wasRightClickDown) {
                     ModNetwork.sendToServer(new WeaponActionPacket("HOLD", false, isRightClickDown));
                  }

                  wasRightClickDown = isRightClickDown;
                  wasKeyDown = false;
                  holdDuration = 0;
               } else {
                  boolean isKeyDown = KeyInit.WEAPON_ACTION_KEY.isDown();
                  boolean shouldSendPacket = false;
                  String packetType = "HOLD";
                  boolean isHolding = false;
                  if (isKeyDown && !wasKeyDown) {
                     holdDuration = 0;
                     packetType = "PRESS";
                     shouldSendPacket = true;
                  } else if (isKeyDown && wasKeyDown) {
                     holdDuration++;
                     packetType = "HOLD";
                     isHolding = true;
                     shouldSendPacket = true;
                  } else if (!isKeyDown && wasKeyDown) {
                     packetType = "RELEASE";
                     holdDuration = 0;
                     shouldSendPacket = true;
                  }

                  if (isRightClickDown != wasRightClickDown) {
                     shouldSendPacket = true;
                  }

                  if (shouldSendPacket) {
                     ModNetwork.sendToServer(new WeaponActionPacket(packetType, isHolding, isRightClickDown));
                  }

                  wasKeyDown = isKeyDown;
                  wasRightClickDown = isRightClickDown;
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
      wasKeyDown = false;
      wasRightClickDown = false;
      holdDuration = 0;
   }
}
