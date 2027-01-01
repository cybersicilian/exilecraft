package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.chemistry.ShardBath;
import java.util.Optional;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import java.util.function.Consumer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.materials.IMaterialRegistry;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolDataComponents;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;

/**
 * Wands and staves (docs/progression/spellcraft.md, Vessels; #736): two Tinkers tool types built from a focus crystal,
 * a shaft and a binding, whose materials carry {@link VesselStats}. Using one plays its deck through Exile Core's
 * {@code DeckRuntime} with the stats its parts give ({@link #stats}); its cards are laid at an Arcana bench. The wand
 * and the staff share the three parts; a staff holds a longer deck in two hands ({@link Vessel#assemble}).
 */
public final class Vessels {
    private Vessels() {}

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(net.minecraft.core.registries.Registries.DATA_COMPONENT_TYPE, ExileTinkers.MODID);

    /**
     * A found vessel not yet dealt its deck (#2403): Apotheosis' affix loot entries carry it, and the first tick in a
     * player's inventory rolls the deck from that player's act ({@link #rollDeck}) and takes the mark off.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> FOUND_DECK =
            COMPONENTS.registerComponentType("found_deck",
                    b -> b.persistent(Codec.unit(Unit.INSTANCE)).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    public static final DeferredItem<ToolPartItem> FOCUS_CRYSTAL = part("focus_crystal", VesselStats.Crystal.ID);
    public static final DeferredItem<ToolPartItem> WAND_SHAFT = part("wand_shaft", VesselStats.Shaft.ID);
    public static final DeferredItem<ToolPartItem> WAND_BINDING = part("wand_binding", VesselStats.Binding.ID);
    public static final List<DeferredItem<ToolPartItem>> PARTS = List.of(FOCUS_CRYSTAL, WAND_SHAFT, WAND_BINDING);

    public static final ToolDefinition WAND_DEFINITION = ToolDefinition.create(ExileTinkers.id("wand"));
    public static final ToolDefinition STAFF_DEFINITION = ToolDefinition.create(ExileTinkers.id("staff"));
    public static final DeferredItem<VesselItem> WAND = ITEMS.register("wand",
            () -> new VesselItem(new Item.Properties().stacksTo(1), WAND_DEFINITION, false));
    public static final DeferredItem<VesselItem> STAFF = ITEMS.register("staff",
            () -> new VesselItem(new Item.Properties().stacksTo(1), STAFF_DEFINITION, true));

    private static DeferredItem<ToolPartItem> part(String name, MaterialStatsId stat) {
        return ITEMS.register(name, () -> new ToolPartItem(new Item.Properties(), stat));
    }

    public static void register(IEventBus modBus) {
        WandFittings.register(ITEMS,COMPONENTS);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() ->
                VesselStats.TYPES.forEach(MaterialRegistry.getInstance()::registerStatType)));
    }

    /** The creative tab's vessels: each part in every material that has its stats, then the two tools. */
    public static void fillTab(Consumer<ItemStack> out) {
        PARTS.forEach(p -> p.get().addVariants(out, ""));
        for (var part:com.cybersicilian.exile.rules.spellcraft.WandParts.Part.values()) out.accept(WandFittings.item(part));
        ToolBuildHandler.addVariants(out, WAND.get(), "");
        ToolBuildHandler.addVariants(out, STAFF.get(), "");
    }

    /**
     * Deals a found vessel its deck (#2403): one card up to its crystal's capacity, rolled at {@code finder}'s act, then
     * the {@link #FOUND_DECK} mark comes off whatever was dealt (a deck may come back short, or empty without Iron's).
     */
    public static void rollDeck(ItemStack stack, ServerPlayer finder) {
        stack.remove(FOUND_DECK.get());
        if (!DeckRuntime.cards(stack).isEmpty()) return;
        Vessel.Stats s = stats(stack, stack.getItem() instanceof VesselItem v && v.staff());
        int act = Acts.of(finder);
        DeckRuntime.store(stack, DeckRuntime.roll(s, act, finder.getRandom(), Vessel.foundCount(s, finder.getRandom().nextInt())));
    }

    /**
     * A built vessel's casting stats, from its parts' materials (a part whose material lacks the stat reads the stat
     * type's default). Assembled as a staff when {@code staff}; an Unstable part shuffles the deck (#2401).
     */
    public static Vessel.Stats stats(ItemStack stack, boolean staff) {
        return WandFittings.frame(stack,staff).stats();
    }

    /** Reading a fresh vessel must not initialize its tool data or invalidate a pending equipment request. */
    static ToolStack readTool(ItemStack stack) {
        return ToolDataComponents.getTag(stack) == null ? ToolStack.copyFrom(stack) : ToolStack.from(stack);
    }

    static Vessel.Stats cut(ItemStack stack, boolean staff) {
        ToolStack tool = readTool(stack);
        List<MaterialStatsId> slots = ToolMaterialHook.stats(tool.getDefinition());
        MaterialNBT materials = tool.getMaterials();
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        VesselStats.Crystal crystal = VesselStats.Crystal.TYPE.getDefaultStats();
        VesselStats.Shaft shaft = VesselStats.Shaft.TYPE.getDefaultStats();
        VesselStats.Binding binding = VesselStats.Binding.TYPE.getDefaultStats();
        for (int i = 0; i < slots.size() && i < materials.size(); i++) {
            MaterialStatsId slot = slots.get(i);
            MaterialId material = materials.get(i).getId();
            if (slot.equals(VesselStats.Crystal.ID)) crystal = registry.getStatsOrDefault(material, slot);
            else if (slot.equals(VesselStats.Shaft.ID)) shaft = registry.getStatsOrDefault(material, slot);
            else if (slot.equals(VesselStats.Binding.ID)) binding = registry.getStatsOrDefault(material, slot);
        }
        // a crystal cut from a doped shard takes the one school its salt tuned it to (the shard bath, #1123)
        Vessel.Crystal cut = crystal.toRules();
        Optional<School> tuned = ShardBath.school(stack);
        if (tuned.isPresent()) {
            cut = new Vessel.Crystal(cut.capacity(), cut.draw(), java.util.EnumSet.of(tuned.get()));
        }
        return Vessel.assemble(cut, shaft.toRules(), binding.toRules(), staff,
                VesselTraits.has(stack, VesselTraits.UNSTABLE));
    }
}
