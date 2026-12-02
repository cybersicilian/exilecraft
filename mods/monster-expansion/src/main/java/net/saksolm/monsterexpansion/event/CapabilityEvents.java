package net.saksolm.monsterexpansion.event;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent.AdvancementEarnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.capabilities.ActionAnimatorImpl;
import net.saksolm.monsterexpansion.capabilities.IActionAnimator;
import net.saksolm.monsterexpansion.capabilities.IMonsterArmor;
import net.saksolm.monsterexpansion.capabilities.IMonsterWeapon;
import net.saksolm.monsterexpansion.capabilities.IPlayerQuestData;
import net.saksolm.monsterexpansion.capabilities.IPlayerStun;
import net.saksolm.monsterexpansion.capabilities.IRoll;
import net.saksolm.monsterexpansion.capabilities.IWeaponActionState;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.capabilities.PlayerQuestDataImpl;
import net.saksolm.monsterexpansion.capabilities.PlayerStunImpl;
import net.saksolm.monsterexpansion.capabilities.RollImpl;
import net.saksolm.monsterexpansion.capabilities.WeaponActionStateImpl;
import net.saksolm.monsterexpansion.data.ArmorDataManager;
import net.saksolm.monsterexpansion.data.MonsterRefManager;
import net.saksolm.monsterexpansion.data.MonsterologyDataManager;
import net.saksolm.monsterexpansion.data.QuestDataManager;
import net.saksolm.monsterexpansion.data.WeaponDataManager;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.item.MaceItem;
import net.saksolm.monsterexpansion.item.MonsterArmorImpl;
import net.saksolm.monsterexpansion.item.MonsterWeaponImpl;
import net.saksolm.monsterexpansion.item.SpearItem;
import net.saksolm.monsterexpansion.network.ClientboundMonsterologyPacket;
import net.saksolm.monsterexpansion.network.ClientboundQuestDataPacket;
import net.saksolm.monsterexpansion.network.ClientboundQuestRegistryPacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import org.jetbrains.annotations.NotNull;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class CapabilityEvents {
   private static final String COMPLETED_QUESTS_KEY = "MonsterExpansionCompletedQuests";


   @SubscribeEvent
   public static void onWeaponTooltip(ItemTooltipEvent event) {
      ItemStack stack = event.getItemStack();
      List<Component> toolTip = event.getToolTip();
      Optional.ofNullable(stack.getCapability(ModCapabilities.WEAPON_DATA))
         .ifPresent(
            weaponData -> {
               DamageTypes.WeaponType weaponType = weaponData.getWeaponType(stack);
               DamageTypes.ElementType elementType = weaponData.getElementType(stack);
               float elementDamage = weaponData.getElementalDamage(stack);
               MutableComponent weaponTypeLine = Component.translatable("tooltip.monsterexpansion.weapon_type")
                  .append(": ")
                  .append(Component.literal(weaponType.name()).withStyle(ChatFormatting.GRAY));
               toolTip.add(weaponTypeLine);
               if (elementType != DamageTypes.ElementType.NONE) {
                  MutableComponent elementLine = Component.translatable("tooltip.monsterexpansion.element")
                     .append(": ")
                     .append(Component.literal(elementType.name() + " " + (int)elementDamage).withStyle(getElementColor(elementType)));
                  toolTip.add(elementLine);
               }
            }
         );
   }

   private static Style getElementColor(DamageTypes.ElementType type) {
      return switch (type) {
         case ICE -> Style.EMPTY.withColor(TextColor.fromRgb(5636095));
         case FIRE -> Style.EMPTY.withColor(TextColor.fromRgb(16741154));
         default -> Style.EMPTY.withColor(TextColor.fromRgb(11184810));
      };
   }


   @SubscribeEvent
   public static void onArmorTooltip(ItemTooltipEvent event) {
      ItemStack stack = event.getItemStack();
      Optional.ofNullable(stack.getCapability(ModCapabilities.ARMOR_DATA))
         .ifPresent(
            cap -> {
               Map<DamageTypes.ElementType, Integer> resistances = cap.getAllResistances();
               if (!resistances.isEmpty()) {
                  event.getToolTip().add(Component.empty());
                  event.getToolTip().add(Component.translatable("tooltip.monsterexpansion.resistances").withStyle(ChatFormatting.GRAY).append(":"));
                  resistances.forEach(
                     (type, value) -> {
                        if (value != 0) {
                           String sign = value > 0 ? "+" : "";
                           ChatFormatting valueColor = value > 0 ? ChatFormatting.GREEN : ChatFormatting.RED;
                           MutableComponent line = Component.literal(" ")
                              .append(Component.literal(type.name()).withStyle(getElementColor(type)))
                              .append(Component.literal(": ").withStyle(getElementColor(type)))
                              .append(Component.literal(sign + value).withStyle(valueColor));
                           event.getToolTip().add(line);
                        }
                     }
                  );
               }
            }
         );
   }


   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent.Post event) {
      Player player = event.getEntity();
      Optional.ofNullable(player.getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(cap -> cap.decreaseTimer(player.tickCount));
      if (!player.level().isClientSide) {
         Optional.ofNullable(player.getCapability(ModCapabilities.PLAYER_STUN)).ifPresent(IPlayerStun::tick);
      }
   }

   @SubscribeEvent
   public static void onPlayerCloned(Clone event) {
      if (event.isWasDeath()) {
         Optional.ofNullable(event.getOriginal().getCapability(ModCapabilities.PLAYER_QUEST_DATA))
            .ifPresent(oldData -> Optional.ofNullable(event.getEntity().getCapability(ModCapabilities.PLAYER_QUEST_DATA)).ifPresent(newData -> newData.copyFrom(oldData)));
      }

      CompoundTag persisted = event.getEntity().getPersistentData().getCompound("PlayerPersisted");
      if (persisted.contains("MonsterExpansionCompletedQuests")) {
         ListTag list = persisted.getList("MonsterExpansionCompletedQuests", 8);
         Optional.ofNullable(event.getEntity().getCapability(ModCapabilities.PLAYER_QUEST_DATA)).ifPresent(newData -> {
            for (int i = 0; i < list.size(); i++) {
               newData.markCompleted(list.getString(i));
            }
         });
      }
   }

   public static void persistQuestCompletion(ServerPlayer player, String questId) {
      CompoundTag root = player.getPersistentData();
      CompoundTag persisted = root.getCompound("PlayerPersisted");
      ListTag list = persisted.getList("MonsterExpansionCompletedQuests", 8);

      for (int i = 0; i < list.size(); i++) {
         if (list.getString(i).equals(questId)) {
            return;
         }
      }

      list.add(StringTag.valueOf(questId));
      persisted.put("MonsterExpansionCompletedQuests", list);
      root.put("PlayerPersisted", persisted);
   }

   private static Set<String> collectCompletedAdvancements(ServerPlayer sp) {
      Set<String> result = new HashSet<>();

      for (AdvancementHolder adv : sp.getServer().getAdvancements().getAllAdvancements()) {
         if (sp.getAdvancements().getOrStartProgress(adv).isDone()) {
            result.add(adv.id().toString());
         }
      }

      return result;
   }

   @SubscribeEvent
   public static void onAdvancementEarned(AdvancementEarnEvent event) {
      if (event.getEntity() instanceof ServerPlayer sp) {
         Optional.ofNullable(sp.getCapability(ModCapabilities.PLAYER_QUEST_DATA))
            .ifPresent(data -> ModNetwork.sendToPlayer(new ClientboundQuestDataPacket(data.getCompletedIds(), collectCompletedAdvancements(sp)), sp));
      }
   }

   @SubscribeEvent
   public static void onPlayerLoggedIn(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer sp) {
         Optional.ofNullable(sp.getCapability(ModCapabilities.PLAYER_QUEST_DATA))
            .ifPresent(data -> ModNetwork.sendToPlayer(new ClientboundQuestDataPacket(data.getCompletedIds(), collectCompletedAdvancements(sp)), sp));
         ModNetwork.sendToPlayer(
            new ClientboundQuestRegistryPacket(
               MonsterRefManager.INSTANCE.getRegistry(),
               QuestDataManager.INSTANCE.getAssignments(),
               QuestDataManager.INSTANCE.getOptionals(),
               QuestDataManager.INSTANCE.getEvents()
            ),
            sp
         );
         ModNetwork.sendToPlayer(new ClientboundMonsterologyPacket(MonsterologyDataManager.INSTANCE.getEntries()), sp);
      }
   }
}
