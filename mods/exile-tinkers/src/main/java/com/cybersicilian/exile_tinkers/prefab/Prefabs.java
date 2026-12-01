package com.cybersicilian.exile_tinkers.prefab;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.look.Looks;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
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

    /** One prefab tool or weapon, {@code exile_tinkers:<name>}, a bow when {@code bow}. */
    public record Tool(String name, boolean bow) {
    }

    private static final Map<ArmorItem.Type, String> HOOD = slots("hood", "mantle", "bindings", "footwraps");

    /**
     * Immersive Armors' sets carried on as prefabs, Meadow's cut fur set (#1363, {@code modifier/FurLining}), and
     * Hexalia's armour (#1497), drawn with Hexalia's own GeckoLib models. Each gimmick is a trait the pieces are born
     * with.
     */
    public static final List<Set> SETS = List.of(
            Set.full("divine", ResourceLocation.fromNamespaceAndPath("immersive_armors", "divine")),
            Set.full("fur", null),
            Set.worn("bloomwrap", "hexalia", slots("hat", "robes", "leggings", "boots")),
            Set.worn("silkweave", "hexalia", prefixed("silkweave", HOOD)),
            Set.worn("moonweave", "hexalia", prefixed("moonweave", HOOD)),
            Set.worn("bogshade", "hexalia", Map.of(ArmorItem.Type.BOOTS, "bogshade_boots")),
            Set.worn("ghostveil", "hexalia", Map.of(ArmorItem.Type.CHESTPLATE, "ghostveil")));

    /**
     * Prefab tools and weapons; the definition of the same name holds parts, stats, slots and born traits. Hexalia's
     * (#1497) draw with its own item models.
     */
    public static final List<Tool> TOOLS = List.of(new Tool("athame", false), new Tool("briar_sickle", false),
            new Tool("kelpweave_blade", false), new Tool("cinderhew", false), new Tool("rootshaper", false),
            new Tool("thornbow", true));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final List<DeferredItem<? extends Item>> ITEMS_MADE = new ArrayList<>();

    static {
        for (Tool tool : TOOLS) {
            ToolDefinition definition = ToolDefinition.create(ExileTinkers.id(tool.name()));
            ITEMS_MADE.add(ITEMS.register(tool.name(), () -> tool.bow()
                    ? new ModifiableBowItem(new Item.Properties().stacksTo(1), definition)
                    : new ModifiableItem(new Item.Properties().stacksTo(1), definition)));
        }
        for (Set set : SETS) {
            // No slot types: each piece below makes its own definition, and create(id, sound) alone would also make
            // <set>_<slot> definitions, a duplicate of a full set's pieces that stops Tinkers loading.
            ModifiableArmorMaterial material = ModifiableArmorMaterial.create(set.id(),
                    SoundEvents.ARMOR_EQUIP_IRON.value(), new ArmorItem.Type[0]);
            for (Piece piece : set.pieces()) {
                // The material already made <set>_<slot> definitions; a piece of that name uses its slot's, and
                // making it again throws "Duplicate tool definition".
                if (piece.name().equals(set.name() + "_" + piece.type().getName())) {
                    ITEMS_MADE.add(ITEMS.register(piece.name(), () -> new ModifiableArmorItem(material, piece.type(),
                            new Item.Properties().stacksTo(1))));
                    continue;
                }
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

    private static Map<ArmorItem.Type, String> prefixed(String set, Map<ArmorItem.Type, String> pieces) {
        Map<ArmorItem.Type, String> out = new EnumMap<>(ArmorItem.Type.class);
        pieces.forEach((type, piece) -> out.put(type, set + "_" + piece));
        return out;
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == TinkersItems.TAB.get()) {
            ITEMS_MADE.forEach(i -> {
                if (i.get() instanceof IModifiable modifiable) {
                    ToolBuildHandler.addVariants(event::accept, modifiable, "");
                }
            });
        }
    }
}
