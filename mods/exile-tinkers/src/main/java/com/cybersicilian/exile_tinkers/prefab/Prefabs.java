package com.cybersicilian.exile_tinkers.prefab;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.look.Looks;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import java.util.ArrayList;
import java.util.List;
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
import slimeknights.tconstruct.library.tools.item.ModifiableItem;
import slimeknights.tconstruct.library.tools.item.armor.ModifiableArmorItem;

/**
 * Prefabs and legendaries (rule 6, DESIGN-CALLS gear call 10, #1007): gear of one fixed design that is still a real
 * Tinkers build. Each piece is a Tinkers armor item or tool ({@link #TOOLS}), so it has materials, a quality grade, modifier slots, material
 * repair, trims, conduction and the Apotheosis bridge like any other Tinkers gear. It has fewer slots, and its set's
 * gimmick is a trait it is born with. Stats, parts, slots and traits are data
 * ({@code tinkering/tool_definitions/<set>_<piece>.json}). It is put together on the assembly bench from a data plan
 * ({@link PrefabPlans}). A set may wear another mod's model: its look ({@link Looks}) is drawn when that mod is loaded,
 * and Tinkers' plate armor otherwise ({@code tinkering/armor_models/<set>.json}).
 *
 * <p>Items can only be registered at startup, so the sets are this one table; everything else about them is data.
 */
public final class Prefabs {
    /**
     * One prefab armor set: its name (item ids {@code exile_tinkers:<name>_<piece>}) and the look its pieces wear, or
     * null to draw as Tinkers' plate armor.
     */
    public record Set(String name, @Nullable ResourceLocation look) {
        public ResourceLocation id() {
            return ExileTinkers.id(name);
        }
    }

    /**
     * Immersive Armors' sets carried on as prefabs, and Meadow's cut fur set (#1363: fur-lined, it keeps the cold off,
     * {@link com.cybersicilian.exile_tinkers.modifier.FurLining}). Each gimmick is the set's trait.
     */
    public static final List<Set> SETS = List.of(
            new Set("divine", ResourceLocation.fromNamespaceAndPath("immersive_armors", "divine")),
            new Set("fur", null));

    /**
     * Prefab tools and weapons, one item each ({@code exile_tinkers:<name>}); the definition of the same name holds its
     * parts, stats, slots and born trait. Hexalia's athame (#1497): a Tinkers dagger born with Ritual Edge.
     */
    public static final List<String> TOOLS = List.of("athame");

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final List<DeferredItem<ModifiableArmorItem>> PIECES = new ArrayList<>();
    private static final List<DeferredItem<ModifiableItem>> TOOL_ITEMS = new ArrayList<>();

    static {
        for (String name : TOOLS) {
            ToolDefinition definition = ToolDefinition.create(ExileTinkers.id(name));
            TOOL_ITEMS.add(ITEMS.register(name,
                    () -> new ModifiableItem(new Item.Properties().stacksTo(1), definition)));
        }
        for (Set set : SETS) {
            ModifiableArmorMaterial material = ModifiableArmorMaterial.create(set.id(),
                    SoundEvents.ARMOR_EQUIP_IRON.value());
            for (ArmorItem.Type type : ModifiableArmorMaterial.ARMOR_TYPES) {
                PIECES.add(ITEMS.register(set.name() + "_" + type.getName(),
                        () -> new ModifiableArmorItem(material, type, new Item.Properties().stacksTo(1))));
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
            if (set.look() == null) {
                continue;
            }
            for (ArmorItem.Type type : ModifiableArmorMaterial.ARMOR_TYPES) {
                Looks.wornAs(ExileTinkers.id(set.name() + "_" + type.getName()), set.look());
            }
        }
    }

    /** Every prefab piece registered. */
    public static List<DeferredItem<ModifiableArmorItem>> pieces() {
        return PIECES;
    }

    /** Every prefab tool or weapon registered. */
    public static List<DeferredItem<ModifiableItem>> tools() {
        return TOOL_ITEMS;
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == TinkersItems.TAB.get()) {
            PIECES.forEach(p -> ToolBuildHandler.addVariants(event::accept, p.get(), ""));
            TOOL_ITEMS.forEach(t -> ToolBuildHandler.addVariants(event::accept, t.get(), ""));
        }
    }
}
