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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/**
 * Scan (#2507, docs/progression/thaumaturgy.md § 1): a lens held up to a block reads what it is made of. Each element
 * of its makeup ({@link MakeupData}) shows as that element's flame colour over the block. The first scan of each
 * distinct thing pays Arcana once, more for rarer things. Scanning writes nothing on the Chart: the colours say which
 * flame to look for, and naming and isolating stay the bench's flame test and the hand's (so their Chemistry firsts
 * still pay). The lenses are the {@link #LENSES} tag, so the Focus lens (Act 2) joins by data when its
 * item lands; no text is shown (feedback is diegetic).
 */
public final class Scan {
    /** Items that scan when used on a block. */
    public static final TagKey<Item> LENSES =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "scanning_lenses"));
    /** The progress key of a thing's first scan: {@code scan:minecraft:copper_ore}. */
    static final String FIRST = "scan:";
    /** Arcana for a first scan, times one more than the thing's rarity (common 1, uncommon 2, rare 3, epic 4). */
    public static final double XP = 3;

    private Scan() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Scan::onUse);
    }

    /** Before the block's own use: a lens on any block reads it. */
    static void onUse(UseItemOnBlockEvent e) {
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.BLOCK || !e.getItemStack().is(LENSES)) return;
        e.cancelWithResult(ItemInteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (e.getPlayer() instanceof ServerPlayer p && e.getLevel() instanceof ServerLevel level) scan(p, level, e.getPos());
    }

    /** Reads the block at {@code pos} for {@code p}; returns the element symbols shown (empty for an unknown thing). */
    public static List<String> scan(ServerPlayer p, ServerLevel level, BlockPos pos) {
        Item item = level.getBlockState(pos).getBlock().asItem();
        if (item == Items.AIR) return List.of();
        Makeup makeup = MakeupData.of(item);
        Progress progress = ExileXp.of(p).progress();
        ElementChart chart = ElementChartData.chart();
        List<String> shown = new ArrayList<>();
        double x = pos.getX() + 0.5, y = pos.getY() + 1.1, z = pos.getZ() + 0.5;
        for (String symbol : makeup.elements()) {
            if (chart.element(symbol).isEmpty()) continue;
            shown.add(symbol);
            ElementChartData.Entry entry = ElementChartData.entries().get(symbol);
            if (entry != null) level.sendParticles(p, entry.flame(), true, x, y + 0.15 * shown.size(), z, 6, 0.2, 0.05, 0.2, 0.01);
        }
        if (shown.isEmpty()) return shown;
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.4f);
        String key = FIRST + BuiltInRegistries.ITEM.getKey(item);
        if (!progress.seen(key)) {
            ExileXp.awardFirst(p, Skill.ARCANA, XP * (1 + item.getDefaultInstance().getRarity().ordinal()), key);
        }
        return shown;
    }
}
