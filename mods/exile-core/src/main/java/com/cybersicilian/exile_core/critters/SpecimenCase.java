package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.Systema;
import com.cybersicilian.exile.rules.bestiary.Taxon;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryBook;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The specimen case (#2148): bug collecting's end. A netted insect (Core's {@link NettedCritterItem}, or one of Bok's
 * full butterfly nets) used on the case is pinned on its board and the empty net comes back; a case shows up to
 * {@link #SLOTS} pinned insects, each labelled with its Systema name. An insect is a critter page whose Systema class
 * is Insecta; its family is the Systema's. Pinning a species for the first time pays Curating (the frame's act,
 * {@code exile_core:curate}) and is one bestiary study. A case holding every species of a family (six of a family
 * bigger than a case) is a collection: it pays {@link #COLLECTION} once per player and family, by the family's size,
 * and Curating's XP lifts Collector, its superskill. The case is museum furniture ({@code furniture/specimens.json})
 * and keeps its pins on its item when broken ({@link com.cybersicilian.exile_core.keep.KeepsState}). Every crate wood has
 * its case ({@link #CASES}). Pins are for good:
 * a pinned insect is dead, so it never comes back out.
 */
public final class SpecimenCase {
    /** Pins one case holds: a 3 by 2 board. */
    public static final int SLOTS = 6;
    /** A full family in one case: Curating, by the family's size ({@code act_xp/niche.json}). */
    public static final ResourceLocation COLLECTION = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "insect_collection");
    static final String INSECTA = "Insecta";
    /** Bok's full nets: {@code butterflies:butterfly_net_<species>} and the fireproof ones, each holding one butterfly. */
    static final Pattern BOK_NET = Pattern.compile("(fireproof_)?butterfly_net_([a-z0-9_.-]+)");
    static final String BOK = "butterflies";

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    /** Woods that do not burn, as their crates. */
    private static final Set<String> FIREPROOF = Set.of("crimson", "warped");

    /**
     * One case per crate wood ({@link StorageRegistry#CRATES}, logical completion): oak's is {@code specimen_case}, the
     * id it was first registered with; the rest {@code <wood>_specimen_case} (tools/gen_specimen_cases.py writes their
     * assets, recipes and the {@code exile_core:specimen_cases} tags).
     */
    public static final Map<String, DeferredBlock<SpecimenCaseBlock>> CASES;
    public static final Map<String, DeferredItem<BlockItem>> CASE_ITEMS;

    static {
        Map<String, DeferredBlock<SpecimenCaseBlock>> cases = new LinkedHashMap<>();
        Map<String, DeferredItem<BlockItem>> items = new LinkedHashMap<>();
        for (String wood : StorageRegistry.CRATES.keySet()) {
            BlockBehaviour.Properties props = BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f)
                    .sound(SoundType.WOOD).noOcclusion();
            if (!FIREPROOF.contains(wood)) props = props.ignitedByLava();
            String id = "oak".equals(wood) ? "specimen_case" : wood + "_specimen_case";
            DeferredBlock<SpecimenCaseBlock> block = BLOCKS.registerBlock(id, SpecimenCaseBlock::new, props);
            cases.put(wood, block);
            items.put(wood, ITEMS.registerSimpleBlockItem(block));
        }
        CASES = Collections.unmodifiableMap(cases);
        CASE_ITEMS = Collections.unmodifiableMap(items);
    }

    /** The oak case, the family's first. */
    public static final DeferredBlock<SpecimenCaseBlock> BLOCK = CASES.get("oak");
    public static final DeferredItem<BlockItem> ITEM = CASE_ITEMS.get("oak");
    public static final Supplier<BlockEntityType<SpecimenCaseBlockEntity>> BE = BLOCK_ENTITIES.register("specimen_case",
            () -> BlockEntityType.Builder.of(SpecimenCaseBlockEntity::new,
                    CASES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    /** Family to its species count, rebuilt when the bestiary reloads. */
    private static volatile Map<ResourceLocation, BestiaryEntry> familiesOf = Map.of();
    private static volatile Map<String, Integer> familySizes = Map.of();

    private SpecimenCase() {}

    static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.STORAGE) for (DeferredItem<BlockItem> item : CASE_ITEMS.values()) e.accept(item);
        });
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(SpecimenCaseGameTest.class));
    }

    /** What a held stack holds to pin: the insect's entity id and the empty net to give back. */
    public record Held(ResourceLocation entity, ItemStack net) {}

    /** The insect in a full net, Core's or Bok's; empty for anything else. */
    public static Optional<Held> held(ItemStack stack) {
        NettedCritterItem.Netted netted = stack.get(CritterNet.NETTED.get());
        if (netted != null) {
            ResourceLocation id = ResourceLocation.tryParse(netted.entity().copyTag().getString("id"));
            return id == null ? Optional.empty() : Optional.of(new Held(id, netted.net().copyWithCount(1)));
        }
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!item.getNamespace().equals(BOK)) return Optional.empty();
        Matcher m = BOK_NET.matcher(item.getPath());
        if (!m.matches()) return Optional.empty();
        ResourceLocation entity = ResourceLocation.fromNamespaceAndPath(BOK, m.group(2));
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(entity)) return Optional.empty();   // the burnt net
        ResourceLocation empty = ResourceLocation.fromNamespaceAndPath(BOK, m.group(1) == null ? "butterfly_net" : "fireproof_butterfly_net");
        return Optional.of(new Held(entity, BuiltInRegistries.ITEM.getOptional(empty).map(ItemStack::new).orElse(ItemStack.EMPTY)));
    }

    /** The page an insect counts for (a caterpillar for its butterfly), or empty when it is no insect. */
    static Optional<ResourceLocation> insect(ResourceLocation entity) {
        return BestiaryBook.of(entity).filter(p -> p.kind() == BestiaryEntry.Kind.CRITTER)
                .map(p -> ResourceLocation.parse(p.entity())).filter(p -> family(p).isPresent());
    }

    /**
     * An insect's order and class by the Systema, most specific first ("Lepidoptera", "Insecta"); empty when the
     * creature is no insect. Fishing reads it: any netted insect is bait by its order (fishing/CritterBait).
     */
    public static List<String> insectTaxa(ResourceLocation entity) {
        return insect(entity).map(page -> {
            List<String> lineage = BestiaryBook.systema().lineage(page.toString());
            return List.of(lineage.get(2), lineage.get(1));
        }).orElse(List.of());
    }

    /** An insect page's family, by the Systema; empty for anything not in class Insecta. */
    public static Optional<String> family(ResourceLocation page) {
        List<String> lineage = BestiaryBook.systema().lineage(page.toString());
        return lineage.size() > 4 && INSECTA.equals(lineage.get(1)) ? Optional.of(lineage.get(3)) : Optional.empty();
    }

    /** How many species a family's insect pages hold, as many as count for its collection (no more than a case holds). */
    static int needed(String family) {
        Map<ResourceLocation, BestiaryEntry> pages = BestiaryBook.all();
        if (pages != familiesOf) {
            Systema systema = BestiaryBook.systema();
            Map<String, Set<String>> species = new HashMap<>();
            pages.forEach((id, page) -> {
                if (page.kind() != BestiaryEntry.Kind.CRITTER) return;
                family(id).ifPresent(f -> systema.taxon(id.toString())
                        .ifPresent(t -> species.computeIfAbsent(f, k -> new HashSet<>()).add(t.binomial())));
            });
            Map<String, Integer> sizes = new HashMap<>();
            species.forEach((f, s) -> sizes.put(f, s.size()));
            familySizes = Map.copyOf(sizes);
            familiesOf = pages;
        }
        return Math.min(SLOTS, familySizes.getOrDefault(family, 1));
    }

    /**
     * A full net used on a case: pins its insect if the case has room and lacks that species, and gives the empty net
     * back. Anything else is refused with a why-mark. Returns true when the use was the case's (pinned or refused).
     */
    static boolean pin(ServerPlayer player, InteractionHand hand, BlockPos pos, SpecimenCaseBlockEntity be) {
        ItemStack stack = player.getItemInHand(hand);
        Optional<Held> held = held(stack);
        if (held.isEmpty()) return false;
        Optional<ResourceLocation> page = insect(held.get().entity());
        if (page.isEmpty()) {
            Cue.no(player, pos, Why.WRONG_TOOL);   // only insects are pinned
            return true;
        }
        if (be.holds(page.get())) {
            Cue.no(player, pos, Why.DONE);
            return true;
        }
        if (!be.pin(page.get())) {
            Cue.no(player, pos, Why.FULL);
            return true;
        }
        player.setItemInHand(hand, held.get().net());
        player.level().playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 1.3f);
        Bestiary.study(player, page.get(), 1);   // a pinned insect is looked at closely
        String first = "specimen_pinned:" + BestiaryBook.studyKey(page.get());
        if (BestiaryBook.studyPages(page.get()).stream().noneMatch(id -> ExileXp.of(player).progress().seen("specimen_pinned:" + id))) {
            ExileXp.of(player).progress().first(first);
            NicheActs.credit(player, NicheActs.CURATE, page.get(), 0);
        }
        family(page.get()).ifPresent(f -> collect(player, pos, be, f));
        return true;
    }

    /** Pays a family's collection once per player, when this case holds as many of its species as count. */
    static void collect(ServerPlayer player, BlockPos pos, SpecimenCaseBlockEntity be, String family) {
        int need = needed(family);
        long have = be.pinned().stream().filter(p -> family(p).filter(family::equals).isPresent())
                .map(p -> BestiaryBook.systema().taxon(p.toString()).map(Taxon::binomial).orElse(p.toString())).distinct().count();
        String key = "insect_collection:" + family;
        if (have < need || ExileXp.of(player).progress().seen(key)) return;
        ExileXp.of(player).progress().first(key);
        NicheActs.credit(player, COLLECTION, null, need);
        player.level().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 1.2f);
    }
}
