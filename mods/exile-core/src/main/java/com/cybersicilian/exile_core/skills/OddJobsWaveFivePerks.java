package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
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
            JUST_IN_CASE_DAY_KEY = "exile_just_in_case_day",
            BULK_LOT_KEY = "exile_bulk_lot";

    private OddJobsWaveFivePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onEntityUse);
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

    public static boolean isWorthlessDecoy(ItemStack stack) {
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
        return com.cybersicilian.exile_core.purse.Purse.value(stack) > 0;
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

        if (target instanceof net.minecraft.world.entity.animal.Animal bird && FieldAnimals.bird(bird)
                && FieldAnimals.ours(bird,p) && ExileSkills.has(p,SCOUT_BIRD)
                && (held.is(Items.SPYGLASS) || held.is(Items.WHEAT_SEEDS)) && FieldAnimals.scout(p,bird)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            ExileXp.awardFirst(p, Skill.named("bird_feeding"), 4.0, "scout_bird");
            return;
        }

        // Manacles: crime/Bounty holds a chained named foe for good (#1501).

        // Bought: the real behaviour lives with the law now (#1501).

        // Wave Through: the real behaviour lives with the law now (#1501).

        // Iou: the real behaviour lives with the law now (#1501).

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

        // 8. Retainer is the town's own weekly pay to a hunter who cleared its poster (Exile Legends reeve/Posters, #1501).
    }

    /** Hoard Glare (hostiles dazzled by your hoard). */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 80 != 19 || !p.isAlive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();

        // Stakeout is Exile Legends': a camp's captain rides out to a hunter who waits by it at dusk
        // (raids/CampCrimes, #1553).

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
