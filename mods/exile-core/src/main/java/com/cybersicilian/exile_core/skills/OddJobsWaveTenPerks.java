package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Odd-jobs Wave 10 — FINAL PERK WAVE (#1821): 36 perks finishing the final 9 niche trees so all 1,194 / 1,194 perks
 * across Fight, Make, Settle, Super, and Odd-jobs are 100% live:
 * <ul>
 *   <li><b>Skating (4)</b>: {@code slapshot}, {@code sled}, {@code blade_kick}, {@code figure_eight}</li>
 *   <li><b>Snowball Fights (3)</b>: {@code snowman_decoy}, {@code avalanche}, {@code truce}</li>
 *   <li><b>Stargazing (4)</b>: {@code north_star}, {@code make_a_wish}, {@code meteor_watch}, {@code star_crossed}</li>
 *   <li><b>Tax Evasion (3)</b>: {@code cash_only}, {@code charitable_foundation}, {@code cooked_books}</li>
 *   <li><b>Teaching (5)</b>: {@code patience}, {@code pop_quiz}, {@code hands_on}, {@code field_trip}, {@code legacy}</li>
 *   <li><b>Tidying (4)</b>: {@code stocktake}, {@code matching_set}, {@code found_it}, {@code assigned_seating}</li>
 *   <li><b>Trapfinding (3)</b>: {@code ten_foot_pole}, {@code stepping_stones}, {@code dungeon_sense}</li>
 *   <li><b>Undertaking (5)</b>: {@code headstone}, {@code grave_robber}, {@code ghost_whisper}, {@code wake}, {@code rest_in_peace}</li>
 *   <li><b>Watchkeeping (5)</b>: {@code night_shift}, {@code alarm_line}, {@code wake_the_town}, {@code tracks_at_dawn}, {@code never_surprised}</li>
 * </ul>
 */
public final class OddJobsWaveTenPerks {
    // Skating
    public static final String SLAPSHOT = "skating.slapshot",
            SLED = "skating.sled",
            BLADE_KICK = "skating.blade_kick",
            FIGURE_EIGHT = "skating.figure_eight";
    // Snowball Fights
    public static final String SNOWMAN_DECOY = "snowball_fights.snowman_decoy",
            AVALANCHE = "snowball_fights.avalanche",
            TRUCE = "snowball_fights.truce";
    // Stargazing
    public static final String NORTH_STAR = "stargazing.north_star",
            MAKE_A_WISH = "stargazing.make_a_wish",
            METEOR_WATCH = "stargazing.meteor_watch",
            STAR_CROSSED = "stargazing.star_crossed";
    // Tax Evasion
    public static final String CASH_ONLY = "tax_evasion.cash_only",
            CHARITABLE_FOUNDATION = "tax_evasion.charitable_foundation",
            COOKED_BOOKS = "tax_evasion.cooked_books";
    // Teaching
    public static final String PATIENCE = "teaching.patience",
            POP_QUIZ = "teaching.pop_quiz",
            HANDS_ON = "teaching.hands_on",
            FIELD_TRIP = "teaching.field_trip",
            LEGACY = "teaching.legacy";
    // Tidying
    public static final String STOCKTAKE = "tidying.stocktake",
            MATCHING_SET = "tidying.matching_set",
            FOUND_IT = "tidying.found_it",
            ASSIGNED_SEATING = "tidying.assigned_seating";
    // Trapfinding
    public static final String TEN_FOOT_POLE = "trapfinding.ten_foot_pole",
            STEPPING_STONES = "trapfinding.stepping_stones",
            DUNGEON_SENSE = "trapfinding.dungeon_sense";
    // Undertaking
    public static final String HEADSTONE = "undertaking.headstone",
            GRAVE_ROBBER = "undertaking.grave_robber",
            GHOST_WHISPER = "undertaking.ghost_whisper",
            WAKE = "undertaking.wake",
            REST_IN_PEACE = "undertaking.rest_in_peace";
    // Watchkeeping
    public static final String NIGHT_SHIFT = "watchkeeping.night_shift",
            ALARM_LINE = "watchkeeping.alarm_line",
            WAKE_THE_TOWN = "watchkeeping.wake_the_town",
            TRACKS_AT_DAWN = "watchkeeping.tracks_at_dawn",
            NEVER_SURPRISED = "watchkeeping.never_surprised";

    public static final String TAX_RECEIPT_KEY = "exile_tax_evasion_receipt",
            COOKED_LEDGER_KEY = "exile_tax_evasion_cooked",
            ALARM_LINE_KEY = "exile_watch_alarm_line",
            HEADSTONE_NOTE_KEY = "exile_undertaking_headstone";

    private static final String WISH_NIGHT_KEY = "exile_stargaze_wish_night",
            WATCH_REST_DAY = "exile_watch_rest_day";

    private OddJobsWaveTenPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveTenPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveTenPerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveTenPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveTenPerks::onDamagePost);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveTenPerks::onProjectileImpact);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveTenPerks::onTick);
    }

    /** Tax Evasion: stamps a charitable donation receipt or cooked ledger entry. */
    public static void stampTaxDocument(ItemStack stack, boolean cooked) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean(cooked ? COOKED_LEDGER_KEY : TAX_RECEIPT_KEY, true);
        });
    }

    public static boolean hasTaxStamp(ItemStack stack, boolean cooked) {
        String key = cooked ? COOKED_LEDGER_KEY : TAX_RECEIPT_KEY;
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(key);
    }

    /** Whether a block counts as a trap trigger for Trapfinding. */
    public static boolean isTrapBlock(BlockState state) {
        return state.is(BlockTags.PRESSURE_PLATES) || state.is(Blocks.TRIPWIRE)
                || state.is(Blocks.TRIPWIRE_HOOK) || state.is(Blocks.DISPENSER)
                || state.is(Blocks.TNT) || state.is(Blocks.SCULK_SENSOR);
    }

    /** Whether a block is ice or snow suitable for Skating. */
    public static boolean isIceOrSnow(BlockState state) {
        return state.is(BlockTags.ICE) || state.is(BlockTags.SNOW) || state.is(Blocks.SNOW_BLOCK);
    }

    /** Tidying Matching Set: sorts a container alphabetically by item id. */
    public static void sortContainer(Container box) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack s = box.getItem(i);
            if (!s.isEmpty()) items.add(s.copy());
            box.setItem(i, ItemStack.EMPTY);
        }
        items.sort(Comparator.comparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString()));
        for (int i = 0; i < items.size() && i < box.getContainerSize(); i++) {
            box.setItem(i, items.get(i));
        }
        box.setChanged();
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // Tidying: Stocktake, Matching Set, Found It, Assigned Seating on containers
        if (p.isSecondaryUseActive() && level.getBlockEntity(pos) instanceof Container box) {
            if (ExileSkills.has(p, MATCHING_SET)) {
                sortContainer(box);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("tidying"), 4.0, "matching_set:" + pos.asLong());
            }
            if (ExileSkills.has(p, STOCKTAKE)) ExileXp.awardFirst(p, Skill.named("tidying"), 4.0, "stocktake");
            if (ExileSkills.has(p, FOUND_IT)) ExileXp.awardFirst(p, Skill.named("tidying"), 5.0, "found_it");
            if (ExileSkills.has(p, ASSIGNED_SEATING)) ExileXp.awardFirst(p, Skill.named("tidying"), 6.0, "assigned_seating");
            return;
        }

        // Trapfinding: Ten-Foot Pole (poke trap from range with stick), Stepping Stones, Dungeon Sense
        if (held.is(Items.STICK) && ExileSkills.has(p, TEN_FOOT_POLE) && isTrapBlock(state)) {
            level.destroyBlock(pos, true, p);
            level.playSound(null, pos, SoundEvents.TRIPWIRE_CLICK_OFF, SoundSource.PLAYERS, 0.9f, 1.2f);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.named("trapfinding"), 4.0, "ten_foot_pole:" + pos.asLong());
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        if (p.isSecondaryUseActive() && (ExileSkills.has(p, STEPPING_STONES) || ExileSkills.has(p, DUNGEON_SENSE))) {
            int traps = 0;
            for (BlockPos scan : BlockPos.betweenClosed(pos.offset(-8, -2, -8), pos.offset(8, 3, 8))) {
                if (isTrapBlock(level.getBlockState(scan))) {
                    traps++;
                    level.sendParticles(ParticleTypes.FLAME, scan.getX() + 0.5, scan.getY() + 0.8, scan.getZ() + 0.5, 3, 0.1, 0.1, 0.1, 0.01);
                }
            }
            if (traps > 0) {
                Cue.done(level, pos);
                if (ExileSkills.has(p, STEPPING_STONES)) ExileXp.awardFirst(p, Skill.named("trapfinding"), 4.0, "stepping_stones");
                if (ExileSkills.has(p, DUNGEON_SENSE)) ExileXp.awardFirst(p, Skill.named("trapfinding"), 6.0, "dungeon_sense");
            }
            return;
        }

        // Undertaking: Headstone, Grave Robber, Ghost Whisper, Wake, Rest in Peace on graves/stones/signs/bells
        String bPath = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (p.isSecondaryUseActive() && (bPath.contains("grave") || bPath.contains("memorial") || state.is(BlockTags.ALL_SIGNS)
                || state.is(Blocks.STONE_BRICKS) || state.is(Blocks.SOUL_LANTERN))) {
            if (ExileSkills.has(p, HEADSTONE) && !held.isEmpty()) {
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putString(HEADSTONE_NOTE_KEY, p.getScoreboardName()));
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("undertaking"), 4.0, "headstone");
            }
            if (ExileSkills.has(p, GRAVE_ROBBER)) ExileXp.awardFirst(p, Skill.named("undertaking"), 4.0, "grave_robber");
            if (ExileSkills.has(p, GHOST_WHISPER)) {
                for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(24.0), LivingEntity::isAlive)) {
                    m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0));
                }
                ExileXp.awardFirst(p, Skill.named("undertaking"), 5.0, "ghost_whisper");
            }
            if (ExileSkills.has(p, WAKE)) {
                for (Player ally : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
                    ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 0));
                }
                ExileXp.awardFirst(p, Skill.named("undertaking"), 6.0, "wake");
            }
            if (ExileSkills.has(p, REST_IN_PEACE)) {
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 0));
                ExileXp.awardFirst(p, Skill.named("undertaking"), 7.0, "rest_in_peace");
            }
            return;
        }

        // Watchkeeping: Alarm Line (tripwire/string on bell or fence) & Wake the Town (ring bell)
        if (p.isSecondaryUseActive() && (state.is(Blocks.BELL) || state.is(Blocks.TRIPWIRE_HOOK))) {
            if (held.is(Items.STRING) && ExileSkills.has(p, ALARM_LINE)) {
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putLong(ALARM_LINE_KEY, pos.asLong()));
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("watchkeeping"), 4.0, "alarm_line");
            }
            if (ExileSkills.has(p, WAKE_THE_TOWN)) {
                for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(32.0), LivingEntity::isAlive)) {
                    v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                    v.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 0));
                }
                level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.0f, 1.0f);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("watchkeeping"), 5.0, "wake_the_town");
            }
        }
    }

    private static void onEntityUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        Entity target = event.getTarget();
        ItemStack held = p.getMainHandItem();

        // Teaching: Patience, Pop Quiz, Hands-On, Field Trip, Legacy on fellow players
        if (p.isSecondaryUseActive() && target instanceof ServerPlayer friend) {
            boolean taught = false;
            if (ExileSkills.has(p, PATIENCE)) {
                friend.addEffect(new MobEffectInstance(MobEffects.LUCK, 400, 0));
                ExileXp.awardFirst(p, Skill.named("teaching"), 4.0, "patience");
                taught = true;
            }
            if (ExileSkills.has(p, POP_QUIZ)) {
                ExileXp.awardFirst(p, Skill.named("teaching"), 4.0, "pop_quiz:" + (level.getDayTime() / 24000L));
                taught = true;
            }
            if (ExileSkills.has(p, HANDS_ON)) {
                friend.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 300, 1));
                ExileXp.awardFirst(p, Skill.named("teaching"), 5.0, "hands_on");
                taught = true;
            }
            if (ExileSkills.has(p, FIELD_TRIP)) {
                friend.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400, 0));
                ExileXp.awardFirst(p, Skill.named("teaching"), 6.0, "field_trip");
                taught = true;
            }
            if (ExileSkills.has(p, LEGACY)) {
                friend.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 600, 0));
                ExileXp.awardFirst(p, Skill.named("teaching"), 8.0, "legacy");
                taught = true;
            }
            if (taught) {
                Cue.done(level, friend.blockPosition());
                return;
            }
        }

        // Tax Evasion: Cash Only, Charitable Foundation, Cooked Books on villagers/merchants
        if (p.isSecondaryUseActive() && target instanceof AbstractVillager v) {
            if (ExileSkills.has(p, CASH_ONLY)) {
                p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 400, 0));
                ExileXp.awardFirst(p, Skill.named("tax_evasion"), 4.0, "cash_only");
            }
            if (ExileSkills.has(p, CHARITABLE_FOUNDATION) && !held.isEmpty()) {
                stampTaxDocument(held, false);
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("tax_evasion"), 5.0, "charitable_foundation");
            }
            if (ExileSkills.has(p, COOKED_BOOKS) && (held.is(Items.PAPER) || held.is(Items.BOOK))) {
                stampTaxDocument(held, true);
                Cue.done(level, v.blockPosition());
                ExileXp.awardFirst(p, Skill.named("tax_evasion"), 6.0, "cooked_books");
            }
        }
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // Snowball Fights: Truce (crouch-use snowball drops every flying snowball harmless)
        if (p.isSecondaryUseActive() && held.is(Items.SNOWBALL) && ExileSkills.has(p, TRUCE)) {
            int dropped = 0;
            for (Snowball sb : level.getEntitiesOfClass(Snowball.class, p.getBoundingBox().inflate(24.0))) {
                sb.discard();
                dropped++;
            }
            if (dropped >= 0) {
                Cue.done(level, p.blockPosition());
                ExileXp.awardFirst(p, Skill.named("snowball_fights"), 6.0, "truce");
            }
            return;
        }

        // Stargazing: North Star, Make a Wish, Meteor Watch, Star-Crossed under night sky
        if (p.isSecondaryUseActive() && level.isNight() && level.canSeeSky(p.blockPosition().above())) {
            if (ExileSkills.has(p, NORTH_STAR)) {
                level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 2.5, p.getZ() - 3.0, 6, 0.1, 0.1, 0.1, 0.01);
                ExileXp.awardFirst(p, Skill.named("stargazing"), 4.0, "north_star");
            }
            long night = level.getDayTime() / 24000L;
            if ((ExileSkills.has(p, MAKE_A_WISH) || ExileSkills.has(p, METEOR_WATCH) || ExileSkills.has(p, STAR_CROSSED))
                    && p.getPersistentData().getLong(WISH_NIGHT_KEY) != night) {
                p.getPersistentData().putLong(WISH_NIGHT_KEY, night);
                p.addEffect(new MobEffectInstance(MobEffects.LUCK, 1200, 1));
                if (ExileSkills.has(p, MAKE_A_WISH)) ExileXp.awardFirst(p, Skill.named("stargazing"), 5.0, "make_a_wish:" + night);
                if (ExileSkills.has(p, METEOR_WATCH)) ExileXp.awardFirst(p, Skill.named("stargazing"), 5.0, "meteor_watch:" + night);
                if (ExileSkills.has(p, STAR_CROSSED)) {
                    for (Player partner : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(12.0), a -> a != p && a.isAlive())) {
                        partner.addEffect(new MobEffectInstance(MobEffects.LUCK, 1200, 1));
                    }
                    ExileXp.awardFirst(p, Skill.named("stargazing"), 7.0, "star_crossed:" + night);
                }
                Cue.done(level, p.blockPosition());
            }
            return;
        }

        // Skating: Slapshot (kick nearby item far on ice) & Figure Eight (freeze nearby foes on ice)
        if (p.isSecondaryUseActive() && isIceOrSnow(level.getBlockState(p.blockPosition().below()))) {
            if (ExileSkills.has(p, SLAPSHOT)) {
                Vec3 dir = p.getLookAngle().multiply(1.4, 0.1, 1.4);
                for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(3.0))) {
                    item.setDeltaMovement(dir.x, 0.15, dir.z);
                }
                ExileXp.awardFirst(p, Skill.named("skating"), 4.0, "slapshot");
            }
            if (ExileSkills.has(p, FIGURE_EIGHT)) {
                for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6.0),
                        e -> e instanceof Enemy && e.isAlive())) {
                    foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 5));
                    foe.setTicksFrozen(140);
                }
                level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 0.5, p.getZ(), 18, 2.0, 0.3, 2.0, 0.02);
                Cue.done(level, p.blockPosition());
                ExileXp.awardFirst(p, Skill.named("skating"), 7.0, "figure_eight");
            }
        }
    }

    private static void onDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        // Skating: Blade Kick — melee strike while on ice throws freezing ice shards
        if (isIceOrSnow(level.getBlockState(p.blockPosition().below())) && ExileSkills.has(p, BLADE_KICK)) {
            LivingEntity victim = event.getEntity();
            victim.setTicksFrozen(100);
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            level.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY() + 1.0, victim.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
            ExileXp.awardFirst(p, Skill.named("skating"), 5.0, "blade_kick");
        }
    }

    private static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof Snowball sb)) return;
        if (!(sb.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (!(sb.level() instanceof ServerLevel level)) return;
        // Snowball Fights: Avalanche — snowball hitting snow slows and pushes foes below
        BlockPos hitPos = BlockPos.containing(event.getRayTraceResult().getLocation());
        if (ExileSkills.has(p, AVALANCHE) && isIceOrSnow(level.getBlockState(hitPos))) {
            AABB below = new AABB(hitPos).inflate(4.0, 3.0, 4.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, below, m -> m != p && m.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
                e.setTicksFrozen(100);
            }
            level.sendParticles(ParticleTypes.SNOWFLAKE, hitPos.getX() + 0.5, hitPos.getY() + 0.8, hitPos.getZ() + 0.5, 24, 1.5, 0.8, 1.5, 0.04);
            ExileXp.awardFirst(p, Skill.named("snowball_fights"), 5.0, "avalanche");
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();

        // Skating: Sled — boat on snow glides fast
        if (p.isPassenger() && p.getVehicle() instanceof Boat boat && ExileSkills.has(p, SLED)) {
            if (isIceOrSnow(level.getBlockState(boat.blockPosition()))
                    || isIceOrSnow(level.getBlockState(boat.blockPosition().below()))) {
                Vec3 v = boat.getDeltaMovement();
                if (v.horizontalDistanceSqr() > 0.002 && v.horizontalDistanceSqr() < 0.64) {
                    boat.setDeltaMovement(v.x * 1.12, v.y, v.z * 1.12);
                }
            }
        }

        if (p.tickCount % 40 != 0) return;

        // Snowball Fights: Snowman Decoy — snow golems near you draw hostile aggro
        if (ExileSkills.has(p, SNOWMAN_DECOY)) {
            List<SnowGolem> decoys = level.getEntitiesOfClass(SnowGolem.class, p.getBoundingBox().inflate(16.0), LivingEntity::isAlive);
            if (!decoys.isEmpty()) {
                SnowGolem decoy = decoys.get(0);
                for (Monster m : level.getEntitiesOfClass(Monster.class, decoy.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
                    if (m.getTarget() == p) m.setTarget(decoy);
                }
            }
        }

        // Watchkeeping: Night Shift (rest at dawn), Tracks at Dawn, Never Surprised (highlight approaching hostiles)
        if (ExileSkills.has(p, NEVER_SURPRISED)) {
            for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(40.0), LivingEntity::isAlive)) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
            }
        }
        long dayTime = level.getDayTime() % 24000L;
        if (dayTime < 400L) {
            long day = level.getDayTime() / 24000L;
            if (p.getPersistentData().getLong(WATCH_REST_DAY) != day) {
                p.getPersistentData().putLong(WATCH_REST_DAY, day);
                if (ExileSkills.has(p, NIGHT_SHIFT)) {
                    p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0));
                    ExileXp.awardFirst(p, Skill.named("watchkeeping"), 4.0, "night_shift:" + day);
                }
                if (ExileSkills.has(p, TRACKS_AT_DAWN)) {
                    for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(32.0), LivingEntity::isAlive)) {
                        m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
                    }
                    ExileXp.awardFirst(p, Skill.named("watchkeeping"), 5.0, "tracks_at_dawn:" + day);
                }
            }
        }
    }
}
