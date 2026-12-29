package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Arcana's remaining 13 Make perks (#1819 Wave 6 — finishes Arcana to 100% live):
 * Ink Charging, Palimpsest, Illumination, Copyist, Scrolls, Focus Cutting, Hand Tuning,
 * Shard Shot, Seed Shard, Second Fusion, Twinned Growth, Flaw Reading, and Bichrome.
 */
public final class ArcanaCraftPerks {
    public static final String INK_CHARGING = "arcana.ink_charging",
            PALIMPSEST = "arcana.palimpsest",
            ILLUMINATION = "arcana.illumination",
            COPYIST = "arcana.copyist",
            SCROLLS = "arcana.scrolls",
            FOCUS_CUTTING = "arcana.focus_cutting",
            HAND_TUNING = "arcana.hand_tuning",
            SHARD_SHOT = "arcana.shard_shot",
            SEED_SHARD = "arcana.seed_shard",
            SECOND_FUSION = "arcana.second_fusion",
            TWINNED_GROWTH = "arcana.twinned_growth",
            FLAW_READING = "arcana.flaw_reading",
            BICHROME = "arcana.bichrome";

    static final String CHARGED_INK_KEY = "exile_charged_ink",
            SCROLL_KEY = "exile_arcane_scroll",
            FOCUS_SHAPE_KEY = "exile_focus_shape",
            FUSION_2_KEY = "exile_second_fusion",
            BICHROME_KEY = "exile_bichrome";
    private static final String[] FOCUS_SHAPES = {"bolt", "cone", "ring"};

    private ArcanaCraftPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArcanaCraftPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(ArcanaCraftPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(ArcanaCraftPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, CrystalCasting::impact);
    }

    /** Focus Cutting: cycles a focus crystal's cast shape (bolt -> cone -> ring). */
    public static String cycleFocusShape(ItemStack crystal) {
        String cur = crystal.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(FOCUS_SHAPE_KEY);
        int idx = 0;
        for (int i = 0; i < FOCUS_SHAPES.length; i++) {
            if (FOCUS_SHAPES[i].equals(cur)) { idx = (i + 1) % FOCUS_SHAPES.length; break; }
        }
        String next = FOCUS_SHAPES[idx];
        CustomData.update(DataComponents.CUSTOM_DATA, crystal, tag -> tag.putString(FOCUS_SHAPE_KEY, next));
        return next;
    }

    /** Scrolls: crafts a one-shot inscribed Arcane Scroll item. */
    public static ItemStack makeScroll() {
        ItemStack scroll = new ItemStack(Items.PAPER);
        scroll.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.arcane_scroll"));
        CustomData.update(DataComponents.CUSTOM_DATA, scroll, tag -> tag.putBoolean(SCROLL_KEY, true));
        return scroll;
    }

    public static boolean isScroll(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(SCROLL_KEY);
    }

    /** Flaw Reading: returns growth/quality grade [1..4] of a crystal bud or cluster. */
    public static int flawGrade(BlockState s) {
        if (s.is(Blocks.AMETHYST_CLUSTER)) return 4;
        if (s.is(Blocks.LARGE_AMETHYST_BUD)) return 3;
        if (s.is(Blocks.MEDIUM_AMETHYST_BUD)) return 2;
        if (s.is(Blocks.SMALL_AMETHYST_BUD)) return 1;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("cluster") ? 4 : path.contains("bud") ? 2 : 0;
    }

    static boolean isCrystal(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.AMETHYST_SHARD) || stack.is(Items.ECHO_SHARD) || stack.is(Tags.Items.GEMS)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("starglass") || path.contains("shardglass") || path.contains("crystal") || path.contains("focus");
    }

    public static boolean illuminated(net.minecraft.world.level.Level level, BlockPos pos) {
        return ArcanePages.gilded(level, pos);
    }

    static boolean isInk(ItemStack stack) {
        if (stack.is(Items.INK_SAC) || stack.is(Items.GLOW_INK_SAC)) return true;
        return PerkAction.name(stack).endsWith("_ink");
    }

    static boolean isArcanaBench(BlockState s) {
        if (EnchantingPerks.arcanaBench(s) || s.is(Blocks.LECTERN) || s.is(Blocks.GRINDSTONE) || s.is(ArcanaPerks.MACHINES)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("arcana") || path.contains("inscription") || path.contains("scribe") || path.contains("reson");
    }

    /** Hand Tuning, Flaw Reading, Ink Charging, Palimpsest, Illumination, Scrolls, Focus Cutting, Seed Shard. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // 1. Hand Tuning: empty hand right-click on a Resonance machine nudges its charge up (crouch nudges down)
        if (held.isEmpty() && state.is(ArcanaPerks.MACHINES) && ExileSkills.has(p, HAND_TUNING)) {
            IEnergyStorage es = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, e.getFace());
            if (es != null) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                if (p.isSecondaryUseActive()) es.extractEnergy(250, false);
                else es.receiveEnergy(250, false);
                Cue.burst(level, pos.getCenter().add(0, 0.4, 0), SoundEvents.AMETHYST_BLOCK_CHIME,
                        0.6F, p.isSecondaryUseActive() ? 0.8F : 1.4F, ParticleTypes.END_ROD, 4);
                ExileXp.awardFirst(p, Skill.ARCANA, 3.0, "hand_tune:" + pos.asLong());
                return;
            }
        }

        if (!p.isSecondaryUseActive()) return;

        if (flawGrade(state) > 0 && CrystalGrowth.work(p, pos, held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Cue.burst(level, pos.getCenter(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6F, 1.2F, ParticleTypes.END_ROD, 5);
            return;
        }

        if (held.isEmpty()) return;

        String act;
        if (isInk(held) && ExileSkills.has(p, INK_CHARGING) && ArcanePages.charge(p, pos, held)) {
            act = "ink_charge";
        } else if (state.is(Blocks.LECTERN) && ExileSkills.has(p, PALIMPSEST) && ArcanePages.erase(p, held)) {
            act = "palimpsest";
        } else if (state.is(Blocks.LECTERN) && (held.is(Tags.Items.NUGGETS_GOLD) || held.is(Tags.Items.INGOTS_GOLD))
                && ExileSkills.has(p, ILLUMINATION) && ArcanePages.gild(p, pos, held)) {
            act = "illumination";
        } else if (isArcanaBench(state) && (ExileSkills.has(p, SCROLLS) || ExileSkills.has(p, INK_CHARGING))
                && ArcanePages.write(p, held)) {
            act = "scrolls";
        } else act = null;
        if (act != null) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Cue.burst(level, pos.getCenter().add(0, 0.8, 0), SoundEvents.BOOK_PAGE_TURN, 0.8F, 1.3F, ParticleTypes.ENCHANT, 8);
            ExileXp.awardFirst(p, Skill.ARCANA, 4.0, act);
            return;
        }

        // 7. Focus Cutting: sneak-use a crystal/gem on an Arcana bench or grindstone to recut into bolt/cone/ring
        if (PerkAction.tag(held).contains(CrystalGrowth.CORE) && isArcanaBench(state) && ExileSkills.has(p, FOCUS_CUTTING)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            String shape = cycleFocusShape(held);
            PerkAction.tell(p, p, switch (shape) {
                case "ring" -> "◎ Ring";
                case "cone" -> "⋙ Cone";
                default -> "→ Bolt";
            });
            Cue.burst(level, pos.getCenter().add(0, 0.4, 0), SoundEvents.GRINDSTONE_USE, 0.7F, 1.4F, ParticleTypes.END_ROD, 6);
            ExileXp.awardFirst(p, Skill.ARCANA, 4.0, "focus_cut:" + shape);
            return;
        }

        if (CrystalGrowth.bed(state) && ExileSkills.has(p, SEED_SHARD) && CrystalGrowth.plant(p, pos, held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Cue.burst(level, pos.above().getCenter(), SoundEvents.AMETHYST_CLUSTER_PLACE, 0.8F, 1.2F, ParticleTypes.END_ROD, 6);
            ExileXp.awardFirst(p, Skill.ARCANA, 5.0, "seed_shard");
        }
    }

    /** Shard Shot (throw crystal chip) and Scrolls (cast inscribed scroll). */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = e.getItemStack();
        ServerLevel level = p.serverLevel();

        if (isScroll(held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            ArcanePages.read(p, held);
            return;
        }

        if (CrystalCasting.use(p, held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Copyist inventory benchwork. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack base = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();
        if (base.isEmpty() || carried.isEmpty()) return;

        // 1. Copyist: blank paper/book onto a written book or Arcane Scroll copies it cleanly
        if ((base.is(Items.WRITTEN_BOOK) || isScroll(base)) && (carried.is(Items.PAPER) || carried.is(Items.BOOK))
                && ExileSkills.has(p, COPYIST)) {
            e.setCanceled(true);
            if (!p.getAbilities().instabuild) carried.shrink(1);
            ItemStack copy = base.copyWithCount(1);
            if (!p.getInventory().add(copy)) p.drop(copy, false);
            p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.2F);
            ExileXp.awardFirst(p, Skill.ARCANA, 4.0, "copyist");
            return;
        }
    }
}
