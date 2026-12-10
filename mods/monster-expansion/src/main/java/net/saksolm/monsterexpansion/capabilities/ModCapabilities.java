package net.saksolm.monsterexpansion.capabilities;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.saksolm.monsterexpansion.api.ElementSources;
import net.saksolm.monsterexpansion.data.ArmorDataManager;
import net.saksolm.monsterexpansion.data.WeaponDataManager;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.item.MaceItem;
import net.saksolm.monsterexpansion.item.MonsterArmorImpl;
import net.saksolm.monsterexpansion.item.MonsterWeaponImpl;
import net.saksolm.monsterexpansion.item.SpearItem;

/**
 * Port of upstream's Forge capabilities. The player capabilities keep their state in NeoForge data attachments (saved
 * under the old capability ids) and are exposed as {@link EntityCapability}s, so call sites still read
 * {@code player.getCapability(ModCapabilities.X)} (now nullable instead of a LazyOptional). The item capabilities
 * are computed from the weapon and armour datapack managers on each lookup, as upstream attached them per stack.
 */
public class ModCapabilities {
   private static final String MOD_ID = "monsterexpansion";
   public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);

   public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerStunImpl>> PLAYER_STUN_DATA = attachment(
      "player_stun", PlayerStunImpl::new, PlayerStunImpl::serializeNBT, PlayerStunImpl::deserializeNBT
   );
   public static final DeferredHolder<AttachmentType<?>, AttachmentType<RollImpl>> ROLL_STATE = attachment(
      "roll", RollImpl::new, impl -> {
         CompoundTag tag = new CompoundTag();
         impl.saveNBT(tag);
         return tag;
      }, RollImpl::loadNBT
   );
   public static final DeferredHolder<AttachmentType<?>, AttachmentType<ActionAnimatorImpl>> ACTION_ANIMATOR_DATA = attachment(
      "action_animator", ActionAnimatorImpl::new, impl -> {
         CompoundTag tag = new CompoundTag();
         impl.saveNBT(tag);
         return tag;
      }, ActionAnimatorImpl::loadNBT
   );
   public static final DeferredHolder<AttachmentType<?>, AttachmentType<WeaponActionStateImpl>> WEAPON_ACTION_STATE_DATA = attachment(
      "weapon_action_state", WeaponActionStateImpl::new, WeaponActionStateImpl::serializeNBT, WeaponActionStateImpl::deserializeNBT
   );
   public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerQuestDataImpl>> PLAYER_QUEST_DATA_STORE = attachment(
      "player_quest_data", PlayerQuestDataImpl::new, PlayerQuestDataImpl::serializeNBT, PlayerQuestDataImpl::deserializeNBT
   );

   public static final ItemCapability<IMonsterWeapon, Void> WEAPON_DATA = ItemCapability.createVoid(id("weapon_data"), IMonsterWeapon.class);
   public static final ItemCapability<IMonsterArmor, Void> ARMOR_DATA = ItemCapability.createVoid(id("monster_armor"), IMonsterArmor.class);
   public static final EntityCapability<IRoll, Void> ROLL_DATA = EntityCapability.createVoid(id("roll"), IRoll.class);
   public static final EntityCapability<IPlayerStun, Void> PLAYER_STUN = EntityCapability.createVoid(id("player_stun"), IPlayerStun.class);
   public static final EntityCapability<IActionAnimator, Void> ACTION_ANIMATOR = EntityCapability.createVoid(id("action_animator"), IActionAnimator.class);
   public static final EntityCapability<IWeaponActionState, Void> WEAPON_ACTION_STATE = EntityCapability.createVoid(
      id("weapon_action_state"), IWeaponActionState.class
   );
   public static final EntityCapability<IPlayerQuestData, Void> PLAYER_QUEST_DATA = EntityCapability.createVoid(
      id("player_quest_data"), IPlayerQuestData.class
   );

   public static void register(IEventBus modEventBus) {
      ATTACHMENTS.register(modEventBus);
      modEventBus.addListener(ModCapabilities::registerCapabilities);
   }

   private static void registerCapabilities(RegisterCapabilitiesEvent event) {
      event.registerEntity(PLAYER_STUN, EntityType.PLAYER, (player, ctx) -> player.getData(PLAYER_STUN_DATA));
      event.registerEntity(ROLL_DATA, EntityType.PLAYER, (player, ctx) -> player.getData(ROLL_STATE));
      event.registerEntity(ACTION_ANIMATOR, EntityType.PLAYER, (player, ctx) -> player.getData(ACTION_ANIMATOR_DATA));
      event.registerEntity(WEAPON_ACTION_STATE, EntityType.PLAYER, (player, ctx) -> {
         WeaponActionStateImpl state = player.getData(WEAPON_ACTION_STATE_DATA);
         state.setPlayer(player);
         return state;
      });
      event.registerEntity(PLAYER_QUEST_DATA, EntityType.PLAYER, (player, ctx) -> player.getData(PLAYER_QUEST_DATA_STORE));
      Item[] items = BuiltInRegistries.ITEM.stream().toArray(Item[]::new);
      event.registerItem(WEAPON_DATA, (stack, ctx) -> weaponData(stack), items);
      event.registerItem(ARMOR_DATA, (stack, ctx) -> armorData(stack), items);
   }

   /**
    * Upstream's attachWeaponCapabilities: datapack weapon data first, then maces as blunt and spears as piercing. An
    * element read off the stack ({@link ElementSources#addWeaponElement}, #1471) fills in where the entry has none.
    */
   private static IMonsterWeapon weaponData(ItemStack stack) {
      IMonsterWeapon base = baseWeaponData(stack);
      if (base != null && base.getElementType(stack) != DamageTypes.ElementType.NONE) {
         return base;
      }
      ElementSources.Element element = ElementSources.weaponElement(stack);
      if (!element.present()) {
         return base;
      }
      DamageTypes.WeaponType type = base == null ? DamageTypes.WeaponType.SLASHING : base.getWeaponType(stack);
      return new MonsterWeaponImpl(type, element.type(), element.damage());
   }

   private static IMonsterWeapon baseWeaponData(ItemStack stack) {
      Item item = stack.getItem();
      WeaponDataManager.WeaponEntry entry = WeaponDataManager.INSTANCE.getWeaponData(item).orElse(null);
      if (entry != null) {
         return new MonsterWeaponImpl(entry.weaponType(), entry.elementType(), entry.elementalDamage());
      } else if (item instanceof MaceItem) {
         return new MonsterWeaponImpl(DamageTypes.WeaponType.BLUNT, DamageTypes.ElementType.NONE, 0.0F);
      } else {
         return item instanceof SpearItem ? new MonsterWeaponImpl(DamageTypes.WeaponType.PIERCING, DamageTypes.ElementType.NONE, 0.0F) : null;
      }
   }

   /**
    * Upstream's attachArmorCapabilities: resistances from the armour datapack entry, plus what a source reads off the
    * piece ({@link ElementSources#addArmorResistance}, #1471).
    */
   private static IMonsterArmor armorData(ItemStack stack) {
      ArmorDataManager.ArmorEntry entry = ArmorDataManager.INSTANCE.getArmorData(stack.getItem()).orElse(null);
      Map<DamageTypes.ElementType, Integer> added = ElementSources.armorResistances(stack);
      if (entry == null && added.isEmpty()) {
         return null;
      }
      MonsterArmorImpl armor = new MonsterArmorImpl();
      if (entry != null) {
         entry.resistances().forEach(armor::setResistance);
      }
      added.forEach((type, value) -> armor.setResistance(type, armor.getResistance(type) + value));
      return armor;
   }

   private static ResourceLocation id(String path) {
      return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
   }

   private static <T> DeferredHolder<AttachmentType<?>, AttachmentType<T>> attachment(
      String name, Supplier<T> factory, Function<T, CompoundTag> save, BiConsumer<T, CompoundTag> load
   ) {
      IAttachmentSerializer<CompoundTag, T> serializer = new IAttachmentSerializer<>() {
         @Override
         public T read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
            T value = factory.get();
            load.accept(value, tag);
            return value;
         }

         @Override
         public CompoundTag write(T value, HolderLookup.Provider provider) {
            return save.apply(value);
         }
      };
      return ATTACHMENTS.register(name, () -> AttachmentType.builder(factory).serialize(serializer).build());
   }
}
