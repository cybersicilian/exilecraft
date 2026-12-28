package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.body.Needs;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.skills.BlockSense;
import com.cybersicilian.exile_core.skills.Stance;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Food, calls, field senses and dismounts. The active entries of feats/written.json describe the gestures.
 * characters/feats.json grants the matching verbs, checked through Characters.has. Scout outlines are
 * combined once per second by CharacterVerbs so one sense cannot clear another player's or trait's marks.
 */
public final class WrittenFeatVerbs {
    private static final String SKY_POS = "exile_core:sky_pos", SKY_DIM = "exile_core:sky_dim";
    static final String BONE_CRACKER = "bone_cracker", SECOND_STOMACH = "second_stomach", CHEWER = "chewer",
            DREAMLESS = "dreamless", HISS = "hiss", GROWL = "growl", CLUCK = "cluck", WATER_WITCH = "water_witch",
            GOLD_ITCH = "gold_itch", RUST_NOSE = "rust_nose", WEATHER_HAIR = "weather_hair", DEATH_WATCH = "death_watch",
            SUN_DIAL = "sun_dial", MOON_CALF = "moon_calf", DISMOUNT_ROLL = "dismount_roll";

    /** Emergency calories only. These are no substitute for the nutrients or variety of a meal. */
    record Fare(String feat, Predicate<ItemStack> eats, int calories) {}

    static final List<Fare> FARE = List.of(
            new Fare(BONE_CRACKER, s -> s.is(Items.BONE), 120),
            new Fare(SECOND_STOMACH, s -> s.is(Items.SHORT_GRASS) || s.is(Items.TALL_GRASS) || s.is(ItemTags.LEAVES)
                    || BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().matches("(?:.*_)?bark"), 30),
            new Fare(CHEWER, s -> s.is(Items.LEATHER) || s.is(Items.RABBIT_HIDE) || s.is(CampfireRegistry.RAW_HIDE.get())
                    || s.is(Items.LEATHER_BOOTS), 180));

    static TagKey<Block> c(String path) { return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", path)); }

    static final Predicate<BlockState> GOLD = s -> s.is(c("ores/gold")) || s.is(c("storage_blocks/gold")) || s.is(Blocks.RAW_GOLD_BLOCK);
    static final Predicate<BlockState> IRON = s -> s.is(Blocks.IRON_DOOR) || s.is(Blocks.IRON_BARS) || s.is(Blocks.IRON_TRAPDOOR)
            || s.is(c("ores/iron")) || s.is(Tags.Blocks.CHESTS);
    /** Reaches: how far metal is felt, water dowsed, a charged creeper or a dying creature sensed, a beast cowed. */
    static final int METAL_REACH = 5, WITCH_DEPTH = 5, WEATHER_REACH = 16, DEATH_REACH = 16, RESENSE = 200;
    static final double COW_REACH = 8, COW_AIM = 0.95, FOLLOW_REACH = 10, NEAR_DEATH = 0.25;
    static final int LOOK_UP_TICKS = 20, ROLL_WINDOW = 40;
    static final float LOOK_UP = -60f;

    /** Per player: the last column dowsed, metal last marked and when, the crouch last read, the last dismount. */
    private static final class Feel {
        long dowsed = Long.MIN_VALUE, metal = Long.MIN_VALUE, metalAt, skyFor = -1, bearingFor = -1, dismounted = Long.MIN_VALUE;
    }

    private static final Map<UUID, Feel> FEEL = new ConcurrentHashMap<>();

    private WrittenFeatVerbs() {}

    public static void init() {
        CharacterVerbs.sight(WrittenFeatVerbs::moonHunters);
        CharacterVerbs.sight(WrittenFeatVerbs::deathWatch);
        NeoForge.EVENT_BUS.addListener(WrittenFeatVerbs::onItemUse);
        NeoForge.EVENT_BUS.addListener(WrittenFeatVerbs::onTick);
        NeoForge.EVENT_BUS.addListener(WrittenFeatVerbs::onMount);
        NeoForge.EVENT_BUS.addListener(WrittenFeatVerbs::onFall);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> FEEL.remove(e.getEntity().getUUID()));
    }

    private static boolean has(ServerPlayer p, String verb) { return Characters.has(p, verb); }

    private static Feel feel(ServerPlayer p) { return FEEL.computeIfAbsent(p.getUUID(), k -> new Feel()); }

    /** Pay the same calorie reserve work drains. Needs-free bodies get a stamina bite instead. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack held = e.getItemStack();
        if (held.is(Items.LEATHER_BOOTS) && !p.isShiftKeyDown()) return;
        for (Fare f : FARE) {
            if (!has(p, f.feat()) || !f.eats().test(held)) continue;
            if (p.getCooldowns().isOnCooldown(held.getItem())) return;
            boolean exempt = Needs.off(p);
            var reserve = ExileXp.of(p).calories();
            if (exempt ? Stamina.fraction(p) >= 1 : reserve.fraction() >= 1) return;
            if (!FlawVerbs.acceptBite(p, held)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.FAIL);
                return;
            }
            if (exempt) Stamina.restore(p, Stamina.ROLL_COST);
            else reserve.eat(f.calories());
            FlawVerbs.rememberBite(p, held);
            Item item = held.getItem();
            if (!p.getAbilities().instabuild) held.shrink(1);
            p.getCooldowns().addCooldown(item, 20);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.7f, 0.9f);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || p.tickCount % 10 != 0) return;
        ServerLevel level = p.serverLevel();
        if (has(p, WEATHER_HAIR)) weatherHair(p, level);
        if (p.isShiftKeyDown()) {
            if (has(p, HISS)) hiss(p);
            if (has(p, GROWL)) growl(p);
            if (has(p, SUN_DIAL) || has(p, MOON_CALF)) skyClock(p, level);
        }
        if (p.tickCount % 20 != 0) return;
        if (has(p, CLUCK)) {
            CreatureFeatVerbs.call(p, Chicken.class, FOLLOW_REACH, chicken -> true, 1.0);
        }
        if (has(p, WATER_WITCH)) waterWitch(p, level);
        if (has(p, SUN_DIAL)) rememberSky(p, level);
        if (p.tickCount % 40 != 0) return;
        if (has(p, GOLD_ITCH)) metal(p, level, GOLD, SoundEvents.AMETHYST_BLOCK_CHIME);
        if (has(p, RUST_NOSE)) metal(p, level, IRON, SoundEvents.FOX_SNIFF);
        if (p.tickCount % 100 == 0 && has(p, DREAMLESS)) p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
    }

    /** The mob of {@code type} the player's look rests on, within reach and in sight, or null. */
    static <T extends Mob> T looked(ServerPlayer p, Class<T> type) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        T best = null;
        double bestDot = COW_AIM;
        for (T m : p.serverLevel().getEntitiesOfClass(type, p.getBoundingBox().inflate(COW_REACH), Mob::isAlive)) {
            double dot = m.getEyePosition().subtract(eye).normalize().dot(look);
            if (dot > bestDot && p.hasLineOfSight(m)) {
                bestDot = dot;
                best = m;
            }
        }
        return best;
    }

    /** Hiss: the creeper looked at stops swelling and backs away from you. */
    private static void hiss(ServerPlayer p) {
        Creeper c = looked(p, Creeper.class);
        if (c == null) return;
        c.setSwellDir(-1);
        Vec3 away = c.position().add(c.position().subtract(p.position()).normalize().scale(6));
        c.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.CAT_HISS, SoundSource.PLAYERS, 0.8f, 0.8f);
    }

    /** The caller can seat their own dog or calm a wild wolf attacking them. */
    private static void growl(ServerPlayer p) {
        Wolf w = looked(p, Wolf.class);
        if (w == null) return;
        if (w.isTame()) {
            if (!w.isOwnedBy(p)) return;
            w.setOrderedToSit(true);
            w.setInSittingPose(true);
        } else if (w.isAngry()) {
            if (w.getTarget() != p) return;
            w.stopBeingAngry();
            w.setTarget(null);
        } else {
            return;
        }
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WOLF_GROWL, SoundSource.PLAYERS, 0.6f, 0.7f);
    }

    /** Sun Dial and Moon Calf: once a crouch, a second looking up shows the hour, or the moon's fullness. */
    private static void skyClock(ServerPlayer p, ServerLevel level) {
        Feel f = feel(p);
        long since = Stance.crouchStartedAt(p);
        if (Stance.crouchingFor(p) < LOOK_UP_TICKS || p.getXRot() > LOOK_UP || f.skyFor == since) return;
        boolean day = LocalSky.dayAt(level, p.blockPosition());
        if (day && !has(p, SUN_DIAL) || !day && !has(p, MOON_CALF)) return;
        f.skyFor = since;
        double share = day ? LocalSky.tickOfDayAt(level, p.blockPosition()) / 12_000.0 : level.getMoonBrightness();
        Cue.glance(p, Cue.hands(p), Cue.Gauge.TIME, share, new ItemStack(Items.CLOCK));
    }

    /** Keep the last open-sky bearing on the sleeper, even across a logout or an overnight expedition. */
    private static void rememberSky(ServerPlayer p, ServerLevel level) {
        if (!level.dimensionType().hasSkyLight()) return;
        CompoundTag tag = BoonVerbs.kept(p);
        String dimension = level.dimension().location().toString();
        if (level.canSeeSky(p.blockPosition().above())) {
            tag.putString(SKY_DIM, dimension);
            tag.putLong(SKY_POS, p.blockPosition().asLong());
        } else if (p.isCrouching() && dimension.equals(tag.getString(SKY_DIM))) {
            // Keep the bearing visible while the player turns to follow it, until they stand up.
            long since = Stance.crouchStartedAt(p);
            if (since < 0) return;
            Feel f = feel(p);
            if (p.getXRot() <= LOOK_UP) f.bearingFor = since;
            if (f.bearingFor == since) BoonVerbs.pointTo(p, BlockPos.of(tag.getLong(SKY_POS)), ParticleTypes.WAX_ON);
        }
    }

    /** Only the viewer sees the hunters. The full moon doubles the new moon's reach. */
    private static List<Mob> moonHunters(ServerPlayer p) {
        if (!has(p, MOON_CALF) || !p.level().dimensionType().hasSkyLight()
                || LocalSky.dayAt(p.level(), p.blockPosition())) return List.of();
        double reach = 8 + 8 * p.level().getMoonBrightness();
        return p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(reach),
                m -> m.isAlive() && m.getTarget() == p && m.distanceToSqr(p) <= reach * reach);
    }

    /** Water Witch: on a new column, water hidden a few blocks below is felt; open water is not. */
    private static void waterWitch(ServerPlayer p, ServerLevel level) {
        Feel f = feel(p);
        BlockPos feet = p.blockPosition();
        long column = BlockPos.asLong(feet.getX(), 0, feet.getZ());
        if (p.isCrouching() && p.getMainHandItem().is(Items.BUCKET) && p.tickCount % 40 == 0) {
            var springs = BlockSense.near(level, feet, 8, s -> s.is(Blocks.WATER) && s.getFluidState().isSource(), 1);
            if (!springs.isEmpty()) {
                Cue.mark(p, springs.getFirst());
                BoonVerbs.pointTo(p, springs.getFirst(), ParticleTypes.SPLASH);
            }
        }
        if (!p.onGround() || column == f.dowsed) return;
        f.dowsed = column;
        boolean under = false;
        for (int d = 1; d <= WITCH_DEPTH; d++) {
            BlockPos at = feet.below(d);
            FluidState fl = level.getFluidState(at);
            if (fl.is(FluidTags.WATER) && fl.isSource()) {
                if (!under) return;
                p.playNotifySound(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.PLAYERS, 0.6f, 0.8f);
                Cue.glance(p, Cue.hands(p), Cue.Gauge.WATER, 1.0 - (double) d / WITCH_DEPTH, new ItemStack(Items.WATER_BUCKET));
                return;
            }
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) under = true;
        }
    }

    /** Gold Itch and Rust Nose: the nearest such block within reach is marked, once a spot every ten seconds. */
    private static void metal(ServerPlayer p, ServerLevel level, Predicate<BlockState> kind, net.minecraft.sounds.SoundEvent sound) {
        BlockPos c = p.blockPosition(), best = null;
        for (BlockPos b : BlockSense.near(level, c, METAL_REACH, kind, 16)) {
            if (best == null || b.distSqr(c) < best.distSqr(c)) best = b;
        }
        if (best == null) return;
        Feel f = feel(p);
        long now = level.getGameTime();
        if (best.asLong() == f.metal && now - f.metalAt < RESENSE) return;
        f.metal = best.asLong();
        f.metalAt = now;
        p.playNotifySound(sound, SoundSource.PLAYERS, 0.4f, 1.2f);
        Cue.mark(p, best);
    }

    /** A primed creeper gives a short escape window. Keep the long-range charged-creeper warning. */
    private static void weatherHair(ServerPlayer p, ServerLevel level) {
        boolean warn = p.tickCount % 40 == 0;
        boolean ready = StrikeVerbs.ready(p, WEATHER_HAIR);
        if (!warn && !ready) return;
        int radius = warn ? WEATHER_REACH : 8;
        Creeper charged = null;
        for (Creeper c : level.getEntitiesOfClass(Creeper.class, p.getBoundingBox().inflate(radius), Creeper::isAlive)) {
            if (ready && c.getSwellDir() > 0 && c.distanceToSqr(p) <= 64) {
                StrikeVerbs.spend(p, WEATHER_HAIR, 20 * 15);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1));
                charged = c;
                break;
            }
            if (warn && c.isPowered()) charged = c;
        }
        if (charged != null) {
            p.playNotifySound(SoundEvents.BEEHIVE_WORK, SoundSource.PLAYERS, 0.4f, 2.0f);
            Cue.mark(p, charged.blockPosition());
        }
    }

    /** Keep the directional heartbeat. Outline up to four injured creatures and allies, never reveal enemy players. */
    private static List<LivingEntity> deathWatch(ServerPlayer p) {
        if (!has(p, DEATH_WATCH)) return List.of();
        List<LivingEntity> hurt = new java.util.ArrayList<>();
        for (LivingEntity x : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(DEATH_REACH),
                m -> m != p && m.isAlive() && (!(m instanceof ServerPlayer) || p.isAlliedTo(m))
                        && m.getHealth() < m.getMaxHealth() * NEAR_DEATH
                        && m.distanceToSqr(p) <= DEATH_REACH * DEATH_REACH)) {
            p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.COMPARATOR_CLICK),
                    SoundSource.PLAYERS, x.getX(), x.getY() + 1, x.getZ(), 0.5f, 1.8f, p.getRandom().nextLong()));
            hurt.add(x);
            if (hurt.size() >= 4) break;
        }
        return hurt;
    }

    /** Dismount Roll: remember when the rider came off. */
    private static void onMount(EntityMountEvent e) {
        if (!e.isCanceled() && e.isDismounting() && e.getEntityMounting() instanceof ServerPlayer p && has(p, DISMOUNT_ROLL)) {
            feel(p).dismounted = p.level().getGameTime();
            if (StrikeVerbs.ready(p, DISMOUNT_ROLL) && Stamina.fraction(p) < 1) {
                StrikeVerbs.spend(p, DISMOUNT_ROLL, 20 * 15);
                Stamina.restore(p, Stamina.ROLL_COST);
            }
        }
    }

    static boolean recentDismount(long now, long last) {
        return last >= 0 && last <= now && now - last <= ROLL_WINDOW;
    }

    private static void onFall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && has(p, DISMOUNT_ROLL)
                && recentDismount(p.level().getGameTime(), feel(p).dismounted)) {
            e.setDamageMultiplier(0f);
        }
    }
}
