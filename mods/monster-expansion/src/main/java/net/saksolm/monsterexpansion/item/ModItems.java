package net.saksolm.monsterexpansion.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.Item.Properties;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.item.armor.DiamondKobekoChestplateItem;
import net.saksolm.monsterexpansion.item.armor.DiamondKobekoHelmetItem;
import net.saksolm.monsterexpansion.item.armor.GoldKobekoChestplateItem;
import net.saksolm.monsterexpansion.item.armor.GoldKobekoHelmetItem;
import net.saksolm.monsterexpansion.item.armor.IgnathosBootsItem;
import net.saksolm.monsterexpansion.item.armor.IgnathosChestplateItem;
import net.saksolm.monsterexpansion.item.armor.IgnathosHelmetItem;
import net.saksolm.monsterexpansion.item.armor.IgnathosKobekoChestplateItem;
import net.saksolm.monsterexpansion.item.armor.IgnathosKobekoHelmetItem;
import net.saksolm.monsterexpansion.item.armor.IgnathosLeggingsItem;
import net.saksolm.monsterexpansion.item.armor.IronKobekoChestplateItem;
import net.saksolm.monsterexpansion.item.armor.IronKobekoHelmetItem;
import net.saksolm.monsterexpansion.item.armor.LeivekilthBootsItem;
import net.saksolm.monsterexpansion.item.armor.LeivekilthChestplateItem;
import net.saksolm.monsterexpansion.item.armor.LeivekilthHelmetItem;
import net.saksolm.monsterexpansion.item.armor.LeivekilthKobekoChestplateItem;
import net.saksolm.monsterexpansion.item.armor.LeivekilthKobekoHelmetItem;
import net.saksolm.monsterexpansion.item.armor.LeivekilthLeggingsItem;
import net.saksolm.monsterexpansion.item.armor.ModArmorMaterials;
import net.saksolm.monsterexpansion.item.armor.NetheriteKobekoChestplateItem;
import net.saksolm.monsterexpansion.item.armor.NetheriteKobekoHelmetItem;
import net.saksolm.monsterexpansion.item.armor.RakothBootsItem;
import net.saksolm.monsterexpansion.item.armor.RakothChestplateItem;
import net.saksolm.monsterexpansion.item.armor.RakothHelmetItem;
import net.saksolm.monsterexpansion.item.armor.RakothKobekoChestplateItem;
import net.saksolm.monsterexpansion.item.armor.RakothKobekoHelmetItem;
import net.saksolm.monsterexpansion.item.armor.RakothLeggingsItem;
import net.saksolm.monsterexpansion.item.armor.RhyzaBootsItem;
import net.saksolm.monsterexpansion.item.armor.RhyzaChestplateItem;
import net.saksolm.monsterexpansion.item.armor.RhyzaHelmetItem;
import net.saksolm.monsterexpansion.item.armor.RhyzaKobekoChestplateItem;
import net.saksolm.monsterexpansion.item.armor.RhyzaKobekoHelmetItem;
import net.saksolm.monsterexpansion.item.armor.RhyzaLeggingsItem;
import net.saksolm.monsterexpansion.item.armor.SkrytheBootsItem;
import net.saksolm.monsterexpansion.item.armor.SkrytheChestplateItem;
import net.saksolm.monsterexpansion.item.armor.SkrytheHelmetItem;
import net.saksolm.monsterexpansion.item.armor.SkrytheKobekoChestplateItem;
import net.saksolm.monsterexpansion.item.armor.SkrytheKobekoHelmetItem;
import net.saksolm.monsterexpansion.item.armor.SkrytheLeggingsItem;
import net.saksolm.monsterexpansion.item.cosmetic.ArborixRoyalCosmeticChestItem;
import net.saksolm.monsterexpansion.item.cosmetic.ArborixRoyalCosmeticHeadItem;
import net.saksolm.monsterexpansion.item.cosmetic.ArborixRoyalCosmeticTailItem;
import net.saksolm.monsterexpansion.item.cosmetic.ArborixSkullCosmeticHeadItem;
import net.saksolm.monsterexpansion.item.cosmetic.ArborixTophatCosmeticHeadItem;

public class ModItems {
   public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, "monsterexpansion");
   public static final DeferredHolder<Item, Item> SKRYTHE_SPAWN_EGG = ITEMS.register(
      "skrythe_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.SKRYTHE, 4408906, 5669816, new Properties())
   );
   public static final DeferredHolder<Item, Item> RHYZA_SPAWN_EGG = ITEMS.register(
      "rhyza_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.RHYZA, 14930120, 9522874, new Properties())
   );
   public static final DeferredHolder<Item, Item> LEIVEKILTH_SPAWN_EGG = ITEMS.register(
      "leivekilth_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.LEIVEKILTH, 11393254, 4620980, new Properties())
   );
   public static final DeferredHolder<Item, Item> RAKOTH_SPAWN_EGG = ITEMS.register(
      "rakoth_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.RAKOTH, 13399849, 4006668, new Properties())
   );
   public static final DeferredHolder<Item, Item> KOBEKO_SPAWN_EGG = ITEMS.register(
      "kobeko_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.KOBEKO, 1991354, 6719667, new Properties())
   );
   public static final DeferredHolder<Item, Item> IGNATHOS_SPAWN_EGG = ITEMS.register(
      "ignathos_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.IGNATHOS, 4004360, 15225344, new Properties())
   );
   public static final DeferredHolder<Item, Item> ARBORIX_SPAWN_EGG = ITEMS.register(
      "arborix_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.ARBORIX, 1728416, 13938487, new Properties())
   );
   public static final DeferredHolder<Item, Item> TEST_SWORD = ITEMS.register("test_sword", () -> new TestSwordItem());
   public static final DeferredHolder<Item, Item> GUIDEBOOK = ITEMS.register("guidebook", () -> new GuidebookItem(new Properties().stacksTo(1)));
   public static final DeferredHolder<Item, Item> MONSTER_HARDBONE = ITEMS.register("monster_hardbone", () -> new MonsterHardboneItem(new Properties()));
   public static final DeferredHolder<Item, Item> SKRYTHE_FANG = ITEMS.register("skrythe_fang", () -> new SkrytheFangItem(new Properties()));
   public static final DeferredHolder<Item, Item> SKRYTHE_WING_MEMBRANE = ITEMS.register("skrythe_wing_membrane", () -> new SkrytheWingMembraneItem(new Properties()));
   public static final DeferredHolder<Item, Item> SKRYTHE_FRILL = ITEMS.register("skrythe_frill", () -> new SkrytheFrillItem(new Properties()));
   public static final DeferredHolder<Item, Item> SKRYTHE_TAIL = ITEMS.register("skrythe_tail", () -> new SkrytheTailItem(new Properties()));
   public static final DeferredHolder<Item, Item> SKRYTHE_ARMORPLATE = ITEMS.register("skrythe_armorplate", () -> new SkrytheArmorplateItem(new Properties()));
   public static final DeferredHolder<Item, Item> VOCAL_RESONANCE_FOLD = ITEMS.register("vocal_resonance_fold", () -> new VocalResonanceFoldItem(new Properties()));
   public static final DeferredHolder<Item, Item> RHYZA_CLAW = ITEMS.register("rhyza_claw", () -> new RhyzaClawItem(new Properties()));
   public static final DeferredHolder<Item, Item> RHYZA_FUR = ITEMS.register("rhyza_fur", () -> new RhyzaFurItem(new Properties()));
   public static final DeferredHolder<Item, Item> RHYZA_TAIL = ITEMS.register("rhyza_tail", () -> new RhyzaTailItem(new Properties()));
   public static final DeferredHolder<Item, Item> RHYZA_CARAPACE = ITEMS.register("rhyza_carapace", () -> new RhyzaCarapaceItem(new Properties()));
   public static final DeferredHolder<Item, Item> RHYZA_SCALE = ITEMS.register("rhyza_scale", () -> new RhyzaScaleItem(new Properties()));
   public static final DeferredHolder<Item, Item> RHYZA_GLEAM_CORE = ITEMS.register("rhyza_gleam_core", () -> new RhyzaGleamCoreItem(new Properties()));
   public static final DeferredHolder<Item, Item> SERRATED_SHARPCLAW = ITEMS.register("serrated_sharpclaw", () -> new SerratedSharpclawItem(new Properties()));
   public static final DeferredHolder<Item, Item> LEIVEKILTH_TUSK = ITEMS.register("leivekilth_tusk", () -> new LeivekilthTuskItem(new Properties()));
   public static final DeferredHolder<Item, Item> LEIVEKILTH_RIMEPELT = ITEMS.register("leivekilth_rimepelt", () -> new LeivekilthRimepeltItem(new Properties()));
   public static final DeferredHolder<Item, Item> LEIVEKILTH_ARMORPLATE = ITEMS.register(
      "leivekilth_armorplate", () -> new LeivekilthArmorplateItem(new Properties())
   );
   public static final DeferredHolder<Item, Item> HOARFROST_SHARD = ITEMS.register("hoarfrost_shard", () -> new HoarfrostShardItem(new Properties()));
   public static final DeferredHolder<Item, Item> DEEPFREEZE_GLAND = ITEMS.register("deepfreeze_gland", () -> new DeepfreezeGlandItem(new Properties()));
   public static final DeferredHolder<Item, Item> LEIVEKILTH_TAIL = ITEMS.register("leivekilth_tail", () -> new LeivekilthTailItem(new Properties()));
   public static final DeferredHolder<Item, Item> RAKOTH_CARAPACE = ITEMS.register("rakoth_carapace", () -> new RakothCarapaceItem(new Properties()));
   public static final DeferredHolder<Item, Item> RAKOTH_HORN = ITEMS.register("rakoth_horn", () -> new RakothHornItem(new Properties()));
   public static final DeferredHolder<Item, Item> RAKOTH_UNDERPLATE = ITEMS.register("rakoth_underplate", () -> new RakothUnderplateItem(new Properties()));
   public static final DeferredHolder<Item, Item> SEDIMENTARY_SCARP_SHELL = ITEMS.register(
      "sedimentary_scarp_shell", () -> new SedimentaryScarpShellItem(new Properties())
   );
   public static final DeferredHolder<Item, Item> BEDROCK_CORE = ITEMS.register("bedrock_core", () -> new BedrockCoreItem(new Properties()));
   public static final DeferredHolder<Item, Item> RAKOTH_TAIL = ITEMS.register("rakoth_tail", () -> new RakothTailItem(new Properties()));
   public static final DeferredHolder<Item, Item> IGNATHOS_TALON = ITEMS.register("ignathos_talon", () -> new IgnathosTalonItem(new Properties()));
   public static final DeferredHolder<Item, Item> IGNATHOS_HIDE = ITEMS.register("ignathos_hide", () -> new IgnathosHideItem(new Properties()));
   public static final DeferredHolder<Item, Item> IGNATHOS_FEATHER = ITEMS.register("ignathos_feather", () -> new IgnathosFeatherItem(new Properties()));
   public static final DeferredHolder<Item, Item> IGNATHOS_BEAK = ITEMS.register("ignathos_beak", () -> new IgnathosBeakItem(new Properties()));
   public static final DeferredHolder<Item, Item> CATALYTIC_IGNITION_CROP = ITEMS.register(
      "catalytic_ignition_crop", () -> new CatalyticIgnitionCropItem(new Properties())
   );
   public static final DeferredHolder<Item, Item> IGNATHOS_TAIL = ITEMS.register("ignathos_tail", () -> new IgnathosTailItem(new Properties()));
   public static final DeferredHolder<Item, Item> SKRYTHE_HELMET = ITEMS.register(
      "skrythe_helmet", () -> new SkrytheHelmetItem(ModArmorMaterials.SKRYTHE, Type.HELMET, ModArmorMaterials.properties(Type.HELMET))
   );
   public static final DeferredHolder<Item, Item> SKRYTHE_CHESTPLATE = ITEMS.register(
      "skrythe_chestplate", () -> new SkrytheChestplateItem(ModArmorMaterials.SKRYTHE, Type.CHESTPLATE, ModArmorMaterials.properties(Type.CHESTPLATE))
   );
   public static final DeferredHolder<Item, Item> SKRYTHE_LEGGINGS = ITEMS.register(
      "skrythe_leggings", () -> new SkrytheLeggingsItem(ModArmorMaterials.SKRYTHE, Type.LEGGINGS, ModArmorMaterials.properties(Type.LEGGINGS))
   );
   public static final DeferredHolder<Item, Item> SKRYTHE_BOOTS = ITEMS.register(
      "skrythe_boots", () -> new SkrytheBootsItem(ModArmorMaterials.SKRYTHE, Type.BOOTS, ModArmorMaterials.properties(Type.BOOTS))
   );
   public static final DeferredHolder<Item, Item> RHYZA_HELMET = ITEMS.register(
      "rhyza_helmet", () -> new RhyzaHelmetItem(ModArmorMaterials.RHYZA, Type.HELMET, ModArmorMaterials.properties(Type.HELMET))
   );
   public static final DeferredHolder<Item, Item> RHYZA_CHESTPLATE = ITEMS.register(
      "rhyza_chestplate", () -> new RhyzaChestplateItem(ModArmorMaterials.RHYZA, Type.CHESTPLATE, ModArmorMaterials.properties(Type.CHESTPLATE))
   );
   public static final DeferredHolder<Item, Item> RHYZA_LEGGINGS = ITEMS.register(
      "rhyza_leggings", () -> new RhyzaLeggingsItem(ModArmorMaterials.RHYZA, Type.LEGGINGS, ModArmorMaterials.properties(Type.LEGGINGS))
   );
   public static final DeferredHolder<Item, Item> RHYZA_BOOTS = ITEMS.register(
      "rhyza_boots", () -> new RhyzaBootsItem(ModArmorMaterials.RHYZA, Type.BOOTS, ModArmorMaterials.properties(Type.BOOTS))
   );
   public static final DeferredHolder<Item, Item> LEIVEKILTH_HELMET = ITEMS.register(
      "leivekilth_helmet", () -> new LeivekilthHelmetItem(ModArmorMaterials.LEIVEKILTH, Type.HELMET, ModArmorMaterials.properties(Type.HELMET))
   );
   public static final DeferredHolder<Item, Item> LEIVEKILTH_CHESTPLATE = ITEMS.register(
      "leivekilth_chestplate", () -> new LeivekilthChestplateItem(ModArmorMaterials.LEIVEKILTH, Type.CHESTPLATE, ModArmorMaterials.properties(Type.CHESTPLATE))
   );
   public static final DeferredHolder<Item, Item> LEIVEKILTH_LEGGINGS = ITEMS.register(
      "leivekilth_leggings", () -> new LeivekilthLeggingsItem(ModArmorMaterials.LEIVEKILTH, Type.LEGGINGS, ModArmorMaterials.properties(Type.LEGGINGS))
   );
   public static final DeferredHolder<Item, Item> LEIVEKILTH_BOOTS = ITEMS.register(
      "leivekilth_boots", () -> new LeivekilthBootsItem(ModArmorMaterials.LEIVEKILTH, Type.BOOTS, ModArmorMaterials.properties(Type.BOOTS))
   );
   public static final DeferredHolder<Item, Item> RAKOTH_HELMET = ITEMS.register(
      "rakoth_helmet", () -> new RakothHelmetItem(ModArmorMaterials.RAKOTH, Type.HELMET, ModArmorMaterials.properties(Type.HELMET))
   );
   public static final DeferredHolder<Item, Item> RAKOTH_CHESTPLATE = ITEMS.register(
      "rakoth_chestplate", () -> new RakothChestplateItem(ModArmorMaterials.RAKOTH, Type.CHESTPLATE, ModArmorMaterials.properties(Type.CHESTPLATE))
   );
   public static final DeferredHolder<Item, Item> RAKOTH_LEGGINGS = ITEMS.register(
      "rakoth_leggings", () -> new RakothLeggingsItem(ModArmorMaterials.RAKOTH, Type.LEGGINGS, ModArmorMaterials.properties(Type.LEGGINGS))
   );
   public static final DeferredHolder<Item, Item> RAKOTH_BOOTS = ITEMS.register(
      "rakoth_boots", () -> new RakothBootsItem(ModArmorMaterials.RAKOTH, Type.BOOTS, ModArmorMaterials.properties(Type.BOOTS))
   );
   public static final DeferredHolder<Item, Item> IGNATHOS_HELMET = ITEMS.register(
      "ignathos_helmet", () -> new IgnathosHelmetItem(ModArmorMaterials.IGNATHOS, Type.HELMET, ModArmorMaterials.properties(Type.HELMET))
   );
   public static final DeferredHolder<Item, Item> IGNATHOS_CHESTPLATE = ITEMS.register(
      "ignathos_chestplate", () -> new IgnathosChestplateItem(ModArmorMaterials.IGNATHOS, Type.CHESTPLATE, ModArmorMaterials.properties(Type.CHESTPLATE))
   );
   public static final DeferredHolder<Item, Item> IGNATHOS_LEGGINGS = ITEMS.register(
      "ignathos_leggings", () -> new IgnathosLeggingsItem(ModArmorMaterials.IGNATHOS, Type.LEGGINGS, ModArmorMaterials.properties(Type.LEGGINGS))
   );
   public static final DeferredHolder<Item, Item> IGNATHOS_BOOTS = ITEMS.register(
      "ignathos_boots", () -> new IgnathosBootsItem(ModArmorMaterials.IGNATHOS, Type.BOOTS, ModArmorMaterials.properties(Type.BOOTS))
   );
   public static final DeferredHolder<Item, Item> HORN_OF_THE_SHATTERCRY = ITEMS.register(
      "horn_of_the_shattercry", () -> new HornOfTheShattercryItem(Tiers.NETHERITE, 4, -3.0F, new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> DUSKREND = ITEMS.register(
      "duskrend", () -> new DuskrendItem(Tiers.NETHERITE, 2, -1.0F, new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> RIMESCOURGE = ITEMS.register(
      "rimescourge", () -> new RimescourgeItem(Tiers.NETHERITE, 10, -3.5F, new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> CHARCRAW = ITEMS.register(
      "charcraw", () -> new CharcrawItem(Tiers.NETHERITE, 4, -3.5F, new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> SPIRE_SHELL_BULWARK = ITEMS.register(
      "spire_shell_bulwark", () -> new SpireShellBulwarkItem(Tiers.NETHERITE, 3, -3.0F, new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> FLASH_ARROW = ITEMS.register("flash_arrow", () -> new FlashArrowItem(new Properties()));
   public static final DeferredHolder<Item, Item> IRON_KOBEKO_HELMET = ITEMS.register(
      "kobeko_iron_helmet", () -> new IronKobekoHelmetItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> IRON_KOBEKO_CHESTPLATE = ITEMS.register(
      "kobeko_iron_chestplate", () -> new IronKobekoChestplateItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> GOLD_KOBEKO_HELMET = ITEMS.register(
      "kobeko_gold_helmet", () -> new GoldKobekoHelmetItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> GOLD_KOBEKO_CHESTPLATE = ITEMS.register(
      "kobeko_gold_chestplate", () -> new GoldKobekoChestplateItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> DIAMOND_KOBEKO_HELMET = ITEMS.register(
      "kobeko_diamond_helmet", () -> new DiamondKobekoHelmetItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> DIAMOND_KOBEKO_CHESTPLATE = ITEMS.register(
      "kobeko_diamond_chestplate", () -> new DiamondKobekoChestplateItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> NETHERITE_KOBEKO_HELMET = ITEMS.register(
      "kobeko_netherite_helmet", () -> new NetheriteKobekoHelmetItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> NETHERITE_KOBEKO_CHESTPLATE = ITEMS.register(
      "kobeko_netherite_chestplate", () -> new NetheriteKobekoChestplateItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> RHYZA_KOBEKO_HELMET = ITEMS.register(
      "kobeko_rhyza_helmet", () -> new RhyzaKobekoHelmetItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> RHYZA_KOBEKO_CHESTPLATE = ITEMS.register(
      "kobeko_rhyza_chestplate", () -> new RhyzaKobekoChestplateItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> SKRYTHE_KOBEKO_HELMET = ITEMS.register(
      "kobeko_skrythe_helmet", () -> new SkrytheKobekoHelmetItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> SKRYTHE_KOBEKO_CHESTPLATE = ITEMS.register(
      "kobeko_skrythe_chestplate", () -> new SkrytheKobekoChestplateItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> LEIVEKILTH_KOBEKO_HELMET = ITEMS.register(
      "kobeko_leivekilth_helmet", () -> new LeivekilthKobekoHelmetItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> LEIVEKILTH_KOBEKO_CHESTPLATE = ITEMS.register(
      "kobeko_leivekilth_chestplate", () -> new LeivekilthKobekoChestplateItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> RAKOTH_KOBEKO_HELMET = ITEMS.register(
      "kobeko_rakoth_helmet", () -> new RakothKobekoHelmetItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> RAKOTH_KOBEKO_CHESTPLATE = ITEMS.register(
      "kobeko_rakoth_chestplate", () -> new RakothKobekoChestplateItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> IGNATHOS_KOBEKO_HELMET = ITEMS.register(
      "kobeko_ignathos_helmet", () -> new IgnathosKobekoHelmetItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> IGNATHOS_KOBEKO_CHESTPLATE = ITEMS.register(
      "kobeko_ignathos_chestplate", () -> new IgnathosKobekoChestplateItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> TAUNT_SHIELD = ITEMS.register("taunt_shield", () -> new TauntShieldItem(new Properties().stacksTo(1)));
   public static final DeferredHolder<Item, Item> WHISTLEWIND_HORN = ITEMS.register("whistlewind_horn", () -> new WhistlewindHornItem(new Properties().stacksTo(1)));
   public static final DeferredHolder<Item, Item> VIGOR_BELT = ITEMS.register("vigor_belt", () -> new VigorBeltItem(new Properties().stacksTo(1)));
   public static final DeferredHolder<Item, Item> FLASH_BUNDLE = ITEMS.register("flash_bundle", () -> new FlashBundleItem(new Properties().stacksTo(1)));
   public static final DeferredHolder<Item, Item> KOBEKO_LOCATOR = ITEMS.register("kobeko_locator", () -> new KobekoLocatorItem(new Properties()));
   public static final DeferredHolder<Item, Item> WOODEN_MACE = ITEMS.register("wooden_mace", () -> new MaceItem(Tiers.WOOD, 4, -3.0F, new Properties()));
   public static final DeferredHolder<Item, Item> STONE_MACE = ITEMS.register("stone_mace", () -> new MaceItem(Tiers.STONE, 4, -3.0F, new Properties()));
   public static final DeferredHolder<Item, Item> IRON_MACE = ITEMS.register("iron_mace", () -> new MaceItem(Tiers.IRON, 4, -3.0F, new Properties()));
   public static final DeferredHolder<Item, Item> GOLDEN_MACE = ITEMS.register("golden_mace", () -> new MaceItem(Tiers.GOLD, 4, -3.0F, new Properties()));
   public static final DeferredHolder<Item, Item> DIAMOND_MACE = ITEMS.register("diamond_mace", () -> new MaceItem(Tiers.DIAMOND, 4, -3.0F, new Properties()));
   public static final DeferredHolder<Item, Item> NETHERITE_MACE = ITEMS.register("netherite_mace", () -> new MaceItem(Tiers.NETHERITE, 4, -3.0F, new Properties()));
   public static final DeferredHolder<Item, Item> WOODEN_SPEAR = ITEMS.register("wooden_spear", () -> new SpearItem(Tiers.WOOD, 3, -3.0F, 1.0F, new Properties()));
   public static final DeferredHolder<Item, Item> STONE_SPEAR = ITEMS.register("stone_spear", () -> new SpearItem(Tiers.STONE, 3, -3.0F, 1.0F, new Properties()));
   public static final DeferredHolder<Item, Item> IRON_SPEAR = ITEMS.register("iron_spear", () -> new SpearItem(Tiers.IRON, 3, -3.0F, 1.0F, new Properties()));
   public static final DeferredHolder<Item, Item> GOLDEN_SPEAR = ITEMS.register("golden_spear", () -> new SpearItem(Tiers.GOLD, 3, -3.0F, 1.0F, new Properties()));
   public static final DeferredHolder<Item, Item> DIAMOND_SPEAR = ITEMS.register(
      "diamond_spear", () -> new SpearItem(Tiers.DIAMOND, 3, -3.0F, 1.0F, new Properties())
   );
   public static final DeferredHolder<Item, Item> NETHERITE_SPEAR = ITEMS.register(
      "netherite_spear", () -> new SpearItem(Tiers.NETHERITE, 3, -3.0F, 1.0F, new Properties())
   );
   public static final DeferredHolder<Item, Item> GREAT_SWORD = ITEMS.register(
      "great_sword", () -> new GreatSwordItem(Tiers.NETHERITE, 20, -3.0F, new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> ARBORIX_ROYAL_COSMETIC_HEAD = ITEMS.register(
      "arborix_royal_cosmetic_head", () -> new ArborixRoyalCosmeticHeadItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> ARBORIX_ROYAL_COSMETIC_CHEST = ITEMS.register(
      "arborix_royal_cosmetic_chest", () -> new ArborixRoyalCosmeticChestItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> ARBORIX_ROYAL_COSMETIC_TAIL = ITEMS.register(
      "arborix_royal_cosmetic_tail", () -> new ArborixRoyalCosmeticTailItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> ARBORIX_TOPHAT_COSMETIC_HEAD = ITEMS.register(
      "arborix_tophat_cosmetic_head", () -> new ArborixTophatCosmeticHeadItem(new Properties().stacksTo(1))
   );
   public static final DeferredHolder<Item, Item> ARBORIX_SKULL_COSMETIC_HEAD = ITEMS.register(
      "arborix_skull_cosmetic_head", () -> new ArborixSkullCosmeticHeadItem(new Properties().stacksTo(1))
   );

   public static void register(IEventBus eventBus) {
      ITEMS.register(eventBus);
   }
}
