package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.smelting.SmeltingRegistry;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Vanilla workstations the pack cuts but the world still places: village and ruin furnaces
 * (docs/progression/vanilla-rework.md s1-2), village smokers (the smoking station smokes, #2409), stonecutters and
 * looms (Chipped's tables do their work, #2411, #2413), cartography tables (a desk is the survey desk, #2414), grindstones and fletching tables (salvage and arrows on an
 * assembly bench, #2415), anvils and smithing tables (the pack's iron anvil forges; repair and renaming are done at
 * the gunsmith's vise, trims on a bench, #2410), the Tinkers modifier worktable (its work is done by hand at the
 * gunsmith's vise, #2560), the Tinker Station and the Tinkers anvils (tools and armour are put together on a bench,
 * and repair, modifiers, part swaps and names are struck in at the vise, #2559; they stay assembly benches and forging
 * anvils, whose hand work runs before this), the Tinkers Part Builder (parts are knapped, whittled, carved and cut by
 * hand, #2574), crafting tables and the Tinkers crafting station
 * (the crafting stump is the grid), enchanting tables (the arcana bench enchants, #2416), Apotheosis's gem
 * cutting table (gems are cut on the lapidary wheel, #683) and the brewing stands of
 * churches, igloos and End ships
 * (brewing is Exile Core alchemy). Placed ones stay as decor and job sites, but they never open (this), never work
 * ({@code mixin.RetiredFurnaceMixin}, {@code mixin.RetiredBrewingStandMixin}, so a funnel can't feed one either), and
 * using one shows where the work went. A station is retired by its block tag, so another mod's variant joins by tag.
 */
public final class RetiredStations {
    /** Brewing stands that never brew again. */
    public static final TagKey<Block> BREWING = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_brewing_stands"));

    /** Smokers that never smoke again: Let's Do Smoker's smoking station does the work (#2409). */
    public static final TagKey<Block> SMOKERS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_smokers"));

    /** Stonecutters that never cut again: the mason table's sides do (#2411). */
    public static final TagKey<Block> STONECUTTERS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_stonecutters"));

    /** Looms that never weave again: the loom table's sides do (#2413). */
    public static final TagKey<Block> LOOMS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_looms"));

    /** Cartography tables that never open again: a desk's sides are the survey desk (#2414). */
    public static final TagKey<Block> CARTOGRAPHY = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_cartography_tables"));

    /** Grindstones that never turn again: salvage is assembly backwards on a bench (#2415). */
    public static final TagKey<Block> GRINDSTONES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_grindstones"));

    /** Fletching tables that never fletch again: arrows are laid on a bench, and the fletcher works the arrow rack (#2415). */
    public static final TagKey<Block> FLETCHING = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_fletching_tables"));

    /**
     * Anvils that never open again: the iron anvil forges, and the gunsmith's vise repairs, renames and seats, strips
     * and extracts modifiers (#2410, #2559, #2560).
     */
    public static final TagKey<Block> ANVILS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_anvils"));

    /**
     * Tinkers modifier worktables that never open again: the gunsmith's vise runs their recipes by hand (strip, extract,
     * books to crystals; #2560).
     */
    public static final TagKey<Block> MODIFIER_WORKTABLES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_modifier_worktables"));

    /** Smithing tables that never open again: trims are laid on a bench, upgrades are struck in at the vise (#2410, #2559). */
    public static final TagKey<Block> SMITHING = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_smithing_tables"));

    /**
     * The Tinker Station and the Tinkers and scorched anvils, whose menu never opens again (#2559): tools and armour are
     * put together on them as on any assembly bench, and the gunsmith's vise repairs, seats modifiers, swaps parts and
     * engraves names. Sneak-use with a part still lays it, and hot metal still lies on an anvil to be forged.
     */
    public static final TagKey<Block> TINKER_STATIONS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_tinker_stations"));

    /**
     * Tinkers Part Builders that never open again: every part is knapped from stone or glass, whittled from wood,
     * carved from bone and shell, or cut from leather, string, vines and feathers with a knife on any block's top
     * (#2560, #2574); sand casts are pressed on a casting table.
     */
    public static final TagKey<Block> PART_BUILDERS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_part_builders"));

    /**
     * Crafting tables, the Tinkers crafting station included, that never open again: the crafting stump is the grid
     * (its recipe is cut and structures rewrite tables to it; Ian, 2026-12-06: "remove unnecessary menus").
     */
    public static final TagKey<Block> CRAFTING = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_crafting_tables"));

    /** Enchanting tables that never open again: the arcana bench takes lapis and enchants (#2416). */
    public static final TagKey<Block> ENCHANTING = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_enchanting_tables"));

    /** Gem cutting tables that never open again: gems are cut and raised by hand on the lapidary wheel (#683). */
    public static final TagKey<Block> GEM_CUTTERS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_gem_cutting_tables"));

    /** A retired kind: its blocks, and the stations that do its work now (shown as a cue). */
    private record Retired(TagKey<Block> blocks, Supplier<List<ItemLike>> where) {}

    private static final List<Retired> ALL = List.of(
            new Retired(SmeltingRegistry.RETIRED,
                    () -> List.of(PotteryRegistry.KILN_HATCH.get(), SmeltingRegistry.BLAST_FURNACE.get())),
            new Retired(BREWING, () -> List.of(AlchemyRegistry.BENCH.get(), AlchemyRegistry.CAULDRON.get())),
            new Retired(SMOKERS, RetiredStations::smokingStation),
            new Retired(STONECUTTERS, () -> named("chipped", "mason_table")),
            new Retired(LOOMS, () -> named("chipped", "loom_table")),
            new Retired(CARTOGRAPHY, () -> named("handcrafted", "oak_desk")),
            new Retired(GRINDSTONES, RetiredStations::assemblyBenches),
            new Retired(FLETCHING, RetiredStations::assemblyBenches),
            new Retired(ANVILS, () -> named("exile_tinkers", "gunsmith_vise")),
            new Retired(MODIFIER_WORKTABLES, () -> named("exile_tinkers", "gunsmith_vise")),
            new Retired(SMITHING, () -> both(named("exile_core", "oak_crafting_stump"), named("exile_tinkers", "gunsmith_vise"))),
            new Retired(TINKER_STATIONS, () -> both(named("exile_core", "oak_crafting_stump"), named("exile_tinkers", "gunsmith_vise"))),
            new Retired(PART_BUILDERS, () -> both(named("minecraft", "stick"), named("tconstruct", "small_blade"))),
            new Retired(CRAFTING, () -> named("exile_core", "oak_crafting_stump")),
            new Retired(ENCHANTING, () -> named("exile_core", "arcana_bench")),
            new Retired(GEM_CUTTERS, () -> named("exile_tinkers", "lapidary_wheel")));

    private RetiredStations() {}

    /** The item of that id, or nothing when its mod isn't loaded (then the kind is not retired: nothing does its work). */
    private static List<ItemLike> named(String ns, String path) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(ns, path)).map(i -> List.<ItemLike>of(i)).orElse(List.of());
    }

    /** Both lists, or nothing when either is missing (half a hint points nowhere useful). */
    private static List<ItemLike> both(List<ItemLike> a, List<ItemLike> b) {
        return a.isEmpty() || b.isEmpty() ? List.of() : java.util.stream.Stream.concat(a.stream(), b.stream()).toList();
    }

    /**
     * Where salvage and arrows went (#2415): an assembly bench, shown as the first one a player has (a crafting stump)
     * and the Tinker Station, so the ghost reads as "a bench" rather than one particular block.
     */
    private static List<ItemLike> assemblyBenches() {
        return both(named("exile_core", "oak_crafting_stump"), named("tconstruct", "tinker_station"));
    }

    /** The smoking station where Let's Do Smoker is loaded, else the Cook's table. */
    private static List<ItemLike> smokingStation() {
        return List.of(BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("smoker", "smoking_station"))
                .<ItemLike>map(i -> i).orElseGet(ExileFood.COOKS_TABLE_ITEM::get));
    }

    /**
     * Low, so hand work on a retired block runs first and takes the use (a part laid on the Tinker Station, hot metal on
     * a Tinkers anvil); what is left would open the menu, and this stops it.
     */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, RetiredStations::onUse);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        BlockState state = e.getLevel().getBlockState(e.getPos());
        Retired kind = kindOf(state);
        if (kind == null) return;
        if (e.getEntity().isShiftKeyDown() && !e.getItemStack().isEmpty()) return; // placing a block against it
        if (e.getEntity() instanceof ServerPlayer player) {
            Cue.want(player, e.getPos(), kind.where().get().toArray(ItemLike[]::new));
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static Retired kindOf(BlockState state) {
        for (Retired r : ALL) if (state.is(r.blocks()) && !r.where().get().isEmpty()) return r;
        return null;
    }

    /** Whether a station's block entity in this state may work (the mixins' question). */
    public static boolean retired(BlockState state) {
        return kindOf(state) != null;
    }
}
