package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.chemistry.ElementChart;
import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Chemistry's Make perks (#1819):
 * <ul>
 *   <li><b>Streak Reader</b> ({@code chemistry.streak_reader}): rub a mineral or ore on a smooth stone, quartz,
 *       calcite, or white terracotta surface to record its main element on the Chart without heat or acid.</li>
 *   <li><b>Nose for It</b> ({@code chemistry.nose_for_it}): a flame test at the hearth reveals every element in the
 *       item's makeup ({@link MakeupData}), not only its main element.</li>
 *   <li><b>Assay Grade</b> ({@code chemistry.assay_grade}): metals refined by hand (crafted or smelted ingots, dusts,
 *       nuggets) carry +1 purity grade ({@link #ASSAY_GRADE_KEY}).</li>
 *   <li><b>Flash Test</b> ({@code chemistry.flash_test}): burn a pinch of powder on a torch, campfire, or lit hearth
 *       (sneaking) to read and stamp its grade via flame flash and gauge.</li>
 * </ul>
 */
public final class ChemistryPerks {
    public static final String STREAK_READER = "chemistry.streak_reader",
            NOSE_FOR_IT = "chemistry.nose_for_it",
            ASSAY_GRADE = "chemistry.assay_grade",
            FLASH_TEST = "chemistry.flash_test";

    public static final TagKey<Item> INGOTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots"));
    public static final TagKey<Item> DUSTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts"));
    public static final TagKey<Item> NUGGETS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuggets"));

    static final String ASSAY_GRADE_KEY = "exile_assay_grade", FLASH_GRADE_KEY = "exile_flash_grade";

    private ChemistryPerks() {}

    public static void init() {
        FlameColour.init();
        NeoForge.EVENT_BUS.addListener(ChemistryPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(ChemistryPerks::onCrafted);
        NeoForge.EVENT_BUS.addListener(ChemistryPerks::onSmelted);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener(ChemistryPerks::onTooltip);
        }
    }

    /** Purity grade bonus stamped by {@link #ASSAY_GRADE} (0 if ungraded). */
    public static int assayGrade(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(ASSAY_GRADE_KEY);
    }

    /** Powder grade read by {@link #FLASH_TEST} (0 if untested). */
    public static int flashGrade(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(FLASH_GRADE_KEY);
    }

    /** Computes the effective powder grade (1..3) for a Flash Test. */
    public static int powderGrade(ItemStack stack) {
        int assay = assayGrade(stack);
        if (assay > 0) return Math.min(3, 1 + assay);
        Makeup m = MakeupData.of(stack);
        if (!m.parts().isEmpty()) return Math.min(3, Math.max(1, m.parts().size()));
        if (stack.is(Items.BLAZE_POWDER) || stack.is(Items.GLOWSTONE_DUST)) return 2;
        return 1;
    }

    /**
     * Nose for It ({@code chemistry.nose_for_it}): after the hearth's main flame test, also reveals every secondary
     * element present in {@code stack}'s makeup or matching Chart entries.
     */
    static int noseForIt(ServerPlayer p, ServerLevel level, BlockPos hearth, ItemStack stack,
                         ElementChartData.Entry primary) {
        if (!NicheActs.real(p) || !ExileSkills.has(p, NOSE_FOR_IT)) return 0;
        Set<ElementChartData.Entry> extras = new LinkedHashSet<>();
        Makeup makeup = MakeupData.of(stack);
        for (String sym : makeup.elements()) {
            ElementChartData.Entry entry = ElementChartData.entries().get(sym);
            if (entry != null && entry != primary) extras.add(entry);
        }
        for (ElementChartData.Entry entry : ElementChartData.entries().values()) {
            if (entry != primary && entry.burns(stack)) extras.add(entry);
        }
        var names = new java.util.LinkedHashSet<String>();
        names.add(primary.symbol());
        names.addAll(makeup.elements());
        for (var compound : makeup.compounds()) names.add(compound.name());
        for (var entry : extras) names.add(entry.symbol());
        if (names.size() > 1) p.displayClientMessage(Component.literal(String.join(" · ", names)), true);
        if (extras.isEmpty()) return 0;
        Progress progress = ChemistsChart.progress(p);
        double x = hearth.getX() + 0.5, y = hearth.getY() + 0.95, z = hearth.getZ() + 0.5;
        int revealed = 0;
        for (ElementChartData.Entry extra : extras) {
            Optional<ElementChart.Flame> shown = ElementChartData.chart().flame(progress, extra.symbol());
            if (shown.isEmpty()) continue;
            revealed++;
            level.sendParticles(extra.flame(), x, y + 0.12 * revealed, z, 10, 0.16, 0.16, 0.16, 0.02);
            if (shown.get().first()) {
                for (Skill s : extra.skills()) ExileXp.award(p, s, ElementChartData.flameXp());
            }
        }
        if (revealed > 0) {
            level.playSound(null, hearth, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.45f, 1.35f);
        }
        return revealed;
    }

    /** Streak Reader and Flash Test block interactions. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) return;
        BlockPos pos = e.getPos();
        BlockState state = e.getLevel().getBlockState(pos);

        // 1. Streak Reader: rub a mineral on a streak plate (smooth stone, quartz, calcite, white terracotta)
        if (isStreakPlate(state) && ExileSkills.has(p, STREAK_READER)) {
            ElementChartData.Entry entry = resolveMineral(held);
            if (entry == null) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Optional<ElementChart.Flame> shown = ElementChartData.chart().flame(ChemistsChart.progress(p), entry.symbol());
            Component label = shown.isPresent() && shown.get().named()
                    ? Component.translatableWithFallback("exile_core.chemistry.flame." +
                            entry.symbol().toLowerCase(java.util.Locale.ROOT), entry.symbol())
                    : Component.translatable("exile_core.ledger.chart.glimpsed_name");
            p.displayClientMessage(label, true);
            double x = pos.getX() + 0.5, y = pos.getY() + 1.05, z = pos.getZ() + 0.5;
            p.serverLevel().sendParticles(entry.flame(), x, y, z, 12, 0.15, 0.06, 0.15, 0.01);
            p.serverLevel().playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.55f, 1.4f);
            if (shown.isPresent() && shown.get().first()) {
                for (Skill s : entry.skills()) ExileXp.award(p, s, ElementChartData.flameXp());
            } else {
                ExileXp.awardFirst(p, Skill.named("chemistry"), 3.0, "streak:" + entry.symbol());
            }
            return;
        }

        // 2. Flash Test: burn a pinch of powder in a flame to read its grade
        if (p.isShiftKeyDown() && isPowder(held) && isFlameSource(state, p) && ExileSkills.has(p, FLASH_TEST)) {
            if (state.is(ChemistsChart.HEARTH) && !ChemistsChart.lit(e.getLevel(), pos)) {
                Cue.no(p, pos, Why.HEAT);
                return;
            }
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            var itemId = BuiltInRegistries.ITEM.getKey(held.getItem());
            Integer powder = held.get(com.cybersicilian.exile_core.explosive.BlackPowder.GRADE.get());
            int grade = powder == null ? powderGrade(held) : powder;
            double share = grade / (powder == null ? 3.0 : 100.0);
            if (!p.getAbilities().instabuild) held.shrink(1);
            if (!held.isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putInt(FLASH_GRADE_KEY, grade));
            p.displayClientMessage(Component.translatable("exile_core.chemistry.flash_grade", grade), true);
            int brightness = (int) Math.ceil(share * 3);
            double x = pos.getX() + 0.5, y = pos.getY() + 0.85, z = pos.getZ() + 0.5;
            p.serverLevel().sendParticles(ParticleTypes.FLAME, x, y, z, 8 + brightness * 4, 0.12, 0.18, 0.12, 0.04);
            p.serverLevel().sendParticles(ParticleTypes.FIREWORK, x, y + 0.2, z, 4 * brightness, 0.1, 0.15, 0.1, 0.05);
            p.serverLevel().playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.55f, 1.1f + brightness * 0.25f);
            Cue.glance(p, pos, Cue.Gauge.HEAT, share);
            ExileXp.awardFirst(p, Skill.named("chemistry"), 4.0, "flash:" + itemId);
        }
    }

    /** Assay Grade: hand-crafted refined metals gain +1 purity grade. */
    private static void onCrafted(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        var inventory = e.getInventory();
        int prior = 0, lowest = 3;
        boolean refining = false;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var input = inventory.getItem(i);
            if (input.isEmpty()) continue;
            if (isMetalProduct(input)) {
                prior = Math.max(prior, assayGrade(input));
                lowest = Math.min(lowest, assayGrade(input));
            } else refining = true;
        }
        // Repacking refined metal into nuggets and back must not manufacture purity.
        if (!refining) {
            if (prior > 0 && lowest > 0 && isMetalProduct(e.getCrafting())) setAssay(e.getCrafting(), lowest);
            return;
        }
        stampAssay(p, e.getCrafting(), prior);
    }

    /** Assay Grade: hand-smelted refined metals gain +1 purity grade. */
    private static void onSmelted(PlayerEvent.ItemSmeltedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        stampAssay(p, e.getSmelting(), 0);
    }

    private static void setAssay(ItemStack out, int grade) {
        CustomData.update(DataComponents.CUSTOM_DATA, out, tag -> tag.putInt(ASSAY_GRADE_KEY, Math.min(3, grade)));
    }

    public static void stampAssay(ServerPlayer p, ItemStack out, int prior) {
        if (out.isEmpty() || !isMetalProduct(out) || !ExileSkills.has(p, ASSAY_GRADE)) return;
        setAssay(out, Math.max(assayGrade(out), prior) + 1);
        ExileXp.awardFirst(p, Skill.named("chemistry"), 3.0, "assay:" + BuiltInRegistries.ITEM.getKey(out.getItem()));
    }

    static boolean isStreakPlate(BlockState state) {
        Block b = state.getBlock();
        return b == Blocks.SMOOTH_QUARTZ || b == Blocks.QUARTZ_BLOCK || b == Blocks.WHITE_TERRACOTTA
                || b == Blocks.CALCITE || b == Blocks.SMOOTH_STONE;
    }

    static boolean isFlameSource(BlockState state, ServerPlayer p) {
        Block b = state.getBlock();
        if (state.is(net.minecraft.tags.BlockTags.FIRE)) return true;
        if (b == Blocks.TORCH || b == Blocks.WALL_TORCH || b == Blocks.SOUL_TORCH || b == Blocks.SOUL_WALL_TORCH) return true;
        if ((b == Blocks.CAMPFIRE || b == Blocks.SOUL_CAMPFIRE)
                && (!state.hasProperty(CampfireBlock.LIT) || state.getValue(CampfireBlock.LIT))) return true;
        return state.is(ChemistsChart.HEARTH) && p.isSecondaryUseActive();
    }

    static boolean isPowder(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.GUNPOWDER) || stack.is(Items.BLAZE_POWDER)
                || stack.is(Items.GLOWSTONE_DUST) || stack.is(Items.REDSTONE) || stack.is(DUSTS)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("powder") || path.endsWith("_dust");
    }

    static boolean isMetalProduct(ItemStack stack) {
        if (stack.is(INGOTS) || stack.is(NUGGETS)) return true;
        if (!stack.is(DUSTS)) return false;
        return stack.getTags().map(TagKey::location)
                .filter(id -> id.getNamespace().equals("c") && id.getPath().startsWith("dusts/"))
                .map(id -> TagKey.create(Registries.ITEM, id.withPath("ingots/" + id.getPath().substring(6))))
                .anyMatch(tag -> BuiltInRegistries.ITEM.getTag(tag).filter(set -> set.size() > 0).isPresent());
    }

    private static ElementChartData.Entry resolveMineral(ItemStack stack) {
        ElementChartData.Entry direct = ElementChartData.flameOf(stack);
        if (direct != null) return direct;
        for (String sym : MakeupData.of(stack).elements()) {
            ElementChartData.Entry entry = ElementChartData.entries().get(sym);
            if (entry != null) return entry;
        }
        return null;
    }

    private static void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        int assay = assayGrade(stack);
        if (assay > 0) {
            e.getToolTip().add(Component.translatable("exile_core.chemistry.assay_grade", assay).withStyle(ChatFormatting.AQUA));
        }
        int flash = flashGrade(stack);
        if (flash > 0 || stack.has(DataComponents.CUSTOM_DATA) && stack.get(DataComponents.CUSTOM_DATA).copyTag().contains(FLASH_GRADE_KEY)) {
            e.getToolTip().add(Component.translatable("exile_core.chemistry.flash_grade", flash).withStyle(ChatFormatting.GOLD));
        }
    }
}
