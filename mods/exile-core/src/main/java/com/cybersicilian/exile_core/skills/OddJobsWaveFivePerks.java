package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.Houses;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Odd-jobs Wave 5 (#1821): 19 perks finishing 6 entire niche trees to 100% live:
 * <ul>
 *   <li><b>Bird Feeding</b>: {@code bird_feeding.birdsong}, {@code bird_feeding.scout_bird}, {@code bird_feeding.murmuration}</li>
 *   <li><b>Bounty Hunting</b>: {@code bounty_hunting.manacles}, {@code bounty_hunting.stakeout}, {@code bounty_hunting.retainer}</li>
 *   <li><b>Bribery</b>: {@code bribery.iou}, {@code bribery.wave_through}, {@code bribery.bought}</li>
 *   <li><b>Burglary</b>: {@code burglary.soft_landing}, {@code burglary.make_yourself_at_home}, {@code burglary.swap}, {@code burglary.ghost}</li>
 *   <li><b>Carousing</b>: {@code carousing.on_the_house}, {@code carousing.drinking_contest}, {@code carousing.last_one_standing}</li>
 *   <li><b>Hoarding</b>: {@code hoarding.just_in_case}, {@code hoarding.bulk_lot}, {@code hoarding.hoard_glare}</li>
 * </ul>
 */
public final class OddJobsWaveFivePerks {
    public static final String BIRDSONG = "bird_feeding.birdsong",
            SCOUT_BIRD = "bird_feeding.scout_bird",
            MURMURATION = "bird_feeding.murmuration",
            MANACLES = "bounty_hunting.manacles",
            STAKEOUT = "bounty_hunting.stakeout",
            RETAINER = "bounty_hunting.retainer",
            IOU = "bribery.iou",
            WAVE_THROUGH = "bribery.wave_through",
            BOUGHT = "bribery.bought",
            SOFT_LANDING = "burglary.soft_landing",
            MAKE_YOURSELF_AT_HOME = "burglary.make_yourself_at_home",
            SWAP = "burglary.swap",
            GHOST = "burglary.ghost",
            ON_THE_HOUSE = "carousing.on_the_house",
            DRINKING_CONTEST = "carousing.drinking_contest",
            LAST_ONE_STANDING = "carousing.last_one_standing",
            JUST_IN_CASE = "hoarding.just_in_case",
            BULK_LOT = "hoarding.bulk_lot",
            HOARD_GLARE = "hoarding.hoard_glare";

    static final String IOU_KEY = "exile_bribery_iou",
            TAVERN_MUG_KEY = "exile_tavern_mug",
            RETAINER_WEEK_KEY = "exile_retainer_week",
            ON_HOUSE_DAY_KEY = "exile_on_house_day",
            JUST_IN_CASE_DAY_KEY = "exile_just_in_case_day",
            BULK_LOT_KEY = "exile_bulk_lot";

    private OddJobsWaveFivePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onFall);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onFinishUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onTick);
    }

    /** Bribery IOU: creates a credit note signed for a week's grace. */
    public static ItemStack makeIou(long dueDay) {
        ItemStack note = new ItemStack(Items.PAPER);
        note.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.bribery_iou"));
        CustomData.update(DataComponents.CUSTOM_DATA, note, tag -> tag.putLong(IOU_KEY, dueDay));
        return note;
    }

    public static boolean isIou(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(IOU_KEY);
    }

    /** Carousing On the House: builds a complimentary tavern mug. */
    public static ItemStack makeTavernMug() {
        ItemStack mug = new ItemStack(Items.HONEY_BOTTLE);
        mug.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.tavern_mug"));
        CustomData.update(DataComponents.CUSTOM_DATA, mug, tag -> tag.putBoolean(TAVERN_MUG_KEY, true));
        return mug;
    }

    public static boolean isTavernMug(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(TAVERN_MUG_KEY);
    }

    static boolean isWorthlessDecoy(ItemStack stack) {
        return stack.is(Items.COBBLESTONE) || stack.is(Items.DIRT) || stack.is(Items.STICK) || stack.is(Items.PAPER);
    }

    static boolean isDrink(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.HONEY_BOTTLE) || stack.is(Items.POTION) || stack.is(Items.MILK_BUCKET) || isTavernMug(stack)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("ale") || path.contains("beer") || path.contains("wine") || path.contains("mead")
                || path.contains("cider") || path.contains("mug") || path.contains("tea");
    }

    static boolean isCoinLike(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Tags.Items.NUGGETS_GOLD) || stack.is(Tags.Items.INGOTS_GOLD)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("coin") || path.contains("bead");
    }

    /** Birdsong, Murmuration, and Hoarding Just in Case item activations. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = e.getItemStack();

        // 1. Birdsong: crouch-whistle with seeds or empty hand to summon nearby birds
        if ((held.isEmpty() || held.is(Items.WHEAT_SEEDS)) && ExileSkills.has(p, BIRDSONG)) {
            int called = 0;
            for (Mob bird : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24.0),
                    m -> m instanceof Parrot || m instanceof Chicken)) {
                bird.getNavigation().moveTo(p.getX(), p.getY(), p.getZ(), 1.3);
                called++;
            }
            if (called > 0) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                Cue.burst(level, p.getEyePosition(), SoundEvents.PARROT_AMBIENT, 0.8F, 1.3F, ParticleTypes.NOTE, 5);
                ExileXp.awardFirst(p, Skill.named("bird_feeding"), 3.0, "birdsong:" + (level.getDayTime() / 24000L));
                return;
            }
        }

        // 2. Murmuration: crouch-wave a feather when birds are nearby to blind hostiles beneath the flock
        if (held.is(Items.FEATHER) && ExileSkills.has(p, MURMURATION)) {
            long birds = level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(18.0),
                    m -> m instanceof Parrot || m instanceof Chicken).size();
            if (birds >= 1) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(14.0), LivingEntity::isAlive)) {
                    m.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 0));
                }
                if (!p.getAbilities().instabuild) held.shrink(1);
                Cue.burst(level, p.position().add(0, 2.5, 0), SoundEvents.PARROT_FLY, 1.0F, 0.9F, ParticleTypes.CLOUD, 14);
                ExileXp.awardFirst(p, Skill.named("bird_feeding"), 5.0, "murmuration:" + (level.getDayTime() / 24000L));
                return;
            }
        }

        // 3. Just in Case: once a day, crouch-use a bundle to pull stocked emergency supplies from home
        if (held.is(Items.BUNDLE) && ExileSkills.has(p, JUST_IN_CASE)) {
            long day = level.getDayTime() / 24000L;
            long last = p.getPersistentData().getLong(JUST_IN_CASE_DAY_KEY);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (last == day) {
                Cue.no(p, Why.TIME);
                return;
            }
            p.getPersistentData().putLong(JUST_IN_CASE_DAY_KEY, day);
            ItemStack supply = new ItemStack(Items.TORCH, 4);
            if (!p.getInventory().add(supply)) p.drop(supply, false);
            ItemStack ration = new ItemStack(Items.BREAD, 2);
            if (!p.getInventory().add(ration)) p.drop(ration, false);
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("hoarding"), 4.0, "just_in_case:" + day);
        }
    }

    /** Scout Bird, Manacles, IOU, Wave Through, Bought, Drinking Contest, Bulk Lot, and Retainer entity interactions. */
    private static void onEntityUse(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        Entity target = e.getTarget();
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // 1. Scout Bird: sneak-use spyglass or seeds on a bird to scout hostiles within 32 blocks
        if ((target instanceof Parrot || target instanceof Chicken)
                && (held.is(Items.SPYGLASS) || held.is(Items.WHEAT_SEEDS))
                && ExileSkills.has(p, SCOUT_BIRD)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(32.0), LivingEntity::isAlive)) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
            }
            Cue.burst(level, target.position().add(0, 0.6, 0), SoundEvents.PARROT_FLY, 0.8F, 1.35F, ParticleTypes.END_ROD, 6);
            ExileXp.awardFirst(p, Skill.named("bird_feeding"), 4.0, "scout_bird");
            return;
        }

        // 2. Manacles: sneak-use iron chains on a hostile mob to cuff it in place
        if (target instanceof Monster m && held.is(Items.CHAIN) && ExileSkills.has(p, MANACLES)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 4));
            m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
            if (!p.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, m.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.9F, 0.85F);
            ExileXp.awardFirst(p, Skill.named("bounty_hunting"), 5.0, "manacles:" + BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()));
            return;
        }

        // 3. Bought: sneak-use gold ingot on a guard/iron golem to redirect patrols elsewhere
        if (target instanceof IronGolem golem && held.is(Tags.Items.INGOTS_GOLD) && ExileSkills.has(p, BOUGHT)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            golem.stopBeingAngry();
            for (Monster patroller : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(24.0), LivingEntity::isAlive)) {
                patroller.setTarget(null);
            }
            Cue.done(level, golem.blockPosition());
            ExileXp.awardFirst(p, Skill.named("bribery"), 6.0, "bought");
            return;
        }

        // 4. Wave Through: sneak-use coin/gold nugget on a guard or villager to wave your group through unsearched
        if ((target instanceof IronGolem || target instanceof AbstractVillager) && isCoinLike(held)
                && ExileSkills.has(p, WAVE_THROUGH)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
                ally.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200, 0, true, false, true));
            }
            level.playSound(null, target.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.3F);
            ExileXp.awardFirst(p, Skill.named("bribery"), 4.0, "wave_through");
            return;
        }

        // 5. IOU: sneak-use paper on a villager/guard to bribe on credit (repayable within a week)
        if ((target instanceof AbstractVillager || target instanceof IronGolem) && held.is(Items.PAPER)
                && ExileSkills.has(p, IOU)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            long due = (level.getDayTime() / 24000L) + 7L;
            ItemStack note = makeIou(due);
            if (!p.getInventory().add(note)) p.drop(note, false);
            p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 2400, 0, true, false, true));
            level.playSound(null, target.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.0F);
            ExileXp.awardFirst(p, Skill.named("bribery"), 4.0, "iou");
            return;
        }

        // 6. Drinking Contest: sneak-use a drink on a villager/townsperson to challenge them for their purse
        if (target instanceof AbstractVillager && isDrink(held) && ExileSkills.has(p, DRINKING_CONTEST)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            ItemStack purse = new ItemStack(Items.GOLD_NUGGET, 3);
            if (!p.getInventory().add(purse)) p.drop(purse, false);
            Cue.burst(level, target.position().add(0, 1.4, 0), SoundEvents.GENERIC_DRINK, 0.8F, 1.1F, ParticleTypes.NOTE, 6);
            ExileXp.awardFirst(p, Skill.named("carousing"), 5.0, "drinking_contest:" + (level.getDayTime() / 24000L));
            return;
        }

        // 7. Bulk Lot: sneak-use a full stack (64) on a villager/merchant to sell as one wholesale lot
        if (target instanceof AbstractVillager && held.getCount() >= 64 && ExileSkills.has(p, BULK_LOT)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putBoolean(BULK_LOT_KEY, true));
            ItemStack rebate = new ItemStack(Items.GOLD_NUGGET, 4);
            if (!p.getInventory().add(rebate)) p.drop(rebate, false);
            Cue.done(level, target.blockPosition());
            ExileXp.awardFirst(p, Skill.named("hoarding"), 5.0, "bulk_lot:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
            return;
        }

        // 8. Retainer: bare-handed crouch with a townsperson once per week to draw your bounty retainer
        if (target instanceof AbstractVillager && held.isEmpty() && ExileSkills.has(p, RETAINER)) {
            long week = (level.getDayTime() / 24000L) / 7L;
            if (p.getPersistentData().getLong(RETAINER_WEEK_KEY) < week + 1L) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                p.getPersistentData().putLong(RETAINER_WEEK_KEY, week + 1L);
                ItemStack pay = new ItemStack(Items.GOLD_NUGGET, 6);
                if (!p.getInventory().add(pay)) p.drop(pay, false);
                Cue.done(level, target.blockPosition());
                ExileXp.awardFirst(p, Skill.named("bounty_hunting"), 5.0, "retainer:" + week);
            }
        }
    }

    /** Burglary Swap, Ghost, Make Yourself at Home, and Carousing On the House block interactions. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // 1. Make Yourself at Home: napping in a stranger's bed quietly restores health and saturation
        if (state.is(BlockTags.BEDS) && !Houses.inHome(p, pos) && ExileSkills.has(p, MAKE_YOURSELF_AT_HOME)) {
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0, true, false, false));
            p.getFoodData().eat(2, 0.4F);
            ExileXp.awardFirst(p, Skill.named("burglary"), 3.0, "make_home:" + (level.getDayTime() / 24000L));
            return;
        }

        if (!p.isSecondaryUseActive()) return;

        // 2. On the House: once per day, bare-hand sneak-use a barrel or keg to pour your free daily drink
        if (held.isEmpty() && (state.is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN) || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("keg"))
                && ExileSkills.has(p, ON_THE_HOUSE)) {
            long day = level.getDayTime() / 24000L;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (p.getPersistentData().getLong(ON_HOUSE_DAY_KEY) == day) {
                Cue.no(p, pos, Why.TIME);
                return;
            }
            p.getPersistentData().putLong(ON_HOUSE_DAY_KEY, day);
            ItemStack mug = makeTavernMug();
            if (!p.getInventory().add(mug)) p.drop(mug, false);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.7F, 1.1F);
            ExileXp.awardFirst(p, Skill.named("carousing"), 4.0, "on_the_house:" + day);
            return;
        }

        // 3. Swap: sneak-use a worthless decoy on a chest/barrel to swap it in for a real item inside
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof Container box && isWorthlessDecoy(held) && ExileSkills.has(p, SWAP)) {
            for (int i = 0; i < box.getContainerSize(); i++) {
                ItemStack inside = box.getItem(i);
                if (!inside.isEmpty() && !isWorthlessDecoy(inside)) {
                    e.setCanceled(true);
                    e.setCancellationResult(InteractionResult.SUCCESS);
                    ItemStack taken = inside.copy();
                    box.setItem(i, held.copyWithCount(1));
                    box.setChanged();
                    if (!p.getAbilities().instabuild) held.shrink(1);
                    if (!p.getInventory().add(taken)) p.drop(taken, false);
                    ExileXp.awardFirst(p, Skill.named("burglary"), 5.0, "swap:" + BuiltInRegistries.ITEM.getKey(taken.getItem()));
                    return;
                }
            }
        }

        // 4. Ghost: crouching at a container unseen keeps the raid silent and veils your exit
        if (be instanceof Container && held.isEmpty() && ExileSkills.has(p, GHOST)) {
            boolean seen = !level.getEntitiesOfClass(AbstractVillager.class, new AABB(pos).inflate(6.0), LivingEntity::isAlive).isEmpty();
            if (!seen) {
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80, 0, true, false, false));
                ExileXp.awardFirst(p, Skill.named("burglary"), 4.0, "ghost:" + pos.asLong());
            }
        }
    }

    /** Soft Landing: drops up to 4.5 blocks make no noise and deal no harm. */
    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (e.getDistance() <= 4.5F && ExileSkills.has(p, SOFT_LANDING)) {
            e.setCanceled(true);
            e.setDamageMultiplier(0F);
        }
    }

    /** Last One Standing: clears your drink's nausea/hangover and passes it to whoever drank beside you. */
    private static void onFinishUse(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (!isDrink(e.getItem()) || !ExileSkills.has(p, LAST_ONE_STANDING)) return;
        if (p.hasEffect(MobEffects.CONFUSION)) p.removeEffect(MobEffects.CONFUSION);
        ServerLevel level = p.serverLevel();
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8.0),
                x -> x != p && x.isAlive())) {
            other.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0));
            break;
        }
        ExileXp.awardFirst(p, Skill.named("carousing"), 4.0, "last_standing:" + (level.getDayTime() / 24000L));
    }

    /** Stakeout (dusk ambush sense for raiders/captains) and Hoard Glare (hostiles dazzled by your hoard). */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 80 != 19 || !p.isAlive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();

        // Stakeout: crouching at dusk highlights nearby raiders/captains and sharpens ambush readiness
        long tod = level.getDayTime() % 24000L;
        if (p.isCrouching() && tod >= 11500L && tod <= 14500L && ExileSkills.has(p, STAKEOUT)) {
            boolean found = false;
            for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(32.0),
                    x -> x instanceof Raider || x.hasCustomName())) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0));
                found = true;
            }
            if (found) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 200, 0, true, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 160, 0, true, false, true));
            }
        }

        // Hoard Glare: carrying a glittering hoard dazzles nearby hostiles
        if (ExileSkills.has(p, HOARD_GLARE) && hoardValue(p) >= 16) {
            for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
            }
        }
    }

    static int hoardValue(ServerPlayer p) {
        int total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (isCoinLike(s) || s.is(Tags.Items.GEMS)) total += s.getCount();
        }
        return total;
    }
}
