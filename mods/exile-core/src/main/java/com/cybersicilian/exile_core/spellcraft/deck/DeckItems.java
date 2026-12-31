package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile.rules.spellcraft.Check;
import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The deck's items and the data they carry (docs/progression/spellcraft.md, Cards and decks). The test wand holds its
 * cards in vanilla's {@code minecraft:container} component and its place in the deck in {@link #STATE}; a deck card is
 * one item whose kind is {@link #KIND}; a logic card carries its check in {@link #LOGIC}; a found card's charges are {@link #CHARGES}. Neither item is in a creative tab
 * or a recipe: they are the test vessel until Exile Tinkers' wands and the card sources land (#552's follow-ups).
 */
public final class DeckItems {
    private DeckItems() {}

    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** Where a wand is in its deck: the next card, how many times round, and the seed an unstable wand shuffles by. */
    public record State(int cursor, int cycle, long seed) {
        public static final State TOP = new State(0, 0, 0);
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("cursor").forGetter(State::cursor),
                Codec.INT.fieldOf("cycle").forGetter(State::cycle),
                Codec.LONG.fieldOf("seed").forGetter(State::seed)).apply(i, State::new));
        static final StreamCodec<ByteBuf, State> STREAM = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, State::cursor, ByteBufCodecs.VAR_INT, State::cycle,
                ByteBufCodecs.VAR_LONG, State::seed, State::new);
    }

    static final Codec<DeckCard> KIND_CODEC = Codec.STRING.xmap(
            s -> DeckCard.valueOf(s.toUpperCase(Locale.ROOT)), k -> k.name().toLowerCase(Locale.ROOT));
    static final Codec<Casting.Charges> CHARGES_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("left").forGetter(Casting.Charges::left),
            Codec.INT.fieldOf("max").forGetter(Casting.Charges::max)).apply(i, Casting.Charges::new));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<State>> STATE =
            COMPONENTS.registerComponentType("deck_state", b -> b.persistent(State.CODEC).networkSynchronized(State.STREAM));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DeckCard>> KIND =
            COMPONENTS.registerComponentType("deck_card", b -> b.persistent(KIND_CODEC)
                    .networkSynchronized(ByteBufCodecs.VAR_INT.map(i -> DeckCard.values()[i], DeckCard::ordinal)));
    static final Codec<LogicCard> LOGIC_CODEC = RecordCodecBuilder.create(i -> i.group(
            enumCodec(LogicCard.Kind.class).fieldOf("kind").forGetter(LogicCard::kind),
            enumCodec(Check.class).fieldOf("check").forGetter(LogicCard::check),
            Codec.BOOL.fieldOf("inverted").forGetter(LogicCard::inverted),
            Codec.INT.fieldOf("count").forGetter(LogicCard::count)).apply(i, LogicCard::new));
    static final StreamCodec<ByteBuf, LogicCard> LOGIC_STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(i -> LogicCard.Kind.values()[i], LogicCard.Kind::ordinal), LogicCard::kind,
            ByteBufCodecs.VAR_INT.map(i -> Check.values()[i], Check::ordinal), LogicCard::check,
            ByteBufCodecs.BOOL, LogicCard::inverted, ByteBufCodecs.VAR_INT, LogicCard::count, LogicCard::new);

    /** An enum as its lower-case name. */
    static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
        return Codec.STRING.xmap(s -> Enum.valueOf(type, s.toUpperCase(Locale.ROOT)), e -> e.name().toLowerCase(Locale.ROOT));
    }

    /** A logic card's kind, check, setting and count (#1477). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LogicCard>> LOGIC =
            COMPONENTS.registerComponentType("logic_card", b -> b.persistent(LOGIC_CODEC).networkSynchronized(LOGIC_STREAM));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Casting.Charges>> CHARGES =
            COMPONENTS.registerComponentType("card_charges", b -> b.persistent(CHARGES_CODEC).networkSynchronized(
                    StreamCodec.composite(ByteBufCodecs.VAR_INT, Casting.Charges::left,
                            ByteBufCodecs.VAR_INT, Casting.Charges::max, Casting.Charges::new)));

    /**
     * A tome's card pages (#735): the cards set on its pages that the tome's own mod cannot hold (an Ars sentence in an
     * Iron's spellbook), by page place, with empty stacks at the places not used. Read and written by {@link Tomes}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> PAGES =
            COMPONENTS.registerComponentType("tome_pages", b -> b.persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC));

    public static final DeferredItem<SpellWand> WAND = ITEMS.registerItem("test_wand", SpellWand::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).component(
                    net.minecraft.core.component.DataComponents.CONTAINER, ItemContainerContents.EMPTY));
    public static final DeferredItem<DeckCardItem> DECK_CARD = ITEMS.registerItem("deck_card", DeckCardItem::new,
            new Item.Properties().stacksTo(16));

    public static final DeferredItem<LogicCardItem> LOGIC_CARD = ITEMS.registerItem("logic_card", LogicCardItem::new,
            new Item.Properties().stacksTo(16));

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        LogicChoice.init(modBus);
    }

    /** A deck card of this kind. */
    public static ItemStack deckCard(DeckCard kind) {
        ItemStack s = new ItemStack(DECK_CARD.get());
        s.set(KIND.get(), kind);
        return s;
    }

    /** A blank logic card of this kind: Foe, plain, and Repeat at two. */
    public static ItemStack logicCard(LogicCard card) {
        ItemStack s = new ItemStack(LOGIC_CARD.get());
        s.set(LOGIC.get(), card);
        return s;
    }

    /** One item for every deck card; its kind names it ("Twin cast card") and says what it does. */
    public static final class DeckCardItem extends Item {
        public DeckCardItem(Properties p) { super(p); }

        @Override
        public Component getName(ItemStack stack) {
            DeckCard k = stack.get(KIND.get());
            return k == null ? super.getName(stack) : Component.translatable("item.exile_core.deck_card." + id(k));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            DeckCard k = stack.get(KIND.get());
            if (k != null) lines.add(Component.translatable("item.exile_core.deck_card." + id(k) + ".desc")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }

        static String id(DeckCard k) { return k.name().toLowerCase(Locale.ROOT); }
    }
}
