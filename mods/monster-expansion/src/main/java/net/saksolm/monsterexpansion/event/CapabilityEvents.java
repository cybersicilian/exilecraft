package net.saksolm.monsterexpansion.event;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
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
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent.AdvancementEarnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.Clone;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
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
   bus = Bus.FORGE
)
public class CapabilityEvents {
   private static final String COMPLETED_QUESTS_KEY = "MonsterExpansionCompletedQuests";

   @SubscribeEvent
   public static void attachWeaponCapabilities(AttachCapabilitiesEvent<ItemStack> event) {
      ItemStack stack = (ItemStack)event.getObject();
      Item item = stack.getItem();
      WeaponDataManager.WeaponEntry entry = WeaponDataManager.INSTANCE.getWeaponData(item).orElse(null);
      if (entry != null) {
         CapabilityEvents.MonsterWeaponProvider provider = new CapabilityEvents.MonsterWeaponProvider(
            new MonsterWeaponImpl(entry.weaponType(), entry.elementType(), entry.elementalDamage())
         );
         event.addCapability(new ResourceLocation("monsterexpansion", "weapon_data"), provider);
      } else {
         if (item instanceof MaceItem) {
            CapabilityEvents.MonsterWeaponProvider provider = new CapabilityEvents.MonsterWeaponProvider(
               new MonsterWeaponImpl(DamageTypes.WeaponType.BLUNT, DamageTypes.ElementType.NONE, 0.0F)
            );
            event.addCapability(new ResourceLocation("monsterexpansion", "weapon_data"), provider);
         } else if (item instanceof SpearItem) {
            CapabilityEvents.MonsterWeaponProvider provider = new CapabilityEvents.MonsterWeaponProvider(
               new MonsterWeaponImpl(DamageTypes.WeaponType.PIERCING, DamageTypes.ElementType.NONE, 0.0F)
            );
            event.addCapability(new ResourceLocation("monsterexpansion", "weapon_data"), provider);
         }
      }
   }

   @SubscribeEvent
   public static void onWeaponTooltip(ItemTooltipEvent event) {
      ItemStack stack = event.getItemStack();
      List<Component> toolTip = event.getToolTip();
      stack.getCapability(ModCapabilities.WEAPON_DATA)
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
   public static void attachArmorCapabilities(AttachCapabilitiesEvent<ItemStack> event) {
      ItemStack stack = (ItemStack)event.getObject();
      ArmorDataManager.ArmorEntry entry = ArmorDataManager.INSTANCE.getArmorData(stack.getItem()).orElse(null);
      if (entry != null) {
         CapabilityEvents.MonsterArmorProvider provider = new CapabilityEvents.MonsterArmorProvider();
         provider.getCapability(ModCapabilities.ARMOR_DATA, null).ifPresent(cap -> entry.resistances().forEach(cap::setResistance));
         event.addCapability(new ResourceLocation("monsterexpansion", "monster_armor"), provider);
      }
   }

   @SubscribeEvent
   public static void onArmorTooltip(ItemTooltipEvent event) {
      ItemStack stack = event.getItemStack();
      stack.getCapability(ModCapabilities.ARMOR_DATA)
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
   public static void onAttachCapabilitiesPlayer(AttachCapabilitiesEvent<Entity> event) {
      if (event.getObject() instanceof Player) {
         if (!((Entity)event.getObject()).getCapability(ModCapabilities.PLAYER_STUN).isPresent()) {
            event.addCapability(new ResourceLocation("monsterexpansion", "player_stun"), new CapabilityEvents.PlayerStunProvider());
         }

         if (!((Entity)event.getObject()).getCapability(ModCapabilities.ROLL_DATA).isPresent()) {
            event.addCapability(new ResourceLocation("monsterexpansion", "roll"), new CapabilityEvents.RollProvider());
         }

         if (!((Entity)event.getObject()).getCapability(ModCapabilities.ACTION_ANIMATOR).isPresent()) {
            event.addCapability(new ResourceLocation("monsterexpansion", "action_animator"), new CapabilityEvents.ActionAnimatorProvider());
         }

         if (!((Entity)event.getObject()).getCapability(ModCapabilities.WEAPON_ACTION_STATE).isPresent()) {
            event.addCapability(
               new ResourceLocation("monsterexpansion", "weapon_action_state"), new CapabilityEvents.WeaponActionStateProvider((Player)event.getObject())
            );
         }

         if (!((Entity)event.getObject()).getCapability(ModCapabilities.PLAYER_QUEST_DATA).isPresent()) {
            event.addCapability(new ResourceLocation("monsterexpansion", "player_quest_data"), new CapabilityEvents.PlayerQuestDataProvider());
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent event) {
      if (event.phase == Phase.END) {
         event.player.getCapability(ModCapabilities.ACTION_ANIMATOR).ifPresent(cap -> cap.decreaseTimer(event.player.tickCount));
         if (event.side == LogicalSide.SERVER) {
            event.player.getCapability(ModCapabilities.PLAYER_STUN).ifPresent(IPlayerStun::tick);
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerCloned(Clone event) {
      if (event.isWasDeath()) {
         event.getOriginal()
            .getCapability(ModCapabilities.PLAYER_STUN)
            .ifPresent(oldStore -> event.getEntity().getCapability(ModCapabilities.PLAYER_STUN).ifPresent(newStore -> {
               }));
         event.getOriginal()
            .getCapability(ModCapabilities.PLAYER_QUEST_DATA)
            .ifPresent(oldData -> event.getEntity().getCapability(ModCapabilities.PLAYER_QUEST_DATA).ifPresent(newData -> newData.copyFrom(oldData)));
      }

      CompoundTag persisted = event.getEntity().getPersistentData().getCompound("PlayerPersisted");
      if (persisted.contains("MonsterExpansionCompletedQuests")) {
         ListTag list = persisted.getList("MonsterExpansionCompletedQuests", 8);
         event.getEntity().getCapability(ModCapabilities.PLAYER_QUEST_DATA).ifPresent(newData -> {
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

      for (Advancement adv : sp.getServer().getAdvancements().getAllAdvancements()) {
         if (sp.getAdvancements().getOrStartProgress(adv).isDone()) {
            result.add(adv.getId().toString());
         }
      }

      return result;
   }

   @SubscribeEvent
   public static void onAdvancementEarned(AdvancementEarnEvent event) {
      if (event.getEntity() instanceof ServerPlayer sp) {
         sp.getCapability(ModCapabilities.PLAYER_QUEST_DATA)
            .ifPresent(data -> ModNetwork.sendToPlayer(new ClientboundQuestDataPacket(data.getCompletedIds(), collectCompletedAdvancements(sp)), sp));
      }
   }

   @SubscribeEvent
   public static void onPlayerLoggedIn(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer sp) {
         sp.getCapability(ModCapabilities.PLAYER_QUEST_DATA)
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

   private static class ActionAnimatorProvider implements ICapabilitySerializable<CompoundTag> {
      private final ActionAnimatorImpl backend = new ActionAnimatorImpl();
      private final LazyOptional<IActionAnimator> optional = LazyOptional.of(() -> this.backend);

      @NotNull
      public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
         return cap == ModCapabilities.ACTION_ANIMATOR ? this.optional.cast() : LazyOptional.empty();
      }

      public CompoundTag serializeNBT() {
         CompoundTag tag = new CompoundTag();
         this.backend.saveNBT(tag);
         return tag;
      }

      public void deserializeNBT(CompoundTag nbt) {
         this.backend.loadNBT(nbt);
      }
   }

   private static class MonsterArmorProvider implements ICapabilitySerializable<CompoundTag> {
      private final MonsterArmorImpl backend = new MonsterArmorImpl();
      private final LazyOptional<IMonsterArmor> optional = LazyOptional.of(() -> this.backend);

      @NotNull
      public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
         return cap == ModCapabilities.ARMOR_DATA ? this.optional.cast() : LazyOptional.empty();
      }

      public CompoundTag serializeNBT() {
         return this.backend.serializeNBT();
      }

      public void deserializeNBT(CompoundTag nbt) {
         this.backend.deserializeNBT(nbt);
      }
   }

   private static class MonsterWeaponProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {
      private final IMonsterWeapon implementation;
      private final LazyOptional<IMonsterWeapon> optional;

      public MonsterWeaponProvider(IMonsterWeapon impl) {
         this.implementation = impl;
         this.optional = LazyOptional.of(() -> this.implementation);
      }

      @NotNull
      public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
         return cap == ModCapabilities.WEAPON_DATA ? this.optional.cast() : LazyOptional.empty();
      }

      public CompoundTag serializeNBT() {
         return new CompoundTag();
      }

      public void deserializeNBT(CompoundTag nbt) {
      }
   }

   private static class PlayerQuestDataProvider implements ICapabilitySerializable<CompoundTag> {
      private final PlayerQuestDataImpl backend = new PlayerQuestDataImpl();
      private final LazyOptional<IPlayerQuestData> optional = LazyOptional.of(() -> this.backend);

      @NotNull
      public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
         return cap == ModCapabilities.PLAYER_QUEST_DATA ? this.optional.cast() : LazyOptional.empty();
      }

      public CompoundTag serializeNBT() {
         return this.backend.serializeNBT();
      }

      public void deserializeNBT(CompoundTag nbt) {
         this.backend.deserializeNBT(nbt);
      }
   }

   private static class PlayerStunProvider implements ICapabilitySerializable<CompoundTag> {
      private final PlayerStunImpl backend = new PlayerStunImpl();
      private final LazyOptional<IPlayerStun> optional = LazyOptional.of(() -> this.backend);

      @NotNull
      public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
         return cap == ModCapabilities.PLAYER_STUN ? this.optional.cast() : LazyOptional.empty();
      }

      public CompoundTag serializeNBT() {
         return this.backend.serializeNBT();
      }

      public void deserializeNBT(CompoundTag nbt) {
         this.backend.deserializeNBT(nbt);
      }
   }

   private static class RollProvider implements ICapabilitySerializable<CompoundTag> {
      private final RollImpl backend = new RollImpl();
      private final LazyOptional<IRoll> optional = LazyOptional.of(() -> this.backend);

      @NotNull
      public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
         return cap == ModCapabilities.ROLL_DATA ? this.optional.cast() : LazyOptional.empty();
      }

      public CompoundTag serializeNBT() {
         CompoundTag tag = new CompoundTag();
         this.backend.saveNBT(tag);
         return tag;
      }

      public void deserializeNBT(CompoundTag nbt) {
         this.backend.loadNBT(nbt);
      }
   }

   private static class WeaponActionStateProvider implements ICapabilitySerializable<CompoundTag> {
      private final WeaponActionStateImpl backend = new WeaponActionStateImpl();
      private final LazyOptional<IWeaponActionState> optional;

      public WeaponActionStateProvider(Player player) {
         this.backend.setPlayer(player);
         this.optional = LazyOptional.of(() -> this.backend);
      }

      @NotNull
      public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
         return cap == ModCapabilities.WEAPON_ACTION_STATE ? this.optional.cast() : LazyOptional.empty();
      }

      public CompoundTag serializeNBT() {
         return this.backend.serializeNBT();
      }

      public void deserializeNBT(CompoundTag nbt) {
         this.backend.deserializeNBT(nbt);
      }
   }
}
