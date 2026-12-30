package com.cybersicilian.exile_tinkers.prefab;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.look.Looks;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import com.cybersicilian.exile_tinkers.vessel.VesselItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTab.TabVisibility;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.tools.definition.ModifiableArmorMaterial;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableBowItem;
import slimeknights.tconstruct.library.tools.item.armor.ModifiableArmorItem;

/**
 * Prefabs and legendaries (rule 6, DESIGN-CALLS gear call 10, #1007): gear of one fixed design that is still a real
 * Tinkers build. Each piece is a Tinkers armor item or tool ({@link #TOOLS}), so it has materials, a quality grade, modifier slots, material
 * repair, trims, conduction and the Apotheosis bridge like any other Tinkers gear. It has fewer slots, and its set's
 * gimmick is a trait it is born with. Stats, parts, slots and traits are data
 * ({@code tinkering/tool_definitions/<piece>.json}). It is put together on the assembly bench from a data plan
 * ({@link PrefabPlans}). A set may wear another mod's model: its look ({@link Looks}) is drawn when that mod is loaded,
 * and Tinkers' plate armor otherwise ({@code tinkering/armor_models/<set>.json}).
 *
 * <p>Items can only be registered at startup, so the sets are this one table; everything else about them is data.
 */
public final class Prefabs {
    /** One armour piece: its item path and slot, and the look it wears (null to draw as Tinkers' plate armour). */
    public record Piece(String name, ArmorItem.Type type, @Nullable ResourceLocation look) {
    }

    /**
     * One prefab armour set: its name (the armour material, {@code tinkering/armor_models/<name>.json}) and its pieces,
     * each with a tool definition of the piece's name ({@code tinkering/tool_definitions/<piece>.json}).
     */
    public record Set(String name, List<Piece> pieces) {
        public ResourceLocation id() {
            return ExileTinkers.id(name);
        }

        /** All four pieces, {@code <name>_<helmet|chestplate|leggings|boots>}, wearing one set look (or none). */
        static Set full(String name, @Nullable ResourceLocation look) {
            return new Set(name, Stream.of(ModifiableArmorMaterial.ARMOR_TYPES)
                    .map(t -> new Piece(name + "_" + t.getName(), t, look)).toList());
        }

        /** Pieces named for another mod's items, each wearing that item's own model as its look. */
        static Set worn(String name, String mod, Map<ArmorItem.Type, String> pieces) {
            return new Set(name, pieces.entrySet().stream().map(e -> new Piece(e.getValue(), e.getKey(),
                    ResourceLocation.fromNamespaceAndPath(mod, e.getValue()))).toList());
        }
    }

    /**
     * What item a prefab tool is: a plain Tinkers tool, a bow, a staff that casts a deck ({@code vessel/}), or a weapon
     * that lends its use to the item it is drawn as ({@link LentItem}, {@link #HELD_AS}), or a bow that does
     * ({@link LentBowItem}).
     */
    public enum Kind { TOOL, BOW, STAFF, LENT, LENT_BOW }

    /** One prefab tool or weapon, {@code exile_tinkers:<name>}, of {@code kind}. */
    public record Tool(String name, Kind kind) {
        Tool(String name) {
            this(name, Kind.TOOL);
        }
    }

    private static final Map<ArmorItem.Type, String> HOOD = slots("hood", "mantle", "bindings", "footwraps");

    /**
     * Immersive Armors' sets carried on as prefabs, Meadow's cut fur set (#1363, {@code modifier/FurLining}), and
     * Hexalia's armour (#1497), drawn with Hexalia's own GeckoLib models, Ice and Fire's (#2496) and Monster Expansion's
     * (#1470). Each gimmick is a trait the pieces are born with.
     */
    public static final List<Set> SETS = List.of(
            Set.full("divine", immersive("divine")),
            // Immersive Armors' Wither, Warrior, Heavy and Wooden sets (#3018, tools/gen_immersive_armors_prefabs.py):
            // Withering, Raging on armour (RagingPlate), Immovable and Arrow-catching
            Set.full("wither", immersive("wither")), Set.full("warrior", immersive("warrior")),
            Set.full("heavy", immersive("heavy")), Set.full("wooden", immersive("wooden")),
            // Prismarine, Robe and Bone (#3019): Tideborn, Spellward and Skeleton guise
            Set.full("prismarine", immersive("prismarine")), Set.full("robe", immersive("robe")),
            Set.full("bone", immersive("bone")),
            // Steampunk (#3020): a gadget a piece, on steam from Create's boilers (modifier/SteamGadgets)
            Set.full("steampunk", immersive("steampunk")),
            Set.full("fur", null),
            // Vampirism's hunter coat carried on as a bite-proof chestplate prefab (#3310)
            new Set("hunters_coat", List.of(new Piece("hunters_coat", ArmorItem.Type.CHESTPLATE,
                    ResourceLocation.fromNamespaceAndPath("vampirism", "hunter_coat_chest_normal")))),
            Set.worn("bloomwrap", "hexalia", prefixed("bloomwrap", slots("hat", "robes", "leggings", "boots"))),
            Set.worn("silkweave", "hexalia", prefixed("silkweave", HOOD)),
            Set.worn("moonweave", "hexalia", prefixed("moonweave", HOOD)),
            Set.worn("bogshade", "hexalia", Map.of(ArmorItem.Type.BOOTS, "bogshade_boots")),
            Set.worn("ghostveil", "hexalia", Map.of(ArmorItem.Type.CHESTPLATE, "ghostveil")),
            // Ice and Fire's gear (#2496, tools/gen_iceandfire_prefabs.py), wearing its own models; one set per colour
            iaf("dragonsteel_fire", "dragonsteel_fire_%s"), iaf("dragonsteel_ice", "dragonsteel_ice_%s"),
            // scale sets take any colour of scale; they wear one colour's pieces, red dragon and blue sea serpent (#2566)
            iaf("dragonsteel_lightning", "dragonsteel_lightning_%s"), iaf("dragonscale", "dragon_%s", "armor_red_%s"),
            iaf("sea_serpent", "sea_serpent_%s", "tide_blue_%s"), iaf("deathworm_red", "deathworm_red_%s"),
            iaf("deathworm_white", "deathworm_white_%s"), iaf("deathworm_yellow", "deathworm_yellow_%s"),
            iaf("troll_leather_forest", "forest_troll_leather_%s"), iaf("troll_leather_frost", "frost_troll_leather_%s"),
            iaf("troll_leather_mountain", "mountain_troll_leather_%s"),
            // Monster Expansion's five sets (#1470, tools/gen_monster_expansion_prefabs.py), wearing its own models; the
            // set bonus is its own, on the tag monsterexpansion:armor_sets/<set> these pieces join
            monster("skrythe"), monster("ignathos"), monster("rakoth"), monster("leivekilth"), monster("rhyza"));

    /**
     * Prefab tools and weapons; the definition of the same name holds parts, stats, slots and born traits. Hexalia's
     * (#1497) draw with its own item models.
     */
    public static final List<Tool> TOOLS = Stream.concat(
            Stream.of(new Tool("athame"), new Tool("briar_sickle"), new Tool("kelpweave_blade"),
                    new Tool("cinderhew"), new Tool("rootshaper"), new Tool("thornbow", Kind.BOW),
                    // Vampirism's hunter stake and heartseeker prefabs (#3310)
                    new Tool("hunters_stake"), new Tool("heartseeker"),
                    // Ice and Fire's bow and staffs (#2496): the staffs are vessels, two-handed, casting a laid deck
                    new Tool("dragonbone_bow", Kind.BOW), new Tool("lich_staff", Kind.STAFF),
                    new Tool("dread_queen_staff", Kind.STAFF),
                    // Monster Expansion's five weapons (#1470, tools/gen_monster_expansion_prefabs.py): each lends its
                    // use to Monster Expansion's own item, whose verb (sound mine, fire burst, shield charge, ice-spike
                    // slam, parry and counter-dash) stays its code; the tag monsterexpansion:wielded_as/<weapon> makes
                    // its checks see ours as that weapon
                    new Tool("horn_of_the_shattercry", Kind.LENT), new Tool("charcraw", Kind.LENT),
                    new Tool("spire_shell_bulwark", Kind.LENT), new Tool("rimescourge", Kind.LENT),
                    new Tool("duskrend", Kind.LENT),
                    // Celestisynth's eight weapons (#1454, tools/gen_celestisynth_prefabs.py): each lends its use to
                    // Celestisynth's own item, whose skills stay its code; the tag celestisynth:wielded_as/<weapon>
                    // makes its checks (held passives, mid-skill locks, dual wielding) see ours as that weapon
                    new Tool("solaris", Kind.LENT), new Tool("aquaflora", Kind.LENT),
                    new Tool("frostbound", Kind.LENT), new Tool("crescentia", Kind.LENT),
                    new Tool("breezebreaker", Kind.LENT), new Tool("keres", Kind.LENT),
                    new Tool("rainfall_serenity", Kind.LENT_BOW), new Tool("poltergeist", Kind.LENT)),
            Stream.of("dragonsteel_fire_sword",
                    "dragonsteel_fire_axe",
                    "dragonsteel_fire_pickaxe",
                    "dragonsteel_fire_shovel",
                    "dragonsteel_fire_hoe",
                    "dragonsteel_ice_sword",
                    "dragonsteel_ice_axe",
                    "dragonsteel_ice_pickaxe",
                    "dragonsteel_ice_shovel",
                    "dragonsteel_ice_hoe",
                    "dragonsteel_lightning_sword",
                    "dragonsteel_lightning_axe",
                    "dragonsteel_lightning_pickaxe",
                    "dragonsteel_lightning_shovel",
                    "dragonsteel_lightning_hoe",
                    "dragonbone_sword",
                    "dragonbone_sword_fire",
                    "dragonbone_sword_ice",
                    "dragonbone_sword_lightning",
                    "dragonbone_pickaxe",
                    "dragonbone_axe",
                    "dragonbone_shovel",
                    "dragonbone_hoe",
                    "deathworm_gauntlet_red",
                    "deathworm_gauntlet_white",
                    "deathworm_gauntlet_yellow",
                    "stymphalian_bird_dagger",
                    "hippogryph_sword",
                    "amphithere_macuahuitl",
                    "ghost_sword",
                    "tide_trident",
                    "dread_sword",
                    "dread_knight_sword",
                    "dread_queen_sword",
                    "troll_weapon_axe",
                    "troll_weapon_hammer",
                    "troll_weapon_column",
                    "troll_weapon_trunk").map(Tool::new)).toList();

    /**
     * Prefab tools whose source item has no baked model but is drawn by its mod's own item renderer (its model's parent
     * is {@code builtin/entity}): ours inherits that model and is drawn as the source item ({@code look/client/HeldAs}).
     * Ice and Fire's death worm gauntlets and tide trident (#2496), and Monster Expansion's weapons, which also lend
     * their use to the item they are drawn as ({@link Kind#LENT}, #1470), as Celestisynth's weapons do (#1454).
     */
    public static final Map<String, ResourceLocation> HELD_AS = Map.ofEntries(
            Map.entry("deathworm_gauntlet_red", iafId("deathworm_gauntlet_red")),
            Map.entry("deathworm_gauntlet_white", iafId("deathworm_gauntlet_white")),
            Map.entry("deathworm_gauntlet_yellow", iafId("deathworm_gauntlet_yellow")),
            Map.entry("tide_trident", iafId("tide_trident")),
            Map.entry("horn_of_the_shattercry", meId("horn_of_the_shattercry")),
            Map.entry("charcraw", meId("charcraw")),
            Map.entry("spire_shell_bulwark", meId("spire_shell_bulwark")),
            Map.entry("rimescourge", meId("rimescourge")),
            Map.entry("duskrend", meId("duskrend")),
            Map.entry("solaris", csId("solaris")),
            Map.entry("aquaflora", csId("aquaflora")),
            Map.entry("frostbound", csId("frostbound")),
            Map.entry("crescentia", csId("crescentia")),
            Map.entry("breezebreaker", csId("breezebreaker")),
            Map.entry("keres", csId("keres")),
            Map.entry("rainfall_serenity", csId("rainfall_serenity")),
            Map.entry("poltergeist", csId("poltergeist")));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final List<DeferredItem<? extends Item>> ITEMS_MADE = new ArrayList<>();

    static {
        for (Tool tool : TOOLS) {
            ToolDefinition definition = ToolDefinition.create(ExileTinkers.id(tool.name()));
            ITEMS_MADE.add(ITEMS.<Item>register(tool.name(), () -> switch (tool.kind()) {
                case BOW -> new ModifiableBowItem(new Item.Properties().stacksTo(1), definition);
                case STAFF -> new VesselItem(new Item.Properties().stacksTo(1), definition, true);
                case LENT -> new LentItem(new Item.Properties().stacksTo(1), definition, HELD_AS.get(tool.name()));
                case LENT_BOW -> new LentBowItem(new Item.Properties().stacksTo(1), definition, HELD_AS.get(tool.name()));
                case TOOL -> HELD_AS.containsKey(tool.name())
                        ? new HeldAsItem(new Item.Properties().stacksTo(1), definition)
                        : new ModifiableItem(new Item.Properties().stacksTo(1), definition);
            }));
        }
        for (Set set : SETS) {
            // No slot types: each piece below makes its own definition, and create(id, sound) alone would also make
            // <set>_<slot> definitions, a duplicate of a full set's pieces that stops Tinkers loading.
            ModifiableArmorMaterial material = ModifiableArmorMaterial.create(set.id(),
                    SoundEvents.ARMOR_EQUIP_IRON.value(), new ArmorItem.Type[0]);
            for (Piece piece : set.pieces()) {
                ToolDefinition definition = ToolDefinition.create(ExileTinkers.id(piece.name()));
                ITEMS_MADE.add(ITEMS.register(piece.name(), () -> new ModifiableArmorItem(material, piece.type(),
                        new Item.Properties().stacksTo(1), definition)));
            }
        }
    }

    private Prefabs() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ToolPlans.register(PrefabPlans.INSTANCE);
        com.cybersicilian.exile_tinkers.artefact.ArtefactPlans.register();   // crafted, found and bought Artefacts (#2485)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(PrefabPlans.INSTANCE));
        modBus.addListener(Prefabs::creativeTab);
        for (Set set : SETS) {
            for (Piece piece : set.pieces()) {
                if (piece.look() != null) {
                    Looks.wornAs(ExileTinkers.id(piece.name()), piece.look());
                }
            }
        }
    }

    /** Every prefab item registered, tools first. */
    public static List<DeferredItem<? extends Item>> items() {
        return ITEMS_MADE;
    }

    private static Map<ArmorItem.Type, String> slots(String head, String chest, String legs, String feet) {
        Map<ArmorItem.Type, String> out = new EnumMap<>(ArmorItem.Type.class);
        out.put(ArmorItem.Type.HELMET, head);
        out.put(ArmorItem.Type.CHESTPLATE, chest);
        out.put(ArmorItem.Type.LEGGINGS, legs);
        out.put(ArmorItem.Type.BOOTS, feet);
        return out;
    }

    /** An Ice and Fire armour set: its four pieces are named {@code pattern} with the slot name in place of %s. */
    private static Set iaf(String set, String pattern) {
        return iaf(set, pattern, pattern);
    }

    /** As {@link #iaf(String, String)}, each piece wearing the Ice and Fire item {@code look} names (%s the slot). */
    private static Set iaf(String set, String pattern, String look) {
        return new Set(set, Stream.of(ModifiableArmorMaterial.ARMOR_TYPES).map(t -> new Piece(
                pattern.formatted(t.getName()), t, iafId(look.formatted(t.getName())))).toList());
    }

    /** A Monster Expansion armour set: pieces named as its items, each wearing that item's model (#1470). */
    private static Set monster(String set) {
        return Set.worn(set, "monsterexpansion", prefixed(set, slots("helmet", "chestplate", "leggings", "boots")));
    }

    /** An Immersive Armors set's look, {@code immersive_armors:<set>} (look/Looks, compat/immersive). */
    private static ResourceLocation immersive(String set) {
        return ResourceLocation.fromNamespaceAndPath("immersive_armors", set);
    }

    private static ResourceLocation meId(String path) {
        return ResourceLocation.fromNamespaceAndPath("monsterexpansion", path);
    }

    private static ResourceLocation csId(String path) {
        return ResourceLocation.fromNamespaceAndPath("celestisynth", path);
    }

    private static ResourceLocation iafId(String path) {
        return ResourceLocation.fromNamespaceAndPath("iceandfire", path);
    }

    private static Map<ArmorItem.Type, String> prefixed(String set, Map<ArmorItem.Type, String> pieces) {
        Map<ArmorItem.Type, String> out = new EnumMap<>(ArmorItem.Type.class);
        pieces.forEach((type, piece) -> out.put(type, set + "_" + piece));
        return out;
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == TinkersItems.TAB.get()) {
            ITEMS_MADE.forEach(i -> {
                if (i.get() instanceof IModifiable modifiable) {
                    // Two material rolls can yield the very same prefab. NeoForge rejects duplicates
                    // in either set. Keep each distinct build and fill only the missing memberships.
                    ToolBuildHandler.addVariants(stack -> {
                        boolean parent = event.getParentEntries().contains(stack);
                        boolean search = event.getSearchEntries().contains(stack);
                        if (!parent && !search) event.accept(stack);
                        else if (!parent) event.accept(stack, TabVisibility.PARENT_TAB_ONLY);
                        else if (!search) event.accept(stack, TabVisibility.SEARCH_TAB_ONLY);
                    }, modifiable, "");
                }
            });
        }
    }
}
