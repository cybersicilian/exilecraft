package com.cybersicilian.exile_tinkers.registry;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.classtools.RepeaterItem;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;

/**
 * The pack's own tool types. Their parts, stats, slots and traits are data
 * ({@code data/exile_tinkers/tinkering/tool_definitions}); their Tinker Station pages are
 * {@code tinkering/station_layouts}. Tinkers' own javelin (thrown spear) and fishing rod are reused as they are.
 */
public final class TinkersItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ExileTinkers.MODID);

    /** Polearm: reach, two-handed feel, no throw. */
    public static final ToolDefinition SPEAR_DEFINITION = ToolDefinition.create(ExileTinkers.id("spear"));
    /** Blunt weapon with the fall-scaled smash (modifier {@code exile_tinkers:smash}). */
    public static final ToolDefinition WARHAMMER_DEFINITION = ToolDefinition.create(ExileTinkers.id("warhammer"));

    public static final DeferredItem<ModifiableItem> SPEAR = ITEMS.register("spear",
            () -> new ModifiableItem(new Item.Properties().stacksTo(1), SPEAR_DEFINITION));
    public static final DeferredItem<ModifiableItem> WARHAMMER = ITEMS.register("warhammer",
            () -> new ModifiableItem(new Item.Properties().stacksTo(1), WARHAMMER_DEFINITION));

    /** The class tool types (#542, docs/progression/combat-classes.md); their verbs are born traits (classtools/). */
    public static final DeferredItem<ModifiableItem> SLING = tool("sling");
    public static final DeferredItem<ModifiableItem> QUARTERSTAFF = tool("quarterstaff");
    public static final DeferredItem<ModifiableItem> MACE = tool("mace");
    public static final DeferredItem<ModifiableItem> THROWING_KNIFE = tool("throwing_knife");
    public static final DeferredItem<ModifiableItem> CHAKRAM = tool("chakram");
    public static final DeferredItem<ModifiableItem> WHIP = tool("whip");
    public static final DeferredItem<ModifiableItem> BRASS_HORN = tool("brass_horn");
    public static final DeferredItem<ModifiableItem> LUTE = tool("lute");
    /** Act 7's new forms (#2488): the flail whirls round you, the repeater racks a magazine of bolts on one draw. */
    public static final DeferredItem<ModifiableItem> FLAIL = tool("flail");
    public static final ToolDefinition REPEATER_DEFINITION = ToolDefinition.create(ExileTinkers.id("repeater"));
    public static final DeferredItem<RepeaterItem> REPEATER = ITEMS.register("repeater",
            () -> new RepeaterItem(new Item.Properties().stacksTo(1), REPEATER_DEFINITION));
    /** The craft tools (docs/progression/processing-ladders.md): the saw saws logs on the sawhorse. */
    public static final DeferredItem<ModifiableItem> SAW = tool("saw");
    /**
     * The rest of the craft kit (#2333), each in its {@code #exile_core:tools/<verb>} tag: the file threads a rod in the
     * bench vise, the chisel dresses stone on the mason table; the wire cutters, screwdriver and soft mallet carry
     * their verbs for the wiring and machine surfaces that take them.
     */
    public static final DeferredItem<ModifiableItem> FILE = tool("file");
    public static final DeferredItem<ModifiableItem> WIRE_CUTTERS = tool("wire_cutters");
    public static final DeferredItem<ModifiableItem> CHISEL = tool("chisel");
    public static final DeferredItem<ModifiableItem> SCREWDRIVER = tool("screwdriver");
    public static final DeferredItem<ModifiableItem> SOFT_MALLET = tool("soft_mallet");

    /**
     * The rod kinds (fishing/RodKinds, docs/progression/families/fishing.md § Rods): each casts Tide's hook and is told
     * from Tinkers' own fishing rod by one born trait. The cane pole keeps its bait, the jig rod brings the bite
     * sooner, the surf rod casts far and the tandem rod lands two fish.
     */
    public static final DeferredItem<ModifiableItem> CANE_POLE = tool("cane_pole");
    public static final DeferredItem<ModifiableItem> JIG_ROD = tool("jig_rod");
    public static final DeferredItem<ModifiableItem> SURF_ROD = tool("surf_rod");
    public static final DeferredItem<ModifiableItem> TANDEM_ROD = tool("tandem_rod");

    public static final List<DeferredItem<? extends IModifiable>> TOOLS = List.<DeferredItem<? extends IModifiable>>of(SPEAR, WARHAMMER, SLING, QUARTERSTAFF,
            MACE, THROWING_KNIFE, CHAKRAM, WHIP, BRASS_HORN, LUTE, SAW, FILE, WIRE_CUTTERS, CHISEL, SCREWDRIVER, SOFT_MALLET,
            FLAIL, REPEATER, CANE_POLE, JIG_ROD, SURF_ROD, TANDEM_ROD);

    /**
     * The End-ship frame's prize in place of the elytra (#936): Lootr's {@code lootr:chests/elytra} pays it, and it
     * is what the Tinkers wings modifier and the slime wings cast take (data overrides of Tinkers' elytra recipes).
     */
    public static final DeferredItem<Item> WING_MEMBRANE = ITEMS.registerSimpleItem("wing_membrane");

    /**
     * Gloamroot (Act 5, #3161): the dark-red heartwood of the Mother's root mass, given up when her last remains is cut
     * (Exile Core's compat/vampirism/MotherFight drops it by id). The Tinkers material whose trait is Taproot.
     */
    public static final DeferredItem<Item> GLOAMROOT = ITEMS.registerSimpleItem("gloamroot");

    /**
     * Starsteel (Act 7, #934): steel poured over a Nether Star in a casting basin (the star is used up), eight ingots a
     * star. It is the Tinkers material whose trait spends the mana bar ({@code exile_tinkers:resonant}).
     */
    public static final DeferredItem<Item> STARSTEEL_INGOT = ITEMS.registerSimpleItem("starsteel_ingot");
    public static final DeferredItem<Item> STARSTEEL_NUGGET = ITEMS.registerSimpleItem("starsteel_nugget");

    /**
     * The Archon's Starforge Plate (Act 11, #2987; docs/bosses/22-archon.md): set on a gunsmith's vise to make it
     * the Starforge, lifting one trophy part's modifier onto a tool of another archetype, once per tool.
     */
    public static final DeferredItem<Item> STARFORGE_PLATE = ITEMS.registerSimpleItem("starforge_plate",
            new Item.Properties().stacksTo(1));

    /**
     * Echo Glass (Act 11, #2987; docs/bosses/21-echoes.md): dropped by the three Echoes, the Starforge's fuel (one
     * glass per trophy modifier transfer).
     */
    public static final DeferredItem<Item> ECHO_GLASS = ITEMS.registerSimpleItem("echo_glass");

    /**
     * The Echo Cores (Act 11; docs/bosses/21-echoes.md § Drops; Ian, 2026-12-13, #3454: "add an Echo Core"): one from
     * each Echo, the Remembered Fall, the Broken Chord and the First Voice, on its first kill in a world. The Starforge
     * takes all three: a vise with the Archon's plate lifts nothing until one of each is set in it.
     */
    public static final DeferredItem<Item> ECHO_CORE_FALL = ITEMS.registerSimpleItem("echo_core_fall",
            new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC));
    public static final DeferredItem<Item> ECHO_CORE_CHORD = ITEMS.registerSimpleItem("echo_core_chord",
            new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC));
    public static final DeferredItem<Item> ECHO_CORE_VOICE = ITEMS.registerSimpleItem("echo_core_voice",
            new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC));
    /** How many Echo Cores there are, and so how many the Starforge takes. */
    public static final int ECHO_CORES = 3;

    /** Echo Core {@code i} (0 the Fall, 1 the Chord, 2 the Voice). */
    public static Item echoCore(int i) {
        return switch (i) {
            case 0 -> ECHO_CORE_FALL.get();
            case 1 -> ECHO_CORE_CHORD.get();
            default -> ECHO_CORE_VOICE.get();
        };
    }

    /** Which Echo Core {@code stack} is (0 to 2), or -1. */
    public static int echoCoreOf(net.minecraft.world.item.ItemStack stack) {
        for (int i = 0; i < ECHO_CORES; i++) if (stack.is(echoCore(i))) return i;
        return -1;
    }

    /**
     * Fused Draconic modifier matrices (#3245): fused at Wyvern (Act 8), Draconic (Act 9) and Chaotic (Act 10)
     * fusion injectors to apply Shielded, Undying and Linked onto Tinkers gear.
     */
    public static final DeferredItem<Item> WYVERN_SHIELD_MATRIX = ITEMS.registerSimpleItem("wyvern_shield_matrix");
    public static final DeferredItem<Item> DRACONIC_SHIELD_MATRIX = ITEMS.registerSimpleItem("draconic_shield_matrix");
    public static final DeferredItem<Item> CHAOTIC_SHIELD_MATRIX = ITEMS.registerSimpleItem("chaotic_shield_matrix");
    public static final DeferredItem<Item> WYVERN_UNDYING_MATRIX = ITEMS.registerSimpleItem("wyvern_undying_matrix");
    public static final DeferredItem<Item> DRACONIC_UNDYING_MATRIX = ITEMS.registerSimpleItem("draconic_undying_matrix");
    public static final DeferredItem<Item> CHAOTIC_UNDYING_MATRIX = ITEMS.registerSimpleItem("chaotic_undying_matrix");
    public static final DeferredItem<Item> WYVERN_LINK_MATRIX = ITEMS.registerSimpleItem("wyvern_link_matrix");
    public static final DeferredItem<Item> DRACONIC_LINK_MATRIX = ITEMS.registerSimpleItem("draconic_link_matrix");
    public static final DeferredItem<Item> CHAOTIC_LINK_MATRIX = ITEMS.registerSimpleItem("chaotic_link_matrix");

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.exile_tinkers"))
            .icon(() -> ToolBuildHandler.buildToolForRendering(WARHAMMER.get(), WARHAMMER_DEFINITION))
            .displayItems((params, out) -> {
                TOOLS.forEach(tool -> ToolBuildHandler.addVariants(out::accept, tool.get(), ""));
                com.cybersicilian.exile_tinkers.vessel.Vessels.fillTab(out::accept);   // wands and staves (#736)
                out.accept(WING_MEMBRANE.get());
                out.accept(GLOAMROOT.get());
                out.accept(STARSTEEL_INGOT.get());
                out.accept(STARSTEEL_NUGGET.get());
                out.accept(STARFORGE_PLATE.get());
                out.accept(ECHO_GLASS.get());
                out.accept(ECHO_CORE_FALL.get());
                out.accept(ECHO_CORE_CHORD.get());
                out.accept(ECHO_CORE_VOICE.get());
                out.accept(WYVERN_SHIELD_MATRIX.get());
                out.accept(DRACONIC_SHIELD_MATRIX.get());
                out.accept(CHAOTIC_SHIELD_MATRIX.get());
                out.accept(WYVERN_UNDYING_MATRIX.get());
                out.accept(DRACONIC_UNDYING_MATRIX.get());
                out.accept(CHAOTIC_UNDYING_MATRIX.get());
                out.accept(WYVERN_LINK_MATRIX.get());
                out.accept(DRACONIC_LINK_MATRIX.get());
                out.accept(CHAOTIC_LINK_MATRIX.get());
                com.cybersicilian.exile_tinkers.molten.MoltenMetals.ALL.forEach(out::accept);
            })
            .build());

    private TinkersItems() {
    }

    /** A tool whose definition is {@code data/exile_tinkers/tinkering/tool_definitions/<name>.json}. */
    private static DeferredItem<ModifiableItem> tool(String name) {
        ToolDefinition definition = ToolDefinition.create(ExileTinkers.id(name));
        return ITEMS.register(name, () -> new ModifiableItem(new Item.Properties().stacksTo(1), definition));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
