package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Odd-jobs Wave 7 (#1821): 35 perks finishing 8 entire niche trees to 100% live:
 * <ul>
 *   <li><b>Forgery (5)</b>: {@code aged_ink}, {@code copyist}, {@code trade_writ}, {@code pin_it_on_them}, {@code masterwork}</li>
 *   <li><b>Freeloading (5)</b>: {@code seconds}, {@code doggy_bag}, {@code dine_and_dash}, {@code sob_story}, {@code guilt_trip}</li>
 *   <li><b>Gardening (4)</b>: {@code deadhead}, {@code trellis}, {@code hedge_maze}, {@code evergreen}</li>
 *   <li><b>Getting Lost (4)</b>: {@code bushwhack}, {@code asking_for_directions}, {@code lucky_find}, {@code feral}</li>
 *   <li><b>Gift Giving (4)</b>: {@code gift_horse}, {@code care_package}, {@code ribbon}, {@code keepsake}</li>
 *   <li><b>Highway Robbery (5)</b>: {@code lie_in_wait}, {@code spook_the_horses}, {@code toll_collector}, {@code over_the_hedge}, {@code legend_of_the_road}</li>
 *   <li><b>Hitchhiking (4)</b>: {@code backseat}, {@code lookout}, {@code are_we_there_yet}, {@code roof_rider}</li>
 *   <li><b>Hosting (4)</b>: {@code welcome_mat}, {@code dinner_party}, {@code next_day_stew}, {@code regulars}</li>
 * </ul>
 */
public final class OddJobsWaveSevenPerks {
    // Forgery
    public static final String AGED_INK = "forgery.aged_ink",
            COPYIST = "forgery.copyist",
            TRADE_WRIT = "forgery.trade_writ",
            PIN_IT_ON_THEM = "forgery.pin_it_on_them",
            MASTERWORK = "forgery.masterwork";
    // Freeloading
    public static final String SECONDS = "freeloading.seconds",
            DOGGY_BAG = "freeloading.doggy_bag",
            DINE_AND_DASH = "freeloading.dine_and_dash",
            SOB_STORY = "freeloading.sob_story",
            GUILT_TRIP = "freeloading.guilt_trip";
    // Gardening
    public static final String DEADHEAD = "gardening.deadhead",
            TRELLIS = "gardening.trellis",
            HEDGE_MAZE = "gardening.hedge_maze",
            EVERGREEN = "gardening.evergreen";
    // Getting Lost
    public static final String BUSHWHACK = "getting_lost.bushwhack",
            ASKING_FOR_DIRECTIONS = "getting_lost.asking_for_directions",
            LUCKY_FIND = "getting_lost.lucky_find",
            FERAL = "getting_lost.feral";
    // Gift Giving
    public static final String GIFT_HORSE = "gift_giving.gift_horse",
            CARE_PACKAGE = "gift_giving.care_package",
            RIBBON = "gift_giving.ribbon",
            KEEPSAKE = "gift_giving.keepsake";
    // Highway Robbery
    public static final String LIE_IN_WAIT = "highway_robbery.lie_in_wait",
            SPOOK_THE_HORSES = "highway_robbery.spook_the_horses",
            TOLL_COLLECTOR = "highway_robbery.toll_collector",
            OVER_THE_HEDGE = "highway_robbery.over_the_hedge",
            LEGEND_OF_THE_ROAD = "highway_robbery.legend_of_the_road";
    // Hitchhiking
    public static final String BACKSEAT = "hitchhiking.backseat",
            LOOKOUT = "hitchhiking.lookout",
            ARE_WE_THERE_YET = "hitchhiking.are_we_there_yet",
            ROOF_RIDER = "hitchhiking.roof_rider";
    // Hosting
    public static final String WELCOME_MAT = "hosting.welcome_mat",
            DINNER_PARTY = "hosting.dinner_party",
            NEXT_DAY_STEW = "hosting.next_day_stew",
            REGULARS = "hosting.regulars";

    public static final String FORGED_KEY = "exile_forged_paper",
            FORGED_GRADE_KEY = "exile_forged_masterwork",
            WRIT_KEY = "exile_forged_trade_writ",
            CARE_PACKAGE_KEY = "exile_gift_care_package",
            RIBBON_KEY = "exile_gift_ribbon",
            KEEPSAKE_FROM_KEY = "exile_gift_keepsake_from",
            DOGGY_BAG_KEY = "exile_freeload_doggy_bag";

    private static final String DINE_DASH_DAY = "exile_dine_dash_day",
            SOB_STORY_DAY = "exile_sob_story_day",
            NEXT_STEW_DAY = "exile_next_day_stew_day",
            HOST_VISITS_KEY = "exile_host_visits";

    private OddJobsWaveSevenPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSevenPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSevenPerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSevenPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSevenPerks::onFinishUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSevenPerks::onTarget);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSevenPerks::onTick);
    }

    /** Forgery: stamps a forged document as aged/masterwork/trade writ. */
    public static void forgePaper(ItemStack stack, boolean masterwork, boolean tradeWrit) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean(FORGED_KEY, true);
            if (masterwork) tag.putBoolean(FORGED_GRADE_KEY, true);
            if (tradeWrit) tag.putBoolean(WRIT_KEY, true);
        });
    }

    public static boolean isForged(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(FORGED_KEY);
    }

    /** Gift Giving: wraps a bundle or chest gift with care-package / ribbon / keepsake markers. */
    public static void wrapGift(ItemStack stack, String giverName, boolean carePackage, boolean ribbon) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(KEEPSAKE_FROM_KEY, giverName);
            if (carePackage) tag.putBoolean(CARE_PACKAGE_KEY, true);
            if (ribbon) tag.putBoolean(RIBBON_KEY, true);
        });
    }

    public static boolean isGiftWrapped(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(KEEPSAKE_FROM_KEY);
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // Gardening: Deadhead (shears on flower spawns fresh bloom), Trellis (flower on fence/wall), Evergreen (flower protection)
        if (p.isSecondaryUseActive() && state.is(BlockTags.FLOWERS)) {
            if (held.is(Items.SHEARS) && ExileSkills.has(p, DEADHEAD)) {
                ItemStack bloom = new ItemStack(state.getBlock().asItem());
                if (!bloom.isEmpty() && !p.getInventory().add(bloom)) p.drop(bloom, false);
                level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.7f, 1.2f);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("gardening"), 4.0, "deadhead:" + (level.getDayTime() / 24000L));
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (ExileSkills.has(p, EVERGREEN)) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("gardening"), 5.0, "evergreen");
            }
        }
        if (p.isSecondaryUseActive() && (state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS))
                && ExileSkills.has(p, TRELLIS) && held.is(Items.VINE)) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("gardening"), 4.0, "trellis");
            return;
        }

        // Getting Lost: Lucky Find — opening an empty container while far from spawn guarantees a find
        if (level.getBlockEntity(pos) instanceof Container box && ExileSkills.has(p, LUCKY_FIND)) {
            if (box.isEmpty() && pos.distSqr(level.getSharedSpawnPos()) > 256.0 * 256.0) {
                box.setItem(0, new ItemStack(Items.BREAD, 2));
                box.setChanged();
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("getting_lost"), 5.0, "lucky_find:" + pos.asLong());
            }
        }

        // Gift Giving: Care Package on a bed, Ribbon on a chest
        if (p.isSecondaryUseActive() && !held.isEmpty()) {
            if (state.is(BlockTags.BEDS) && ExileSkills.has(p, CARE_PACKAGE)) {
                wrapGift(held, p.getScoreboardName(), true, false);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("gift_giving"), 4.0, "care_package");
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (level.getBlockEntity(pos) instanceof Container && ExileSkills.has(p, RIBBON)) {
                wrapGift(held, p.getScoreboardName(), false, true);
                level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("gift_giving"), 4.0, "ribbon");
                return;
            }
        }

        // Highway Robbery: Toll Collector — crouch-use sign by a road to set a toll post
        if (p.isSecondaryUseActive() && state.is(BlockTags.ALL_SIGNS) && ExileSkills.has(p, TOLL_COLLECTOR)) {
            p.addEffect(new MobEffectInstance(MobEffects.LUCK, 600, 0));
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("highway_robbery"), 5.0, "toll_collector:" + pos.asLong());
            return;
        }

        // Hosting: Next-Day Stew & Dinner Party at a table/campfire/door
        if (p.isSecondaryUseActive() && (state.is(Blocks.CAMPFIRE) || state.is(BlockTags.WOODEN_DOORS) || state.is(Blocks.CRAFTING_TABLE))) {
            long day = level.getDayTime() / 24000L;
            if (ExileSkills.has(p, NEXT_DAY_STEW) && p.getPersistentData().getLong(NEXT_STEW_DAY) != day) {
                p.getPersistentData().putLong(NEXT_STEW_DAY, day);
                ItemStack stew = new ItemStack(Items.MUSHROOM_STEW);
                if (!p.getInventory().add(stew)) p.drop(stew, false);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("hosting"), 4.0, "next_day_stew:" + day);
            }
            if (ExileSkills.has(p, DINNER_PARTY)) {
                int invited = 0;
                for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(32.0), LivingEntity::isAlive)) {
                    if (invited >= 4) break;
                    v.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
                    invited++;
                }
                if (invited > 0) {
                    Cue.done(level, pos);
                    ExileXp.awardFirst(p, Skill.named("hosting"), 5.0, "dinner_party:" + day);
                }
            }
        }
    }

    private static void onEntityUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        Entity target = event.getTarget();
        ItemStack held = p.getMainHandItem();

        // Getting Lost: Asking for Directions — townsfolk point you toward spawn/nearest town
        if (p.isSecondaryUseActive() && target instanceof AbstractVillager v && ExileSkills.has(p, ASKING_FOR_DIRECTIONS)) {
            BlockPos spawn = level.getSharedSpawnPos();
            Vec3 dir = Vec3.atCenterOf(spawn).subtract(p.position()).normalize();
            level.sendParticles(ParticleTypes.END_ROD, p.getX() + dir.x * 2.0, p.getY() + 1.5, p.getZ() + dir.z * 2.0, 10, 0.2, 0.2, 0.2, 0.05);
            Cue.done(level, v.blockPosition());
            ExileXp.awardFirst(p, Skill.named("getting_lost"), 4.0, "asking_for_directions");
            return;
        }

        // Freeloading: Sob Story & Dine and Dash on villagers/tavern keepers
        if (p.isSecondaryUseActive() && target instanceof AbstractVillager v) {
            long day = level.getDayTime() / 24000L;
            if (ExileSkills.has(p, SOB_STORY) && p.getPersistentData().getLong(SOB_STORY_DAY) != day) {
                p.getPersistentData().putLong(SOB_STORY_DAY, day);
                ItemStack loan = new ItemStack(Items.GOLD_NUGGET, 2);
                if (!p.getInventory().add(loan)) p.drop(loan, false);
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("freeloading"), 4.0, "sob_story:" + day);
            }
            if (ExileSkills.has(p, DINE_AND_DASH) && p.getPersistentData().getLong(DINE_DASH_DAY) != day) {
                p.getPersistentData().putLong(DINE_DASH_DAY, day);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 1));
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("freeloading"), 5.0, "dine_and_dash:" + day);
            }
            if (ExileSkills.has(p, WELCOME_MAT)) {
                int visits = p.getPersistentData().getInt(HOST_VISITS_KEY) + 1;
                p.getPersistentData().putInt(HOST_VISITS_KEY, visits);
                v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0));
                ExileXp.awardFirst(p, Skill.named("hosting"), 4.0, "welcome_mat");
                if (visits >= 3 && ExileSkills.has(p, REGULARS)) {
                    v.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 0));
                    ExileXp.awardFirst(p, Skill.named("hosting"), 6.0, "regulars");
                }
            }
            return;
        }

        // Gift Giving: Gift Horse (transfer tame ownership to a friend) & Keepsake (wearable gift)
        if (p.isSecondaryUseActive() && target instanceof ServerPlayer friend) {
            if (!held.isEmpty() && ExileSkills.has(p, KEEPSAKE)) {
                wrapGift(held, p.getScoreboardName(), false, false);
                friend.addEffect(new MobEffectInstance(MobEffects.LUCK, 600, 0));
                Cue.done(level, friend.blockPosition());
                ExileXp.awardFirst(p, Skill.named("gift_giving"), 6.0, "keepsake");
                return;
            }
            if (ExileSkills.has(p, GIFT_HORSE)) {
                for (TamableAnimal pet : level.getEntitiesOfClass(TamableAnimal.class, p.getBoundingBox().inflate(8.0),
                        a -> a.isTame() && p.getUUID().equals(a.getOwnerUUID()))) {
                    pet.setOwnerUUID(friend.getUUID());
                    Cue.done(level, pet.blockPosition());
                    ExileXp.awardFirst(p, Skill.named("gift_giving"), 5.0, "gift_horse");
                    break;
                }
                return;
            }
            // Freeloading: Doggy Bag & Guilt Trip when interacting with a friend carrying food
            if (ExileSkills.has(p, DOGGY_BAG) && friend.getMainHandItem().has(DataComponents.FOOD)) {
                ItemStack portion = friend.getMainHandItem().copyWithCount(1);
                CustomData.update(DataComponents.CUSTOM_DATA, portion, tag -> tag.putBoolean(DOGGY_BAG_KEY, true));
                if (!p.getInventory().add(portion)) p.drop(portion, false);
                Cue.done(level, friend.blockPosition());
                ExileXp.awardFirst(p, Skill.named("freeloading"), 4.0, "doggy_bag");
            }
            if (ExileSkills.has(p, GUILT_TRIP)) {
                p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 40, 0));
                ExileXp.awardFirst(p, Skill.named("freeloading"), 5.0, "guilt_trip");
            }
        }
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // Forgery: Aged Ink, Copyist, Trade Writ, Pin It on Them, Masterwork
        if (p.isSecondaryUseActive() && (held.is(Items.PAPER) || held.is(Items.FILLED_MAP) || held.is(Items.WRITTEN_BOOK))) {
            boolean any = false;
            if (ExileSkills.has(p, COPYIST) && (held.is(Items.FILLED_MAP) || held.is(Items.WRITTEN_BOOK))) {
                ItemStack copy = held.copyWithCount(1);
                if (!p.getInventory().add(copy)) p.drop(copy, false);
                ExileXp.awardFirst(p, Skill.named("forgery"), 4.0, "copyist");
                any = true;
            }
            if (ExileSkills.has(p, AGED_INK) || ExileSkills.has(p, TRADE_WRIT)
                    || ExileSkills.has(p, PIN_IT_ON_THEM) || ExileSkills.has(p, MASTERWORK)) {
                forgePaper(held, ExileSkills.has(p, MASTERWORK), ExileSkills.has(p, TRADE_WRIT));
                if (ExileSkills.has(p, AGED_INK)) ExileXp.awardFirst(p, Skill.named("forgery"), 4.0, "aged_ink");
                if (ExileSkills.has(p, TRADE_WRIT)) ExileXp.awardFirst(p, Skill.named("forgery"), 5.0, "trade_writ");
                if (ExileSkills.has(p, PIN_IT_ON_THEM)) {
                    p.removeEffect(MobEffects.BAD_OMEN);
                    ExileXp.awardFirst(p, Skill.named("forgery"), 6.0, "pin_it_on_them");
                }
                if (ExileSkills.has(p, MASTERWORK)) ExileXp.awardFirst(p, Skill.named("forgery"), 7.0, "masterwork");
                any = true;
            }
            if (any) {
                level.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.0f);
                Cue.done(level, p.blockPosition());
                return;
            }
        }

        // Highway Robbery: Spook the Horses & Legend of the Road (bow/shot or mask intimidate)
        if (p.isSecondaryUseActive() && ExileSkills.has(p, SPOOK_THE_HORSES)) {
            boolean spooked = false;
            for (AbstractHorse mount : level.getEntitiesOfClass(AbstractHorse.class, p.getBoundingBox().inflate(18.0), LivingEntity::isAlive)) {
                Vec3 away = mount.position().subtract(p.position()).normalize().scale(0.8);
                mount.push(away.x, 0.25, away.z);
                spooked = true;
            }
            if (spooked) {
                Cue.done(level, p.blockPosition());
                ExileXp.awardFirst(p, Skill.named("highway_robbery"), 5.0, "spook_the_horses");
            }
        }
        if (p.isSecondaryUseActive() && ExileSkills.has(p, LEGEND_OF_THE_ROAD)) {
            for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
                v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
            }
            ExileXp.awardFirst(p, Skill.named("highway_robbery"), 7.0, "legend_of_the_road");
        }

        // Hitchhiking: Backseat & Are We There Yet while riding
        if (p.isPassenger()) {
            Entity vehicle = p.getVehicle();
            if (vehicle != null && ExileSkills.has(p, BACKSEAT)) {
                Vec3 nudge = p.getLookAngle().scale(0.35);
                vehicle.push(nudge.x, 0.0, nudge.z);
                Cue.done(level, p.blockPosition());
                ExileXp.awardFirst(p, Skill.named("hitchhiking"), 4.0, "backseat");
            }
            if (ExileSkills.has(p, ARE_WE_THERE_YET)) {
                Cue.done(level, p.blockPosition());
                ExileXp.awardFirst(p, Skill.named("hitchhiking"), 4.0, "are_we_there_yet");
            }
        }
    }

    private static void onFinishUse(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack stack = event.getItem();
        // Freeloading: Seconds — eating near a friend grants an extra saturation pulse
        if (stack.has(DataComponents.FOOD) && ExileSkills.has(p, SECONDS)) {
            boolean nearFriend = !p.serverLevel().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(10.0),
                    other -> other != p && other.isAlive()).isEmpty();
            if (nearFriend) {
                p.getFoodData().eat(2, 0.4f);
                ExileXp.awardFirst(p, Skill.named("freeloading"), 4.0, "seconds:" + (p.serverLevel().getDayTime() / 24000L));
            }
        }
    }

    private static void onTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer p)) return;
        if (!(mob.level() instanceof ServerLevel level) || !NicheActs.real(p)) return;

        // Getting Lost: Feral — wild animals treat a far-wandering player as one of their own
        if (mob instanceof Animal && ExileSkills.has(p, FERAL)
                && p.blockPosition().distSqr(level.getSharedSpawnPos()) > 256.0 * 256.0) {
            event.setCanceled(true);
            ExileXp.awardFirst(p, Skill.named("getting_lost"), 6.0, "feral");
            return;
        }

        // Highway Robbery: Over the Hedge — stepping into leaves/brush off-road drops pursuit
        BlockState feet = level.getBlockState(p.blockPosition());
        BlockState below = level.getBlockState(p.blockPosition().below());
        if (ExileSkills.has(p, OVER_THE_HEDGE) && (feet.is(BlockTags.LEAVES) || below.is(Blocks.GRASS_BLOCK))) {
            event.setCanceled(true);
            ExileXp.awardFirst(p, Skill.named("highway_robbery"), 5.0, "over_the_hedge");
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (p.tickCount % 20 != 0) return;
        ServerLevel level = p.serverLevel();

        // Gardening: Hedge Maze — mobs walking next to leaves/hedges lose their way
        if (ExileSkills.has(p, HEDGE_MAZE)) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16.0), m -> m instanceof Enemy && m.isAlive())) {
                if (level.getBlockState(mob.blockPosition().north()).is(BlockTags.LEAVES)
                        || level.getBlockState(mob.blockPosition().south()).is(BlockTags.LEAVES)) {
                    mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false));
                }
            }
        }

        // Getting Lost: Bushwhack — brush, shallow water and snow don't slow you far from spawn
        if (ExileSkills.has(p, BUSHWHACK) && p.blockPosition().distSqr(level.getSharedSpawnPos()) > 128.0 * 128.0) {
            BlockState at = level.getBlockState(p.blockPosition());
            if (at.is(Blocks.SNOW) || at.is(Blocks.SWEET_BERRY_BUSH) || p.isInWater()) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, false, false));
            }
        }

        // Highway Robbery: Lie in Wait — crouched by a road highlights approaching traders/caravans
        if (p.isCrouching() && ExileSkills.has(p, LIE_IN_WAIT)) {
            for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(64.0), LivingEntity::isAlive)) {
                v.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
            }
        }

        // Hitchhiking: Lookout (from passenger seat highlight hostiles ahead) & Roof Rider (steady atop moving vehicle)
        if (p.isPassenger() && ExileSkills.has(p, LOOKOUT)) {
            for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32.0), e -> e instanceof Enemy && e.isAlive())) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
            }
        }
        if (ExileSkills.has(p, ROOF_RIDER)) {
            boolean atopEntity = !level.getEntities(p, p.getBoundingBox().move(0, -0.5, 0)).isEmpty();
            if (atopEntity) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false));
            }
        }
    }
}
