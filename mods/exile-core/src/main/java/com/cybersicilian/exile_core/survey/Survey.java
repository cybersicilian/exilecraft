package com.cybersicilian.exile_core.survey;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile.rules.survey.SurveyRules;
import com.cybersicilian.exile.rules.survey.SurveyRules.Layer;
import com.cybersicilian.exile.rules.survey.SurveyRules.SurveyConfig;
import com.cybersicilian.exile.rules.survey.SurveyRules.Tool;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.Fused;
import com.cybersicilian.exile_core.config.RecordConfig;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The survey tools and what a map drawn now would show (design bible: Combat skills, the bestiary and the map). A tool
 * counts when every one of its parts is carried or worn: each part is an item tag
 * ({@code exile_core:survey/<part>}), so other mods' compasses or charts can join by tag. Levels are in
 * {@code config/exile_core-survey.toml}. Exile Wilderness's map ink reads {@link #layers}; the instrument roll (F3) and
 * the compass bar read {@link #instruments}. {@code /exile survey} shows a player's layers and what opens next.
 */
public final class Survey {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final RecordConfig<SurveyConfig> SETTINGS =
            new RecordConfig<>(SurveyConfig.class, SurveyConfig.DEFAULTS, "exile_core-survey.toml", "survey");

    /** Act 1: the brass compass and survey chain; Act 3 the sextant; Act 6 the theodolite; Act 8 the star chart. */
    public static final DeferredItem<Item> BRASS_COMPASS = ITEMS.registerSimpleItem("brass_compass", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> SURVEY_CHAIN = ITEMS.registerSimpleItem("survey_chain", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> SEXTANT = ITEMS.registerSimpleItem("sextant", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> THEODOLITE = ITEMS.registerSimpleItem("resonance_theodolite", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> STAR_CHART = ITEMS.registerSimpleItem("star_chart", new Item.Properties().stacksTo(1));

    /** Maps that a traveller can consult, independent of the paper and charcoal used to survey. */
    public static final TagKey<Item> MAPS = part("maps");

    /** The tag parts each tool needs, all of them. */
    static final Map<Tool, List<TagKey<Item>>> PARTS = Map.of(
            Tool.CHARCOAL_AND_PAPER, List.of(part("charcoal"), part("paper")),
            Tool.COMPASS_AND_CHAIN, List.of(part("compass"), part("chain")),
            Tool.SEXTANT, List.of(part("sextant")),
            Tool.THEODOLITE, List.of(part("theodolite")),
            Tool.STAR_CHART, List.of(part("star_chart")));

    /** The GPS is a combination (watch and depth meter), so it is known by name, not by item. */
    private static final ResourceLocation GPS = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "combo/gps");

    /** The instruments the roll and the bar read; a fused accessory counts as each of its parts. */
    private static final Map<Instrument, Predicate<ItemStack>> INSTRUMENTS = Map.of(
            Instrument.COMPASS, tagged("compass"),
            Instrument.WATCH, tagged("watch"),
            Instrument.DEPTH, tagged("depth"),
            Instrument.SEXTANT, tagged("sextant"),
            Instrument.THEODOLITE, tagged("theodolite"),
            Instrument.STAR_CHART, tagged("star_chart"),
            Instrument.GPS, s -> GPS.equals(Fused.identity(s)));

    private static BiPredicate<LivingEntity, Predicate<ItemStack>> worn = (e, p) -> false;

    private Survey() {}

    /** Where worn accessories are found (Curios, when it is here). */
    public static void provideWorn(BiPredicate<LivingEntity, Predicate<ItemStack>> source) { worn = source; }

    private static Predicate<ItemStack> tagged(String name) {
        TagKey<Item> tag = part(name);
        return s -> s.is(tag);
    }

    private static boolean has(ItemStack stack, Predicate<ItemStack> test) {
        if (stack.isEmpty()) return false;
        if (test.test(stack)) return true;
        for (ItemStack part : Fused.partsOf(stack)) if (has(part, test)) return true;
        return false;
    }

    /** Whether a player carries or wears an instrument, alone or fused into something. Works on either side. */
    public static boolean carries(Player player, Instrument instrument) {
        if (player.level().isClientSide()) return clientInstruments(player).contains(instrument);
        return scan(player, instrument);
    }

    private static boolean scan(Player player, Instrument instrument) {
        Predicate<ItemStack> any = s -> has(s, INSTRUMENTS.get(instrument));
        return player.getInventory().hasAnyMatching(any) || worn.test(player, any);
    }

    /** Every instrument a player carries or wears (read-only on the client). */
    public static Set<Instrument> instruments(Player player) {
        if (player.level().isClientSide()) return clientInstruments(player);
        return scanAll(player);
    }

    private static final boolean SINGLE_PASS = Boolean.parseBoolean(
            System.getProperty("exilecraft.optimize.instrumentScan", "true"));

    private static final Instrument[] ALL = Instrument.values();

    private static boolean collect(ItemStack stack, Set<Instrument> found) {
        if (stack.isEmpty()) return false;
        for (Instrument instrument : ALL) {
            if (!found.contains(instrument) && INSTRUMENTS.get(instrument).test(stack)) found.add(instrument);
        }
        if (found.size() == INSTRUMENTS.size()) return true;
        for (ItemStack part : Fused.partsOf(stack)) if (collect(part, found)) return true;
        return false;
    }

    private static Set<Instrument> scanAll(Player player) {
        Set<Instrument> out = EnumSet.noneOf(Instrument.class);
        if (SINGLE_PASS && player.level().isClientSide()) {
            // Stop only once every instrument is accounted for. This capturing predicate
            // bypasses the stateless Curios query cache and sees only active worn slots.
            Predicate<ItemStack> complete = stack -> collect(stack, out);
            if (!player.getInventory().hasAnyMatching(complete)) worn.test(player, complete);
            return out;
        }
        for (Instrument i : Instrument.values()) if (scan(player, i)) out.add(i);
        return out;
    }

    /**
     * The client's answer, worked out once a game tick: the compass bar, the minimap and the instrument roll each asked
     * several times a frame, and each ask walked the inventory and the worn slots (FPS pass, 4 Dec). Client thread only.
     */
    private static java.lang.ref.WeakReference<Player> clientFor = new java.lang.ref.WeakReference<>(null);   // weak: never keeps a left world
    private static long clientTick = Long.MIN_VALUE;
    private static Set<Instrument> clientSet = Set.of();

    private static Set<Instrument> clientInstruments(Player player) {
        long tick = player.level().getGameTime();
        if (player != clientFor.get() || tick != clientTick) {
            clientSet = java.util.Collections.unmodifiableSet(scanAll(player));
            if (clientFor.get() != player) clientFor = new java.lang.ref.WeakReference<>(player);
            clientTick = tick;
        }
        return clientSet;
    }

    /** Whether a player carries or wears any item matching {@code tag}, alone or fused into a combination (#2949). */
    public static boolean carriesTag(Player player, TagKey<Item> tag) {
        Predicate<ItemStack> any = s -> has(s, stack -> stack.is(tag));
        return player.getInventory().hasAnyMatching(any) || worn.test(player, any);
    }

    static TagKey<Item> part(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "survey/" + name));
    }

    public static void init(IEventBus modBus, ModContainer container) {
        ITEMS.register(modBus);
        SETTINGS.register(container, modBus);
        SurveySync.init(modBus);
        InstrumentReadings.init(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.TRAVEL) {
                for (DeferredItem<Item> i : List.of(BRASS_COMPASS, SURVEY_CHAIN, SEXTANT, THEODOLITE, STAR_CHART)) e.accept(i.get());
            }
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> register(e.getDispatcher()));
    }

    /** The survey tools the player carries or wears. */
    public static Set<Tool> carried(Player player) {
        Inventory inv = player.getInventory();
        Set<Tool> out = EnumSet.noneOf(Tool.class);
        PARTS.forEach((tool, parts) -> {
            if (parts.stream().allMatch(tag -> inv.hasAnyMatching(s -> s.is(tag)) || worn.test(player, s -> s.is(tag)))) out.add(tool);
        });
        return out;
    }

    /** The layers a map this player draws now shows. */
    public static Set<Layer> layers(ServerPlayer player) {
        return SurveyRules.layers(ExileXp.of(player).level(Skill.EXPLORATION), carried(player), SETTINGS.get());
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("exile").then(Commands.literal("survey").executes(Survey::show)));
    }

    private static int show(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        int level = ExileXp.of(p).level(Skill.EXPLORATION);
        Set<Tool> tools = carried(p);
        StringBuilder sb = new StringBuilder("Exploration ").append(level).append(", map shows ").append(layers(p));
        SurveyRules.next(level, tools, SETTINGS.get()).ifPresent(l -> sb.append("; next: ").append(l.id())
                .append(" at Exploration ").append(SETTINGS.get().level(l))
                .append(tools.contains(l.tool) ? "" : " with the " + l.tool.id()));
        c.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }
}
