package org.thecelestialworkshop.celestisynth.common.registry;

import org.thecelestialworkshop.celestisynth.Celestisynth;
import org.thecelestialworkshop.celestisynth.common.entity.helper.MonolithRunes;
import org.thecelestialworkshop.celestisynth.common.item.misc.CelestialCoreItem;
import org.thecelestialworkshop.celestisynth.common.item.misc.StarMonolithItem;
import org.thecelestialworkshop.celestisynth.common.item.weapons.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredItem;

public class CSItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Celestisynth.MODID);

    public static final DeferredItem<Item> CELESTIAL_CORE = ITEMS.register("celestial_core", () -> new CelestialCoreItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> CELESTIAL_CORE_HEATED = ITEMS.register("celestial_core_heated", () -> new CelestialCoreItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> SUPERNAL_NETHERITE_INGOT = ITEMS.register("supernal_netherite_ingot", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> LUNAR_SCRAP = ITEMS.register("lunar_scrap", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> EYEBOMINATION = ITEMS.register("eyebomination", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> STARSTRUCK_SCRAP = ITEMS.register("starstruck_scrap", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> STARSTRUCK_FEATHER = ITEMS.register("starstruck_feather", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> WINTEREIS_SHARD = ITEMS.register("wintereis_shard", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> CRISMSON_PIECE = ITEMS.register("crimson_piece", () -> new Item(new Item.Properties()));


    public static final DeferredItem<Item> STAR_MONOLITH = ITEMS.register("star_monolith", () -> new StarMonolithItem(new Item.Properties(), MonolithRunes.NO_RUNE));
    public static final DeferredItem<Item> STAR_MONOLITH_BLOOD = ITEMS.register("star_monolith_blood", () -> new StarMonolithItem(new Item.Properties(), MonolithRunes.BLOOD_RUNE));
    public static final DeferredItem<Item> TRAVERSER_SPAWN_EGG = ITEMS.register("traverser_spawn_egg", () -> new DeferredSpawnEggItem(CSEntityTypes.TRAVERSER, 917528, 16711680, new Item.Properties()));

    public static final DeferredItem<Item> SOLARIS = ITEMS.register("solaris", () -> new SolarisItem(CSItemTiers.CELESTIAL,  7 - 4, -2.5F, (new Item.Properties()).fireResistant().rarity(CSRarityTypes.CELESTIAL)));
    public static final DeferredItem<Item> CRESCENTIA = ITEMS.register("crescentia", () -> new CrescentiaItem(CSItemTiers.CELESTIAL, 8 - 4, -2.7F, (new Item.Properties()).fireResistant().rarity(CSRarityTypes.CELESTIAL)));
    public static final DeferredItem<Item> BREEZEBREAKER = ITEMS.register("breezebreaker", () -> new BreezebreakerItem(CSItemTiers.CELESTIAL, 5 - 4, -2.0F, (new Item.Properties()).fireResistant().rarity(CSRarityTypes.CELESTIAL)));
    public static final DeferredItem<Item> POLTERGEIST = ITEMS.register("poltergeist", () -> new PoltergeistItem(CSItemTiers.CELESTIAL, 10 - 4, -3.1F, (new Item.Properties()).fireResistant().rarity(CSRarityTypes.CELESTIAL)));
    public static final DeferredItem<Item> AQUAFLORA = ITEMS.register("aquaflora", () -> new AquafloraItem(CSItemTiers.CELESTIAL, 2 - 4, -1.1F, (new Item.Properties()).fireResistant().rarity(CSRarityTypes.CELESTIAL)));
    public static final DeferredItem<Item> RAINFALL_SERENITY = ITEMS.register("rainfall_serenity", () -> new RainfallSerenityItem((new Item.Properties()).fireResistant().durability(1200).rarity(CSRarityTypes.CELESTIAL)));
    public static final DeferredItem<Item> FROSTBOUND = ITEMS.register("frostbound", () -> new FrostboundItem(CSItemTiers.CELESTIAL,  9 - 4, -2.7F, (new Item.Properties()).fireResistant().rarity(CSRarityTypes.CELESTIAL)));
    public static final DeferredItem<Item> KERES = ITEMS.register("keres", () -> new KeresItem(CSItemTiers.CELESTIAL,  10 - 4, -2.9F, (new Item.Properties()).fireResistant().rarity(CSRarityTypes.CELESTIAL)));


}
