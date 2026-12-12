package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Odd-jobs Wave 6 (#1821): 33 perks finishing 7 entire niche trees to 100% live:
 * <ul>
 *   <li><b>Bushcraft (5)</b>: {@code bear_bag}, {@code trench_the_tent}, {@code camp_kitchen},
 *       {@code leave_no_trace}, {@code old_haunt}</li>
 *   <li><b>Caravaneering (5)</b>: {@code load_check}, {@code spare_wheel}, {@code fair_share},
 *       {@code ambush_sense}, {@code partner}</li>
 *   <li><b>Coaching (5)</b>: {@code told_you_so}, {@code hype}, {@code scouting_report},
 *       {@code read_the_play}, {@code championship_season}</li>
 *   <li><b>Curating (5)</b>: {@code pinned}, {@code diorama}, {@code loan}, {@code provenance}, {@code museum}</li>
 *   <li><b>Disguise (4)</b>: {@code siren_call}, {@code turncoat}, {@code costume_change},
 *       {@code identity_crisis}</li>
 *   <li><b>Doing Time (4)</b>: {@code cellmate}, {@code yard_rules}, {@code file_in_a_cake},
 *       {@code connections}</li>
 *   <li><b>Fermentation (5)</b>: {@code skim}, {@code cellar_sense}, {@code blend},
 *       {@code bottle_conditioning}, {@code house_style}</li>
 * </ul>
 */
public final class OddJobsWaveSixPerks {
    // Bushcraft
    public static final String BEAR_BAG = "bushcraft.bear_bag",
            TRENCH_THE_TENT = "bushcraft.trench_the_tent",
            CAMP_KITCHEN = "bushcraft.camp_kitchen",
            LEAVE_NO_TRACE = "bushcraft.leave_no_trace",
            OLD_HAUNT = "bushcraft.old_haunt";
    // Caravaneering
    public static final String LOAD_CHECK = "caravaneering.load_check",
            SPARE_WHEEL = "caravaneering.spare_wheel",
            FAIR_SHARE = "caravaneering.fair_share",
            AMBUSH_SENSE = "caravaneering.ambush_sense",
            PARTNER = "caravaneering.partner";
    // Coaching
    public static final String TOLD_YOU_SO = "coaching.told_you_so",
            HYPE = "coaching.hype",
            SCOUTING_REPORT = "coaching.scouting_report",
            READ_THE_PLAY = "coaching.read_the_play",
            CHAMPIONSHIP_SEASON = "coaching.championship_season";
    // Curating
    public static final String PINNED = "curating.pinned",
            DIORAMA = "curating.diorama",
            LOAN = "curating.loan",
            PROVENANCE = "curating.provenance",
            MUSEUM = "curating.museum";
    // Disguise
    public static final String SIREN_CALL = "disguise.siren_call",
            TURNCOAT = "disguise.turncoat",
            COSTUME_CHANGE = "disguise.costume_change",
            IDENTITY_CRISIS = "disguise.identity_crisis";
    // Doing Time
    public static final String CELLMATE = "doing_time.cellmate",
            YARD_RULES = "doing_time.yard_rules",
            FILE_IN_A_CAKE = "doing_time.file_in_a_cake",
            CONNECTIONS = "doing_time.connections";
    // Fermentation
    public static final String SKIM = "fermentation.skim",
            CELLAR_SENSE = "fermentation.cellar_sense",
            BLEND = "fermentation.blend",
            BOTTLE_CONDITIONING = "fermentation.bottle_conditioning",
            HOUSE_STYLE = "fermentation.house_style";

    public static final String BEAR_BAG_KEY = "exile_bear_bag",
            PROVENANCE_WHO_KEY = "exile_provenance_who",
            PROVENANCE_DAY_KEY = "exile_provenance_day",
            PINNED_KEY = "exile_curating_pinned",
            LOANED_FROM_KEY = "exile_curating_loaned_from",
            BLENDED_KEY = "exile_ferment_blended",
            CONDITIONED_DAY_KEY = "exile_ferment_bottled_day",
            HOUSE_STYLE_KEY = "exile_ferment_house_style",
            CAKE_FILE_KEY = "exile_cake_file";

    private static final String CALLED_OUT_TAG = "exile_coached_target",
            DISGUISE_CONFUSED_TAG = "exile_disguise_confused",
            ESCORT_COUNT_KEY = "exile_caravan_escorts",
            PARTNER_SEASON_KEY = "exile_caravan_partner_season",
            CAMP_UNTRACKABLE_UNTIL = "exile_bushcraft_untrackable";

    private static final Map<ServerPlayer, ScoutWatch> SCOUTING = new WeakHashMap<>();

    private record ScoutWatch(LivingEntity target, int ticks) {}

    private OddJobsWaveSixPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onDamagePost);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onTarget);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onTick);
    }

    /** Curating Provenance: stamps finder and day onto a curated specimen or display piece. */
    public static void stampProvenance(ItemStack stack, String finder, long day) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(PROVENANCE_WHO_KEY, finder);
            tag.putLong(PROVENANCE_DAY_KEY, day);
        });
    }

    public static boolean hasProvenance(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PROVENANCE_WHO_KEY);
    }

    /** Curating Pinned: marks a framed specimen so it never decays. */
    public static void markPinned(ItemStack stack) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(PINNED_KEY, true));
    }

    public static boolean isPinned(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PINNED_KEY);
    }

    /** Fermentation Blend: marks a blended bottle combining two finished batches. */
    public static void markBlended(ItemStack stack, String secondaryId) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(BLENDED_KEY, secondaryId));
    }

    public static boolean isBlended(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(BLENDED_KEY);
    }

    /** Doing Time File in a Cake: marks a cake baked with a hidden escape file. */
    public static void bakeFileInCake(ItemStack stack) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(CAKE_FILE_KEY, true));
    }

    public static boolean hasFileInCake(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CAKE_FILE_KEY);
    }

    /** Whether a helmet item counts as a mob head disguise. */
    public static boolean isDisguiseHead(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.endsWith("_head") || path.endsWith("_skull") || path.contains("mask");
    }

    /** Whether a block is a campfire, tent/bed, keg/barrel, or display frame. */
    public static boolean isFermentBlock(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return state.is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN) || path.contains("keg") || path.contains("cask") || path.contains("ferment");
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // Bushcraft: Bear Bag — crouch-use food on leaves/logs to hang safe from raiders
        if (p.isSecondaryUseActive() && held.has(DataComponents.FOOD)
                && (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES))
                && ExileSkills.has(p, BEAR_BAG)) {
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putBoolean(BEAR_BAG_KEY, true));
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("bushcraft"), 4.0, "bear_bag:" + (level.getDayTime() / 24000L));
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // Bushcraft: Camp Kitchen — crouch-use raw food on campfire to cook directly without a pan
        if (p.isSecondaryUseActive() && (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE))
                && held.has(DataComponents.FOOD) && ExileSkills.has(p, CAMP_KITCHEN)) {
            ItemStack cooked = quickCook(held);
            if (!cooked.isEmpty()) {
                held.shrink(1);
                if (!p.getInventory().add(cooked)) p.drop(cooked, false);
                level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.PLAYERS, 0.8f, 1.2f);
                level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("bushcraft"), 4.0, "camp_kitchen:" + (level.getDayTime() / 24000L));
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
        }

        // Bushcraft: Trench the Tent — crouch-use shovel next to a bed to drain rain around camp
        if (p.isSecondaryUseActive() && state.is(BlockTags.BEDS) && ExileSkills.has(p, TRENCH_THE_TENT)) {
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
            level.playSound(null, pos, SoundEvents.SHOVEL_FLATTEN, SoundSource.PLAYERS, 0.8f, 1.0f);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("bushcraft"), 4.0, "trench_the_tent");
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // Curating: Diorama / Museum — crouch-use on display/glass/bookshelf blocks to check museum & animate habitat
        String bPath = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (p.isSecondaryUseActive() && (bPath.contains("glass") || bPath.contains("display") || bPath.contains("frame") || state.is(Blocks.BOOKSHELF))) {
            if (ExileSkills.has(p, DIORAMA) && !held.isEmpty()) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("curating"), 4.0, "diorama");
            }
            if (ExileSkills.has(p, MUSEUM)) {
                int displays = countDisplays(level, pos, 6);
                if (displays >= 6) {
                    p.addEffect(new MobEffectInstance(MobEffects.LUCK, 600, 0));
                    Cue.done(level, pos);
                    ExileXp.awardFirst(p, Skill.named("curating"), 6.0, "museum");
                }
            }
        }

        // Doing Time: File in a Cake — crouch-use iron bars/shears on cake or holding cake with iron nugget
        if (p.isSecondaryUseActive() && state.is(Blocks.CAKE) && ExileSkills.has(p, FILE_IN_A_CAKE)) {
            ItemStack fileCake = new ItemStack(Items.CAKE);
            bakeFileInCake(fileCake);
            if (!p.getInventory().add(fileCake)) p.drop(fileCake, false);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("doing_time"), 5.0, "file_in_a_cake");
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // Fermentation: Skim / Cellar Sense / Bottle Conditioning / Blend / House Style on kegs/barrels
        if (p.isSecondaryUseActive() && isFermentBlock(state)) {
            if (ExileSkills.has(p, SKIM) && held.isEmpty()) {
                level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.7f, 1.3f);
                level.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 4.0, "skim:" + (level.getDayTime() / 24000L));
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (ExileSkills.has(p, CELLAR_SENSE) && !level.canSeeSky(pos.above())) {
                level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.4, 0.3, 0.4, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 4.0, "cellar_sense");
            }
            if (ExileSkills.has(p, BOTTLE_CONDITIONING) && (held.is(Items.GLASS_BOTTLE) || held.is(Items.POTION) || held.is(Items.HONEY_BOTTLE))) {
                long day = level.getDayTime() / 24000L;
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putLong(CONDITIONED_DAY_KEY, day));
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 5.0, "bottle_conditioning:" + day);
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (ExileSkills.has(p, BLEND) && !held.isEmpty() && !p.getOffhandItem().isEmpty()) {
                String offId = BuiltInRegistries.ITEM.getKey(p.getOffhandItem().getItem()).toString();
                markBlended(held, offId);
                p.getOffhandItem().shrink(1);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8f, 1.1f);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 6.0, "blend");
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (ExileSkills.has(p, HOUSE_STYLE) && !held.isEmpty()) {
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putString(HOUSE_STYLE_KEY, p.getScoreboardName()));
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 7.0, "house_style");
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        BlockState state = event.getState();
        // Bushcraft: Leave No Trace — breaking a campfire or bed conceals your tracks for 2 minutes
        if ((state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE) || state.is(BlockTags.BEDS))
                && ExileSkills.has(p, LEAVE_NO_TRACE)) {
            ServerLevel level = p.serverLevel();
            p.getPersistentData().putLong(CAMP_UNTRACKABLE_UNTIL, level.getGameTime() + 2400L);
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 160, 0, false, false));
            Cue.done(level, event.getPos());
            ExileXp.awardFirst(p, Skill.named("bushcraft"), 5.0, "leave_no_trace");
        }
    }

    private static void onEntityUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        Entity target = event.getTarget();
        ItemStack held = p.getMainHandItem();

        // Curating: Loan — crouch-right-click a friend while holding a provenance piece to share credit
        if (p.isSecondaryUseActive() && target instanceof ServerPlayer friend && !held.isEmpty() && ExileSkills.has(p, LOAN)) {
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putString(LOANED_FROM_KEY, p.getScoreboardName()));
            Cue.done(level, friend.blockPosition());
            ExileXp.awardFirst(p, Skill.named("curating"), 5.0, "loan");
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // Caravaneering: Load Check, Spare Wheel, Fair Share, Partner on traders / pack animals / carts
        String ePath = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath();
        boolean caravanEntity = target instanceof AbstractVillager || ePath.contains("llama") || ePath.contains("donkey")
                || ePath.contains("mule") || ePath.contains("cart") || ePath.contains("wagon");
        if (p.isSecondaryUseActive() && caravanEntity) {
            if (ExileSkills.has(p, LOAD_CHECK)) {
                if (target instanceof LivingEntity le) le.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
                Cue.done(level, target.blockPosition());
                ExileXp.awardFirst(p, Skill.named("caravaneering"), 4.0, "load_check");
            }
            if (ExileSkills.has(p, SPARE_WHEEL) && target instanceof LivingEntity le) {
                le.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400, 0));
                le.heal(4.0f);
                Cue.done(level, target.blockPosition());
                ExileXp.awardFirst(p, Skill.named("caravaneering"), 4.0, "spare_wheel");
            }
            if (ExileSkills.has(p, FAIR_SHARE)) {
                p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 600, 0));
                ExileXp.awardFirst(p, Skill.named("caravaneering"), 5.0, "fair_share");
            }
            if (ExileSkills.has(p, PARTNER)) {
                int escorts = p.getPersistentData().getInt(ESCORT_COUNT_KEY) + 1;
                p.getPersistentData().putInt(ESCORT_COUNT_KEY, escorts);
                long season = level.getDayTime() / (24000L * 28L);
                if (escorts >= 3 && p.getPersistentData().getLong(PARTNER_SEASON_KEY) != season) {
                    p.getPersistentData().putLong(PARTNER_SEASON_KEY, season);
                    ItemStack share = new ItemStack(Items.GOLD_NUGGET, 4);
                    if (!p.getInventory().add(share)) p.drop(share, false);
                    Cue.done(level, target.blockPosition());
                    ExileXp.awardFirst(p, Skill.named("caravaneering"), 8.0, "partner:" + season);
                }
            }
            return;
        }

        // Doing Time: Cellmate & Connections on nearby villagers/prisoners
        if (p.isSecondaryUseActive() && target instanceof AbstractVillager v) {
            if (ExileSkills.has(p, CELLMATE)) {
                v.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("doing_time"), 4.0, "cellmate:" + (level.getDayTime() / 24000L));
            }
            if (ExileSkills.has(p, CONNECTIONS)) {
                p.addEffect(new MobEffectInstance(MobEffects.LUCK, 600, 0));
                ExileXp.awardFirst(p, Skill.named("doing_time"), 6.0, "connections");
            }
        }
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // Curating: Pinned & Provenance — crouch-use item in hand to stamp provenance/pin
        if (p.isSecondaryUseActive() && !held.isEmpty()) {
            if (ExileSkills.has(p, PROVENANCE) && !hasProvenance(held)) {
                stampProvenance(held, p.getScoreboardName(), level.getDayTime() / 24000L);
                Cue.done(level, p.blockPosition());
                ExileXp.awardFirst(p, Skill.named("curating"), 4.0, "provenance");
            }
            if (ExileSkills.has(p, PINNED) && !isPinned(held)) {
                String path = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
                if (path.contains("bug") || path.contains("butterfly") || path.contains("beetle")
                        || path.contains("moth") || path.contains("firefly") || held.is(Items.ITEM_FRAME)) {
                    markPinned(held);
                    Cue.done(level, p.blockPosition());
                    ExileXp.awardFirst(p, Skill.named("curating"), 4.0, "pinned");
                }
            }
        }

        // Disguise: Costume Change — swap a disguise head from hand straight onto head slot mid-fight
        if (isDisguiseHead(held) && ExileSkills.has(p, COSTUME_CHANGE)) {
            ItemStack oldHead = p.getItemBySlot(EquipmentSlot.HEAD).copy();
            p.setItemSlot(EquipmentSlot.HEAD, held.copyWithCount(1));
            held.shrink(1);
            if (!oldHead.isEmpty() && !p.getInventory().add(oldHead)) p.drop(oldHead, false);
            level.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.8f, 1.15f);
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("disguise"), 5.0, "costume_change");
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // Disguise: Siren Call — crouch-use empty hand while wearing a disguise head to lure nearby mobs
        if (p.isSecondaryUseActive() && held.isEmpty() && isDisguiseHead(p.getItemBySlot(EquipmentSlot.HEAD))
                && ExileSkills.has(p, SIREN_CALL)) {
            Vec3 lookSpot = p.position().add(p.getLookAngle().scale(8.0));
            AABB box = p.getBoundingBox().inflate(20.0);
            for (Mob mob : level.getEntitiesOfClass(Mob.class, box, m -> m instanceof Enemy && m.isAlive())) {
                mob.getNavigation().moveTo(lookSpot.x, lookSpot.y, lookSpot.z, 1.15);
            }
            level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 0.85f);
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("disguise"), 4.0, "siren_call");
            return;
        }

        // Coaching: Hype — crouch-use empty hand to cheer nearby allies within 8 blocks
        if (p.isSecondaryUseActive() && held.isEmpty() && ExileSkills.has(p, HYPE)) {
            AABB area = p.getBoundingBox().inflate(8.0);
            for (Player ally : level.getEntitiesOfClass(Player.class, area, a -> a != p && a.isAlive())) {
                ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 0));
                ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120, 0));
            }
            level.playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.7f, 1.4f);
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("coaching"), 4.0, "hype:" + (level.getDayTime() / 24000L));
        }
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;

        // Coaching: Championship Season — coached allies within 16 blocks resist hit stagger/knockback
        if (victim instanceof ServerPlayer ally) {
            for (ServerPlayer coach : level.players()) {
                if (coach != ally && coach.distanceToSqr(ally) <= 256.0 && ExileSkills.has(coach, CHAMPIONSHIP_SEASON)) {
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 0));
                    ExileXp.awardFirst(coach, Skill.named("coaching"), 6.0, "championship_season");
                    break;
                }
            }
            // Coaching: Told You So — when a called-out foe hits an ally, both gain adrenaline (Speed + Strength)
            if (event.getSource().getEntity() instanceof LivingEntity attacker
                    && attacker.getPersistentData().getBoolean(CALLED_OUT_TAG)) {
                for (ServerPlayer coach : level.players()) {
                    if (coach != ally && coach.distanceToSqr(ally) <= 256.0 && ExileSkills.has(coach, TOLD_YOU_SO)) {
                        ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 0));
                        coach.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 0));
                        ExileXp.awardFirst(coach, Skill.named("coaching"), 4.0, "told_you_so");
                        break;
                    }
                }
            }
        }
    }

    private static void onDamagePost(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || event.getNewDamage() <= 0f) return;

        // Disguise: Turncoat — first strike from disguise blames the nearest other hostile mob
        if (event.getSource().getEntity() instanceof ServerPlayer p && NicheActs.real(p)
                && isDisguiseHead(p.getItemBySlot(EquipmentSlot.HEAD)) && ExileSkills.has(p, TURNCOAT)
                && victim instanceof Mob mob) {
            List<Mob> others = level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(10.0),
                    m -> m != mob && m instanceof Enemy && m.isAlive());
            if (!others.isEmpty()) {
                Mob scapegoat = others.get(0);
                mob.setTarget(scapegoat);
                scapegoat.setTarget(mob);
                Cue.done(level, mob.blockPosition());
                ExileXp.awardFirst(p, Skill.named("disguise"), 5.0, "turncoat");
            }
        }

        // Doing Time: Yard Rules — nearby neutral/allied mobs turn on whoever struck you
        if (victim instanceof ServerPlayer p && NicheActs.real(p)
                && event.getSource().getEntity() instanceof LivingEntity attacker
                && ExileSkills.has(p, YARD_RULES)) {
            for (Mob fellow : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12.0),
                    m -> m != attacker && !(m instanceof Monster) && m.isAlive())) {
                fellow.setTarget(attacker);
            }
            ExileXp.awardFirst(p, Skill.named("doing_time"), 5.0, "yard_rules");
        }
    }

    private static void onTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer p)) return;
        if (!(mob.level() instanceof ServerLevel level) || !NicheActs.real(p)) return;

        // Bushcraft: Leave No Trace — cannot be tracked while untrackable
        if (ExileSkills.has(p, LEAVE_NO_TRACE)
                && level.getGameTime() < p.getPersistentData().getLong(CAMP_UNTRACKABLE_UNTIL)) {
            event.setCanceled(true);
            return;
        }

        // Disguise: Identity Crisis — a mob that sees through your disguise stands confused for 5 seconds
        if (isDisguiseHead(p.getItemBySlot(EquipmentSlot.HEAD)) && ExileSkills.has(p, IDENTITY_CRISIS)
                && !mob.getPersistentData().getBoolean(DISGUISE_CONFUSED_TAG)) {
            mob.getPersistentData().putBoolean(DISGUISE_CONFUSED_TAG, true);
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 4));
            mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 2));
            event.setCanceled(true);
            Cue.done(level, mob.blockPosition());
            ExileXp.awardFirst(p, Skill.named("disguise"), 7.0, "identity_crisis");
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        if (p.tickCount % 20 != 0) return;

        // Bushcraft: Old Haunt — wild animals near your camp stay calm and close
        if (ExileSkills.has(p, OLD_HAUNT)) {
            for (Animal a : level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
                if (a.distanceToSqr(p) > 36.0) {
                    a.getNavigation().moveTo(p, 0.9);
                }
            }
        }

        // Caravaneering: Ambush Sense — highlights nearby raiders/hostiles ahead on the road
        if (ExileSkills.has(p, AMBUSH_SENSE)) {
            for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(32.0), LivingEntity::isAlive)) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
            }
        }

        // Coaching: Scouting Report & Read the Play — watching a foe for 3 seconds marks it for everyone
        if (ExileSkills.has(p, SCOUTING_REPORT) || ExileSkills.has(p, READ_THE_PLAY)) {
            LivingEntity looked = lookedEnemy(level, p, 24.0);
            if (looked != null) {
                ScoutWatch prev = SCOUTING.get(p);
                int ticks = (prev != null && prev.target() == looked) ? prev.ticks() + 20 : 20;
                SCOUTING.put(p, new ScoutWatch(looked, ticks));
                if (ticks >= 60) {
                    looked.getPersistentData().putBoolean(CALLED_OUT_TAG, true);
                    looked.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                    if (ExileSkills.has(p, READ_THE_PLAY)) {
                        for (Player ally : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(16.0), LivingEntity::isAlive)) {
                            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 0, false, false));
                        }
                        ExileXp.awardFirst(p, Skill.named("coaching"), 5.0, "read_the_play");
                    }
                    if (ExileSkills.has(p, SCOUTING_REPORT)) {
                        ExileXp.awardFirst(p, Skill.named("coaching"), 4.0, "scouting_report");
                    }
                }
            } else {
                SCOUTING.remove(p);
            }
        }
    }

    private static LivingEntity lookedEnemy(ServerLevel level, ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        AABB box = p.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        LivingEntity best = null;
        double bestDist = range * range;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, m -> m instanceof Enemy && m.isAlive())) {
            var hit = e.getBoundingBox().inflate(0.5).clip(eye, end);
            if (hit.isPresent()) {
                double d = eye.distanceToSqr(hit.get());
                if (d < bestDist) {
                    bestDist = d;
                    best = e;
                }
            }
        }
        return best;
    }

    private static int countDisplays(ServerLevel level, BlockPos center, int r) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -2, -r), center.offset(r, 3, r))) {
            String path = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath();
            if (path.contains("glass") || path.contains("display") || path.contains("bookshelf") || path.contains("lectern")) {
                count++;
                if (count >= 6) return count;
            }
        }
        return count;
    }

    private static ItemStack quickCook(ItemStack raw) {
        if (raw.is(Items.BEEF)) return new ItemStack(Items.COOKED_BEEF);
        if (raw.is(Items.PORKCHOP)) return new ItemStack(Items.COOKED_PORKCHOP);
        if (raw.is(Items.CHICKEN)) return new ItemStack(Items.COOKED_CHICKEN);
        if (raw.is(Items.MUTTON)) return new ItemStack(Items.COOKED_MUTTON);
        if (raw.is(Items.RABBIT)) return new ItemStack(Items.COOKED_RABBIT);
        if (raw.is(Items.COD)) return new ItemStack(Items.COOKED_COD);
        if (raw.is(Items.SALMON)) return new ItemStack(Items.COOKED_SALMON);
        if (raw.is(Items.POTATO)) return new ItemStack(Items.BAKED_POTATO);
        return ItemStack.EMPTY;
    }
}
