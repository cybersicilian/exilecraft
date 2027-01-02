package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.AlchemyMemory;
import com.cybersicilian.exile.rules.alchemy.AlchemyPotency;
import com.cybersicilian.exile.rules.alchemy.AlchemyRecipeCard;
import com.cybersicilian.exile.rules.alchemy.AlchemyXp;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.RackPayloads;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintTip;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.ui.board.BoardSide;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The Alchemy bench as the apothecary's hub (Ian, 2026-12-03, by card: "Bench is the hub"; docs/workshops.md § The
 * apothecary). The apothecary is the room touching the bench: cauldrons, drying racks and chests, joined by the tags
 * {@code exile_core:workshop/apothecary/*}. Every part adds one thing, and nothing is required:
 * <ul>
 *   <li>a <b>cauldron</b>: the bench stands up the player's remembered brews of its base as recipe cards; a pick
 *       brews it there ({@link AlchemistCauldronBlockEntity#repeat}), a sneaking pick in every fresh cauldron of the
 *       base;</li>
 *   <li><b>chests</b> (the reagent shelves): repeats take what the pack lacks off them, and a brew held at the bench
 *       takes its finishing ingredient off them, picked from a card per finish;</li>
 *   <li>a <b>drying rack</b>: herbs it dried pay Alchemy XP when taken ({@link Apothecary#rackTaken}).</li>
 * </ul>
 * Used with an empty hand and nothing to list, the bench puffs dust at each part it found and shows what it still
 * wants, or, when the room is whole, the parts it has.
 */
public final class ApothecaryBench {
    private ApothecaryBench() {}

    /** Card id prefixes: a remembered brew (its memory key, hex), and a finish (its name). */
    static final String BREW = "brew/", FINISH = "finish/";
    /** The parts a whole apothecary has besides the bench, in the order a missing one is shown. */
    static final List<String> PARTS = List.of(Apothecary.CAULDRON, Apothecary.RACK, WorkshopScanner.STORAGE);
    private static final int MAX_CARDS = 60, MAX_MARKS = 12;

    // ---- The room ----------------------------------------------------------------------------------------------

    /** Every cauldron of the room. */
    static List<AlchemistCauldronBlockEntity> pots(Level level, Workshop.Layout room) {
        List<AlchemistCauldronBlockEntity> out = new ArrayList<>();
        for (Map.Entry<Pos, Set<String>> e : room.blocks().entrySet()) {
            if (!e.getValue().contains(Apothecary.CAULDRON)) continue;
            if (level.getBlockEntity(at(e.getKey())) instanceof AlchemistCauldronBlockEntity be) out.add(be);
        }
        return out;
    }

    /** The cauldrons that can follow a recipe now: filled, and nothing in them yet. */
    static List<AlchemistCauldronBlockEntity> fresh(List<AlchemistCauldronBlockEntity> pots) {
        return pots.stream().filter(be -> be.hasLiquid() && be.fresh()).toList();
    }

    /** What the room still wants, as icons: a cauldron, a drying rack, a chest (a part no mod provides is skipped). */
    static List<ItemStack> missing(Workshop.Layout room) {
        List<ItemStack> out = new ArrayList<>();
        for (String kind : PARTS) if (!room.has(kind)) addIcon(out, kind);
        return out;
    }

    private static void addIcon(List<ItemStack> out, String kind) {
        ItemStack icon = switch (kind) {
            case Apothecary.CAULDRON -> new ItemStack(AlchemyRegistry.CAULDRON_ITEM.get());
            case WorkshopScanner.STORAGE -> new ItemStack(Items.CHEST);
            default -> BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK,
                            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/" + Apothecary.DOMAIN + "/" + kind)))
                    .flatMap(set -> set.stream().findFirst())
                    .map(h -> new ItemStack(h.value().asItem())).orElse(ItemStack.EMPTY);
        };
        if (!icon.isEmpty()) out.add(icon);
    }

    /** A puff of dust at each part the bench found, so the room's reach shows. */
    private static void markParts(ServerPlayer p, Workshop.Layout room) {
        int n = 0;
        for (Map.Entry<Pos, Set<String>> e : room.blocks().entrySet()) {
            if (n >= MAX_MARKS) return;
            if (PARTS.stream().noneMatch(e.getValue()::contains)) continue;
            Cue.mark(p, at(e.getKey()));
            n++;
        }
    }

    // ---- An empty hand: the brews the room can follow -------------------------------------------------------------

    /** The bench used with an empty hand: the brew cards, or what the room still wants. */
    static void use(ServerPlayer p, BlockPos bench) {
        Level level = p.level();
        Workshop.Layout room = Apothecary.room(level, bench);
        markParts(p, room);
        List<AlchemistCauldronBlockEntity> pots = pots(level, room);
        List<RackPayloads.Card> cards = brewCards(p, fresh(pots), Apothecary.shelvesOf(level, room));
        if (!cards.isEmpty()) {
            open(p, bench, cards);
            return;
        }
        List<ItemStack> missing = missing(room);
        if (!missing.isEmpty()) {
            Cue.want(p, bench, missing.toArray(ItemStack[]::new));
            return;
        }
        AlchemistCauldronBlockEntity dry = pots.stream().filter(be -> !be.hasLiquid()).findFirst().orElse(null);
        if (dry != null && fresh(pots).isEmpty()) {
            Cue.want(p, dry.getBlockPos(), new ItemStack(Items.WATER_BUCKET));
            return;
        }
        List<ItemStack> has = new ArrayList<>();
        for (String kind : PARTS) addIcon(has, kind);
        Cue.show(p, bench, has.toArray(ItemStack[]::new));   // the room is whole; nothing remembered to follow yet
    }

    private record Option(RackPayloads.Card card, boolean bookmarked) {}

    /**
     * A card per remembered brew whose base one of {@code pots} holds: bookmarks first, then those whose makings are in
     * the pack or on the shelves (lit), then the rest (dimmed).
     */
    static List<RackPayloads.Card> brewCards(ServerPlayer p, List<AlchemistCauldronBlockEntity> pots, List<IItemHandler> shelves) {
        if (pots.isEmpty()) return List.of();
        Set<Item> present = present(p, shelves);
        List<Option> options = new ArrayList<>();
        for (AlchemyMemory.Recipe r : RememberedBrews.of(p).all()) {
            AlchemyRecipeCard card = null;
            boolean ready = false;
            for (var pot : pots) {
                if (!r.mapId().equals(pot.mapId())) continue;
                var candidate = pot.resolved(p, r.card());
                if (card == null) card = candidate;
                if (pot.canRepeat(p, candidate) && Apothecary.carries(p, AlchemyPlayers.needs(candidate), shelves)) {
                    card = candidate;
                    ready = true;
                    break;
                }
            }
            if (card == null) continue;
            AlchemyPlayers.Needs needs = AlchemyPlayers.needs(card);
            if (needs.unknown() != null) continue;
            List<BoardSide.Cell> cells = new ArrayList<>();
            for (Map.Entry<List<String>, Integer> n : needs.items()) {
                boolean have = p.getAbilities().instabuild
                        || AlchemyPlayers.count(p, n.getKey()) + Apothecary.count(shelves, n.getKey()) >= n.getValue();
                cells.add(BoardSide.cell(stacks(n.getKey()), n.getValue(), present::contains, have));
            }
            ItemStack shown = RecipeCardItem.stack(card);
            options.add(new Option(new RackPayloads.Card(id(BREW + hex(r.key())), shown, ready, Items.AIR,
                    BoardSide.listed(cells, List.of(shown))), r.bookmarked()));
        }
        return options.stream()
                .sorted(Comparator.comparing((Option o) -> !o.bookmarked()).thenComparing(o -> !o.card().ready()))
                .limit(MAX_CARDS).map(Option::card).toList();
    }

    // ---- A brew in hand: the finishes the room can give it ------------------------------------------------------

    /** A brew held at the bench with no finisher in the off hand: a card per finish it can still take. */
    static void openFinishes(ServerPlayer p, BlockPos bench, ItemStack held) {
        List<IItemHandler> shelves = Apothecary.shelvesOf(p.level(), Apothecary.room(p.level(), bench));
        Set<Item> present = present(p, shelves);
        Map<AlchemyFinish, List<String>> finishes = AlchemyTables.finishes();
        List<RackPayloads.Card> ready = new ArrayList<>(), dimmed = new ArrayList<>();
        List<ItemStack> wanted = new ArrayList<>();
        for (AlchemyFinish f : AlchemyFinish.values()) {
            List<String> keys = finishes.get(f);
            ItemStack out = keys == null ? ItemStack.EMPTY : finished(p, held, f);
            if (out.isEmpty()) continue;
            ItemStack[] kinds = stacks(keys);
            if (kinds.length == 0) continue;
            boolean have = source(p, keys, shelves) != null;
            if (!have) wanted.add(kinds[0]);
            RackPayloads.Card card = new RackPayloads.Card(id(FINISH + f.name().toLowerCase(Locale.ROOT)), out, have, Items.AIR,
                    BoardSide.listed(List.of(BoardSide.cell(kinds, 1, present::contains, have)), List.of(out)));
            (have ? ready : dimmed).add(card);
        }
        if (ready.isEmpty() && dimmed.isEmpty()) {
            Cue.no(p, bench, Why.FULL);   // no finish fits: its slots are full, or it is sludge
            return;
        }
        if (ready.isEmpty()) {
            Cue.want(p, bench, wanted.toArray(ItemStack[]::new));   // none of its finishers is in reach
            return;
        }
        ready.addAll(dimmed);
        open(p, bench, ready);
    }

    /**
     * Gives one vial of {@code stack} the finish, paid for by {@code spend} (the finishing ingredient), and trains
     * Alchemy; false (and a knock) when the vial can't take it.
     */
    static boolean finish(ServerPlayer p, BlockPos pos, ItemStack stack, AlchemyFinish finish, Runnable spend) {
        ItemStack one = finished(p, stack, finish);
        if (one.isEmpty()) {
            Cue.no(p, pos, Why.FULL);   // a brew in hand and a finish it can still take
            return false;
        }
        stack.shrink(1);
        int ordinal = BrewItem.brew(one).finishList().size();
        if (p.getRandom().nextDouble() >= AlchemyPlayers.finishSaving(p, ordinal)) spend.run();
        if (!p.getInventory().add(one)) p.drop(one, false);
        ExileXp.award(p, Skill.ALCHEMY, AlchemyXp.finish(AlchemyEffects.CFG));
        p.level().playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 1.2f);
        Cue.done(p.serverLevel(), pos);
        return true;
    }

    /** One vial of {@code stack} with {@code finish} added, or empty when it can't take it. */
    static ItemStack finished(ServerPlayer p, ItemStack stack, AlchemyFinish finish) {
        AlchemyComponents.Brew brew = BrewItem.brew(stack);
        if (brew == null || finish == null) return ItemStack.EMPTY;
        if (AlchemyFinish.canAdd(brew.finishList(), finish, brew.brewKind(), brew.sludge(), com.cybersicilian.exile.rules.alchemy.AlchemySkill.FINISH_SLOTS)
                != AlchemyFinish.Check.OK) return ItemStack.EMPTY;
        List<AlchemyComponents.BrewEffect> effects = new ArrayList<>(brew.effects());
        if (finish == AlchemyFinish.CONCENTRATED) {
            effects.replaceAll(e -> new AlchemyComponents.BrewEffect(e.id(), AlchemyPotency.regrade(e.grade(), 1, AlchemyEffects.CFG), e.accuracy()));
        }
        int max = brew.maxCharges(), charges = brew.charges();
        if (finish == AlchemyFinish.QUICK) {
            max = AlchemyPotency.charges(max, -1);
            charges = Math.min(charges, max);
        } else if (finish == AlchemyFinish.DEEP) {
            max = max + 1;
            charges = charges + 1;
        }
        ItemStack one = stack.copyWithCount(1);
        one.set(AlchemyRegistry.BREW.get(), brew.withFinish(finish, effects, charges, max, AlchemyPlayers.volatileMastery(p)));
        return one;
    }

    // ---- Picks --------------------------------------------------------------------------------------------------

    /** A card picked on the bench's rack; {@code max} (a sneaking pick) repeats a brew in every fresh cauldron. */
    static void pick(ServerPlayer p, BlockPos bench, ResourceLocation id, boolean max) {
        String path = id.getPath();
        if (path.startsWith(BREW)) pickBrew(p, bench, unhex(path.substring(BREW.length())), max);
        else if (path.startsWith(FINISH)) pickFinish(p, bench, path.substring(FINISH.length()));
    }

    static void pickBrew(ServerPlayer p, BlockPos bench, String key, boolean max) {
        AlchemyMemory.Recipe r = RememberedBrews.of(p).get(key).orElse(null);
        List<AlchemistCauldronBlockEntity> pots = r == null ? List.of()
                : fresh(pots(p.level(), Apothecary.room(p.level(), bench))).stream().filter(be -> r.mapId().equals(be.mapId())).toList();
        if (pots.isEmpty()) {
            Cue.no(p, bench, Why.MISSING);   // no fresh cauldron of its base in the room any more
            return;
        }
        int brewed = 0;
        Component firstProblem = null;
        for (AlchemistCauldronBlockEntity pot : pots) {
            Component why = pot.repeat(p, r.card());
            if (why != null) {
                if (firstProblem == null) firstProblem = why;
                continue;
            }
            brewed++;
            AlchemistCauldronBlock.react(p, pot.getBlockPos(), Component.translatable("exile_core.alchemy.card_repeated"));
            if (!max) return;
        }
        if (brewed == 0 && firstProblem != null) AlchemistCauldronBlock.react(p, pots.getFirst().getBlockPos(), firstProblem);
    }

    static void pickFinish(ServerPlayer p, BlockPos bench, String name) {
        AlchemyFinish f;
        try {
            f = AlchemyFinish.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return;
        }
        ItemStack held = p.getMainHandItem();
        List<String> keys = AlchemyTables.finishes().get(f);
        if (!(held.getItem() instanceof BrewItem) || keys == null) {
            Cue.no(p, bench, Why.WRONG_TOOL);
            return;
        }
        Runnable spend = source(p, keys, Apothecary.shelvesOf(p.level(), Apothecary.room(p.level(), bench)));
        if (spend == null) {
            Cue.want(p, bench, stacks(keys));
            return;
        }
        finish(p, bench, held, f, p.getAbilities().instabuild ? () -> {} : spend);
    }

    /** Takes one item matching {@code keys}: from the pack first, then off the shelves; null when none is in reach. */
    @Nullable
    static Runnable source(ServerPlayer p, List<String> keys, List<IItemHandler> shelves) {
        for (List<ItemStack> part : List.of(p.getInventory().items, p.getInventory().offhand)) {
            for (ItemStack s : part) if (!s.isEmpty() && AlchemyTables.matchesAny(s, keys)) return () -> s.shrink(1);
        }
        for (IItemHandler h : shelves) {
            for (int i = 0; i < h.getSlots(); i++) {
                if (!AlchemyTables.matchesAny(h.getStackInSlot(i), keys)) continue;
                int slot = i;
                return () -> h.extractItem(slot, 1, false);
            }
        }
        return null;
    }

    // ---- Helpers ------------------------------------------------------------------------------------------------

    private static void open(ServerPlayer p, BlockPos bench, List<RackPayloads.Card> cards) {
        ToClient.send(p, new RackPayloads.Cards(bench, cards));
        ExileHints.fire(p, "exile_core:board", "rack", HintTip.Where.of(p.level().getBlockState(bench), bench));
    }

    /** The items an alchemy key list names ({@code #tag} or item id), for a slip's cell. */
    static ItemStack[] stacks(List<String> keys) {
        List<ItemStack> out = new ArrayList<>();
        for (String k : keys) {
            if (out.size() >= BoardSide.MOST_OPTIONS) break;
            try {
                if (k.startsWith("#")) {
                    BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(k.substring(1))))
                            .ifPresent(set -> set.stream().limit(BoardSide.MOST_OPTIONS).forEach(h -> out.add(new ItemStack(h))));
                } else {
                    Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(k));
                    if (i != Items.AIR) out.add(new ItemStack(i));
                }
            } catch (RuntimeException e) {
                // a malformed key names nothing
            }
        }
        return out.toArray(ItemStack[]::new);
    }

    /** Every kind of item in the pack and on the shelves. */
    private static Set<Item> present(ServerPlayer p, List<IItemHandler> shelves) {
        Set<Item> out = new HashSet<>();
        for (ItemStack s : p.getInventory().items) if (!s.isEmpty()) out.add(s.getItem());
        for (ItemStack s : p.getInventory().offhand) if (!s.isEmpty()) out.add(s.getItem());
        for (IItemHandler h : shelves) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!s.isEmpty()) out.add(s.getItem());
            }
        }
        return out;
    }

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** A remembered brew's card id ({@link AlchemyMemory.Recipe#key} holds characters an id can't). */
    static ResourceLocation brewId(String key) { return id(BREW + hex(key)); }

    static String hex(String s) { return HexFormat.of().formatHex(s.getBytes(StandardCharsets.UTF_8)); }

    static String unhex(String h) {
        try {
            return new String(HexFormat.of().parseHex(h), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private static BlockPos at(Pos p) { return new BlockPos(p.x(), p.y(), p.z()); }
}
