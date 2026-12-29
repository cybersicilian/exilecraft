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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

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
        NeoForge.EVENT_BUS.addListener(ArcanaCraftPerks::onDrops);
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

    static boolean isInk(ItemStack stack) {
        if (stack.is(Items.INK_SAC) || stack.is(Items.GLOW_INK_SAC)) return true;
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("ink");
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

        // 2. Flaw Reading: bare-handed crouch on a growing crystal reads its slots, draw, and flaws
        if (held.isEmpty() && flawGrade(state) > 0 && ExileSkills.has(p, FLAW_READING)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            int grade = flawGrade(state);
            Cue.burst(level, pos.getCenter().add(0, 0.25, 0), SoundEvents.AMETHYST_BLOCK_RESONATE,
                    0.6F, 0.8F + 0.2F * grade, ParticleTypes.END_ROD, grade * 2);
            ExileXp.awardFirst(p, Skill.ARCANA, 3.0, "flaw_read:" + grade);
            return;
        }

        if (held.isEmpty()) return;

        // 3. Ink Charging: sneak-use ink on a Resonance machine / enchanting table to charge it
        if (isInk(held) && isArcanaBench(state) && ExileSkills.has(p, INK_CHARGING)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putBoolean(CHARGED_INK_KEY, true));
            Cue.burst(level, pos.getCenter().add(0, 0.5, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.3F, ParticleTypes.ENCHANT, 8);
            ExileXp.awardFirst(p, Skill.ARCANA, 4.0, "ink_charge");
            return;
        }

        // 4. Palimpsest: sneak-use a written book on a lectern/inscription table to scrape it blank
        if (held.is(Items.WRITTEN_BOOK) && state.is(Blocks.LECTERN) && ExileSkills.has(p, PALIMPSEST)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            ItemStack blank = new ItemStack(Items.WRITABLE_BOOK);
            if (!p.getInventory().add(blank)) p.drop(blank, false);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8F, 0.9F);
            ExileXp.awardFirst(p, Skill.ARCANA, 4.0, "palimpsest");
            return;
        }

        // 5. Illumination: sneak-use gold nugget/ingot on a lectern to illuminate a gilded page for the room
        if ((held.is(Tags.Items.NUGGETS_GOLD) || held.is(Tags.Items.INGOTS_GOLD)) && state.is(Blocks.LECTERN)
                && ExileSkills.has(p, ILLUMINATION)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(10.0), LivingEntity::isAlive)) {
                ally.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 2400, 0, true, false, false));
                ally.addEffect(new MobEffectInstance(MobEffects.LUCK, 2400, 0, true, false, true));
            }
            Cue.burst(level, pos.getCenter().add(0, 0.8, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.5F, ParticleTypes.END_ROD, 10);
            ExileXp.awardFirst(p, Skill.ARCANA, 5.0, "illumination");
            return;
        }

        // 6. Scrolls: sneak-use paper on a lectern/enchanting table to write a one-shot Arcane Scroll
        if (held.is(Items.PAPER) && !isScroll(held) && isArcanaBench(state) && ExileSkills.has(p, SCROLLS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            ItemStack scroll = makeScroll();
            if (!p.getInventory().add(scroll)) p.drop(scroll, false);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8F, 1.3F);
            ExileXp.awardFirst(p, Skill.ARCANA, 4.0, "scrolls");
            return;
        }

        // 7. Focus Cutting: sneak-use a crystal/gem on an Arcana bench or grindstone to recut into bolt/cone/ring
        if (isCrystal(held) && isArcanaBench(state) && ExileSkills.has(p, FOCUS_CUTTING)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            String shape = cycleFocusShape(held);
            Cue.burst(level, pos.getCenter().add(0, 0.4, 0), SoundEvents.GRINDSTONE_USE, 0.7F, 1.4F, ParticleTypes.END_ROD, 6);
            ExileXp.awardFirst(p, Skill.ARCANA, 4.0, "focus_cut:" + shape);
            return;
        }

        // 8. Seed Shard: sneak-use a crystal shard on amethyst/calcite bed to plant a new growing crystal bud
        if ((held.is(Items.AMETHYST_SHARD) || held.is(Items.ECHO_SHARD))
                && (state.is(Blocks.AMETHYST_BLOCK) || state.is(Blocks.BUDDING_AMETHYST) || state.is(Blocks.CALCITE))
                && level.getBlockState(pos.above()).isAir() && ExileSkills.has(p, SEED_SHARD)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            level.setBlockAndUpdate(pos.above(), Blocks.SMALL_AMETHYST_BUD.defaultBlockState());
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

        if (isScroll(held) && ExileSkills.has(p, SCROLLS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            fireBolt(p, level, 10.0F, 18.0);
            if (!p.getAbilities().instabuild) held.shrink(1);
            return;
        }

        if (p.isSecondaryUseActive() && (held.is(Items.AMETHYST_SHARD) || held.is(Items.ECHO_SHARD))
                && !p.getCooldowns().isOnCooldown(held.getItem()) && ExileSkills.has(p, SHARD_SHOT)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            fireBolt(p, level, 7.0F, 16.0);
            p.getCooldowns().addCooldown(held.getItem(), 15);
            if (!p.getAbilities().instabuild) held.shrink(1);
            ExileXp.awardFirst(p, Skill.ARCANA, 3.0, "shard_shot");
        }
    }

    private static void fireBolt(ServerPlayer p, ServerLevel level, float damage, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        AABB ray = new AABB(eye, eye.add(look.scale(range))).inflate(1.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, ray,
                t -> t != p && t.isAlive() && t.position().subtract(eye).normalize().dot(look) > 0.88)) {
            target.hurt(level.damageSources().magic(), damage);
            Cue.burst(level, target.position().add(0, target.getBbHeight() * 0.5, 0),
                    SoundEvents.AMETHYST_CLUSTER_BREAK, 0.8F, 1.4F, ParticleTypes.END_ROD, 10);
            return;
        }
        Cue.burst(level, eye.add(look.scale(2.0)), SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.5F, ParticleTypes.END_ROD, 6);
    }

    /** Copyist, Second Fusion, and Bichrome inventory benchwork. */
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

        // 2. Bichrome: two different crystal/gem kinds fused together create a Bichrome dual-school crystal
        if (isCrystal(base) && isCrystal(carried) && base.getItem() != carried.getItem() && ExileSkills.has(p, BICHROME)) {
            e.setCanceled(true);
            String other = BuiltInRegistries.ITEM.getKey(carried.getItem()).getPath();
            CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putString(BICHROME_KEY, other));
            if (!p.getAbilities().instabuild) carried.shrink(1);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 1.5F);
            ExileXp.awardFirst(p, Skill.ARCANA, 6.0, "bichrome:" + other);
            return;
        }

        // 3. Second Fusion: fuse a second paper/card into a crystal
        if (isCrystal(base) && (carried.is(Items.PAPER) || isScroll(carried)) && ExileSkills.has(p, SECOND_FUSION)) {
            e.setCanceled(true);
            CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putBoolean(FUSION_2_KEY, true));
            if (!p.getAbilities().instabuild) carried.shrink(1);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.7F, 1.35F);
            ExileXp.awardFirst(p, Skill.ARCANA, 5.0, "second_fusion");
        }
    }

    /** Twinned Growth: harvesting a crystal cluster yields a twinned second crystal. */
    private static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, TWINNED_GROWTH)) return;
        if (flawGrade(e.getState()) < 4) return;
        BlockPos pos = e.getPos();
        e.getDrops().add(new ItemEntity(e.getLevel(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                new ItemStack(Items.AMETHYST_SHARD, 2)));
        ExileXp.awardFirst(p, Skill.ARCANA, 5.0, "twinned_growth");
    }
}
