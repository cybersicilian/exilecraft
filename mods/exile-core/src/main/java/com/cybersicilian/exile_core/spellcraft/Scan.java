package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.chemistry.ElementChart;
import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.ElementChartData;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Scan (#2507, docs/progression/thaumaturgy.md § 1): a lens held up to a block reads what it is made of. Each element
 * of its makeup ({@link MakeupData}) shows as that element's flame colour over the block. The first scan of each
 * distinct thing pays Arcana once, more for rarer things. Scanning writes nothing on the Chart: the colours say which
 * flame to look for, and naming and isolating stay the bench's flame test and the hand's (so their Chemistry firsts
 * still pay). The lenses are the {@link #LENSES} tag: the Focus lens ({@link #FOCUS_LENS}, Act 2, #3344) is in it by
 * data, and another lens joins the same way; no text is shown (feedback is diegetic).
 *
 * <p>The lens also reads the place (thaumaturgy.md § 1: "One lens, one job: reading"). Foul air in the chunk, a
 * factory's smoke and magic's Backlash alike ({@link Backlash}, the one pollution number), shows as dark wisps over
 * the block, more of them the fouler it is ({@link #wisps}). A Resonance seep, sky stone in a Starfall crater
 * ({@link Seeps}), shows what it has left to give today as rising motes of light, none once the day's draw is spent
 * ({@link #motes}).
 */
public final class Scan {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    /** The Focus lens (#3344): a brass-rimmed glass, one to a slot. It has no behaviour of its own; the tag scans. */
    public static final DeferredItem<Item> FOCUS_LENS = ITEMS.registerSimpleItem("focus_lens", new Item.Properties().stacksTo(1));
    /** Items that scan when used on a block. */
    public static final TagKey<Item> LENSES =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "scanning_lenses"));
    /** The progress key of a thing's first scan: {@code scan:minecraft:copper_ore}. */
    static final String FIRST = "scan:";
    /** Arcana for a first scan, times one more than the thing's rarity (common 1, uncommon 2, rare 3, epic 4). */
    public static final double XP = 3;
    /** Air in the chunk below this shows nothing; each {@value #AIR_STEP} past it adds a wisp, to {@value #MOST} at most. */
    public static final double CLEAR_AIR = 4, AIR_STEP = 4;
    public static final int MOST = 12;

    private Scan() {}

    static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(FOCUS_LENS);
        });
        NeoForge.EVENT_BUS.addListener(Scan::onUse);
    }

    /** Before the block's own use: a lens on any block reads it. */
    static void onUse(UseItemOnBlockEvent e) {
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.BLOCK || !e.getItemStack().is(LENSES)) return;
        e.cancelWithResult(ItemInteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (e.getPlayer() instanceof ServerPlayer p && e.getLevel() instanceof ServerLevel level) scan(p, level, e.getPos());
    }

    /** How many wisps the lens shows for {@code air} in the chunk: none in clean air, more the fouler it is. */
    public static int wisps(double air) {
        return air < CLEAR_AIR ? 0 : (int) Math.min(MOST, 1 + Math.floor((air - CLEAR_AIR) / AIR_STEP));
    }

    /** How many motes a seep shows with {@code left} mB still to give today: none when spent, {@value #MOST} when full. */
    public static int motes(int left) {
        return left <= 0 ? 0 : Math.max(1, Math.min(MOST, left * MOST / Seeps.DAILY));
    }

    /** The place's read, shown to {@code p} alone: the chunk's foul air as dark wisps, a seep's day as motes of light. */
    static void place(ServerPlayer p, ServerLevel level, BlockPos pos) {
        double x = pos.getX() + 0.5, y = pos.getY() + 1.1, z = pos.getZ() + 0.5;
        int wisps = wisps(com.cybersicilian.exile_core.pollution.PollutionService.INSTANCE.airAt(level, pos));
        if (wisps > 0) level.sendParticles(p, net.minecraft.core.particles.ParticleTypes.SQUID_INK, true, x, y + 0.6, z, wisps, 0.35, 0.2, 0.35, 0.005);
        if (Seeps.seep(level, pos) instanceof Seeps.Face face) {
            int motes = motes(face.dailyLeft());
            if (motes > 0) level.sendParticles(p, net.minecraft.core.particles.ParticleTypes.GLOW, true, x, y, z, motes, 0.3, 0.3, 0.3, 0.02);
        }
    }

    /** Reads the block at {@code pos} for {@code p}; returns the element symbols shown (empty for an unknown thing). */
    public static List<String> scan(ServerPlayer p, ServerLevel level, BlockPos pos) {
        place(p, level, pos);
        var state = com.cybersicilian.exile_core.matter.MaterialBlocks.exposed(level, pos, level.getBlockState(pos));
        Item item = state.getBlock().asItem();
        boolean blocks = com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED;
        if (item == Items.AIR && !blocks) return List.of();
        var blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        var surface = com.cybersicilian.exile_core.matter.MaterialBlocks.surface(level,pos,state);
        Makeup makeup = blocks ? surface.map(com.cybersicilian.exile.rules.matter.Material::makeup)
                .orElseGet(()->MakeupData.of(blockId)) : MakeupData.of(item);
        if (makeup.isEmpty() && item != Items.AIR) makeup = MakeupData.of(item);
        Progress progress = ExileXp.of(p).progress();
        ElementChart chart = ElementChartData.chart();
        List<String> shown = new ArrayList<>();
        double x = pos.getX() + 0.5, y = pos.getY() + 1.1, z = pos.getZ() + 0.5;
        List<String> constituents = blocks && makeup.isEmpty() ? MakeupData.constituents(blockId) : makeup.elements();
        for (String symbol : constituents) {
            if (chart.element(symbol).isEmpty()) continue;
            shown.add(symbol);
            ElementChartData.Entry entry = ElementChartData.entries().get(symbol);
            if (entry != null) level.sendParticles(p, entry.flame(), true, x, y + 0.15 * shown.size(), z, 6, 0.2, 0.05, 0.2, 0.01);
        }
        if (shown.isEmpty()) return shown;
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.4f);
        String key = FIRST + surface.map(com.cybersicilian.exile.rules.matter.Material::id)
                .orElseGet(()->(item == Items.AIR ? blockId : BuiltInRegistries.ITEM.getKey(item)).toString());
        if (!progress.seen(key)) {
            ExileXp.awardFirst(p, Skill.ARCANA, XP * (1 + item.getDefaultInstance().getRarity().ordinal()), key);
        }
        return shown;
    }
}
