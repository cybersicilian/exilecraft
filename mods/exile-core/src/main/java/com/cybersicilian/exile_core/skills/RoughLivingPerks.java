package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.body.BodyTemperature;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Ladder perks of the body roughing it (#3461), each answering through the world ({@link Cue}), never on-screen text:
 * <ul>
 *   <li><b>Take Your Pulse</b> ({@code self_awareness.take_your_pulse}): crouch and use an empty hand at nothing: a
 *       heartbeat, and a dial shows how much wind is left before exhaustion.</li>
 *   <li><b>Warm Up</b> ({@code sprinting.warm_up}): crouch still three seconds, and the next sprint costs no
 *       stamina until it ends.</li>
 *   <li><b>Stamp Your Feet</b> ({@code shivering.stamp_your_feet}): three jumps in place warm you as a hot drink
 *       does, for a minute.</li>
 *   <li><b>Huddle</b> ({@code shivering.huddle}): stand within a block and a half of another player and you both
 *       keep warm while you stay.</li>
 *   <li><b>Straw Stuffing</b> ({@code improvised_armour.straw_stuffing}): use straw on yourself and it counts as a
 *       worn layer until you are soaked.</li>
 *   <li><b>Drop a Stone</b> ({@code spelunking.drop_a_stone}): drop a pebble while looking down a shaft: the bottom is
 *       marked, and its clack comes back from there.</li>
 *   <li><b>Sleep Rough</b> ({@code survivor.sleep_rough}): crouch and use an empty hand on bare ground at night to lie
 *       down there with no bed; you sleep as in one, and wake at dawn.</li>
 *   <li><b>Shake Dry</b> ({@code werewolf.shake_dry}): crouch twice quickly while soaked and the water, snow and
 *       frost are shaken off at once.</li>
 * </ul>
 */
public final class RoughLivingPerks {
    public static final String TAKE_YOUR_PULSE = "self_awareness.take_your_pulse", WARM_UP = "sprinting.warm_up",
            STAMP_YOUR_FEET = "shivering.stamp_your_feet", HUDDLE = "shivering.huddle",
            STRAW_STUFFING = "improvised_armour.straw_stuffing", DROP_A_STONE = "spelunking.drop_a_stone",
            SLEEP_ROUGH = "survivor.sleep_rough", SHAKE_DRY = "werewolf.shake_dry";

    /** Straw that can be stuffed into clothes (and laid as mulch). */
    public static final TagKey<Item> STRAW = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "straw"));
    /** Ground bare enough to sleep rough on: dirt, sand, gravel, stone, moss. */
    static final TagKey<net.minecraft.world.level.block.Block> ROUGH_GROUND = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_core", "rough_ground"));
    /** On the player: straw stuffed into their clothes. */
    static final String STUFFED = "exile_straw_stuffed";
    /** Warm Up: ticks crouched still; how far counts as still. Stamp: jumps, the window, how far counts as in place. */
    static final int WARM_UP_TICKS = 60, STAMPS = 3, STAMP_WINDOW = 60;
    static final double STILL = 0.5, IN_PLACE = 0.75;
    /** How long a stamp or a huddle warms; how near a huddle stands; how often it is checked. */
    static final int STAMP_WARMS = 1200, HUDDLE_WARMS = 60, HUDDLE_EVERY = 40;
    static final double HUDDLE_REACH = 1.5;
    /** Drop a Stone: the deepest drop heard, the shallowest worth hearing. Shake Dry: two crouches within this. */
    static final int DROP_DEPTH = 128, DROP_SHALLOW = 4, SHAKE_WINDOW = 15;
    /** No crouch seen yet: far enough back that no window reaches it, without overflowing a subtraction. */
    static final long NEVER = -1_000_000L;

    /** Transient per-player state. */
    private static final class Body {
        Vec3 crouchFrom = Vec3.ZERO, stampFrom = Vec3.ZERO;
        boolean warmed, sprinted;
        int stamps;
        long firstStamp, lastCrouch = NEVER;
    }

    private static final Map<UUID, Body> BODIES = new ConcurrentHashMap<>();
    /** Players lying on bare ground by Sleep Rough. */
    private static final Set<UUID> ROUGH = ConcurrentHashMap.newKeySet();

    private RoughLivingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(RoughLivingPerks::onTick);
        NeoForge.EVENT_BUS.addListener(RoughLivingPerks::onJump);
        NeoForge.EVENT_BUS.addListener(RoughLivingPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(RoughLivingPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(RoughLivingPerks::onToss);
        NeoForge.EVENT_BUS.addListener(RoughLivingPerks::onContinueSleeping);
        NeoForge.EVENT_BUS.addListener((PlayerWakeUpEvent e) -> ROUGH.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            BODIES.remove(e.getEntity().getUUID());
            ROUGH.remove(e.getEntity().getUUID());
        });
        Stamina.freeSprints(RoughLivingPerks::warmSprint);
        BodyTemperature.layerSource(p -> p.getPersistentData().getBoolean(STUFFED) ? 1 : 0);
    }

    private static Body body(Player p) { return BODIES.computeIfAbsent(p.getUUID(), k -> new Body()); }

    // ---- Take Your Pulse: the bare crouched use at nothing (StrikeVerbs.gesture) ----------------------------------

    /** Take Your Pulse: a heartbeat and a dial of the wind left. Checks its own perk. */
    public static void pulse(ServerPlayer p) {
        if (!p.isSecondaryUseActive() || !p.getMainHandItem().isEmpty() || !ExileSkills.has(p, TAKE_YOUR_PULSE)) return;
        float left = Stamina.fraction(p);
        p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.5f, 0.8f + left * 0.6f);
        Cue.glance(p, Cue.hands(p), Cue.Gauge.FUEL, left);
        ExileXp.awardFirst(p, Skill.named("self_awareness"), 2.0, "take_your_pulse");
    }

    // ---- Ticking: Warm Up, Huddle, Straw drying out, Shake Dry -----------------------------------------------------

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !p.isAlive()) return;
        Body b = body(p);
        if (Stance.crouchedWithin(p, 0)) {
            b.crouchFrom = p.position();
            if (ExileSkills.has(p, SHAKE_DRY)) shake(p, b);
            b.lastCrouch = p.level().getGameTime();
        }
        if (ExileSkills.has(p, WARM_UP)) warmUp(p, b);
        if (p.tickCount % HUDDLE_EVERY == 0) {
            if (ExileSkills.has(p, HUDDLE)) huddle(p);
            if (p.isInWaterRainOrBubble() && p.getPersistentData().getBoolean(STUFFED)) {
                p.getPersistentData().remove(STUFFED);   // soaked straw is no warmth
                p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WET_GRASS_BREAK, SoundSource.PLAYERS, 0.5f, 0.8f);
            }
        }
    }

    /** Warm Up: a still crouch of three seconds readies the next sprint; the sprint's end spends it. */
    private static void warmUp(ServerPlayer p, Body b) {
        if (b.warmed) {
            if (b.sprinted && !p.isSprinting()) b.warmed = b.sprinted = false;
            return;
        }
        if (Stance.crouchingFor(p) >= WARM_UP_TICKS && p.position().distanceToSqr(b.crouchFrom) < STILL * STILL) {
            b.warmed = true;
            p.playNotifySound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.5f, 1.4f);
            ExileXp.awardFirst(p, Skill.named("sprinting"), 2.0, "warm_up");
        }
    }

    /** Stamina asks this on each sprinting tick: a warmed-up sprint is free. */
    private static boolean warmSprint(ServerPlayer p) {
        Body b = BODIES.get(p.getUUID());
        if (b == null || !b.warmed || !p.isSprinting()) return false;
        b.sprinted = true;
        return true;
    }

    /** Huddle: the holder and every player close by keep warm while they stay. */
    private static void huddle(ServerPlayer p) {
        var near = p.serverLevel().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(HUDDLE_REACH),
                o -> o != p && o.isAlive() && !o.isSpectator());
        if (near.isEmpty()) return;
        BodyTemperature.warmFor(p, HUDDLE_WARMS);
        for (ServerPlayer o : near) BodyTemperature.warmFor(o, HUDDLE_WARMS);
        ExileXp.awardFirst(p, Skill.named("shivering"), 3.0, "huddle");
    }

    /** Shake Dry: the second quick crouch while soaked throws the water off. */
    private static void shake(ServerPlayer p, Body b) {
        long now = p.level().getGameTime();
        boolean soaked = BodyTemperature.wet(p) || p.getTicksFrozen() > 0;
        if (now - b.lastCrouch > SHAKE_WINDOW || !soaked || p.isInWaterRainOrBubble()) return;
        BodyTemperature.dry(p);
        p.setTicksFrozen(0);
        b.lastCrouch = NEVER;   // a third crouch starts a new pair
        ServerLevel level = p.serverLevel();
        level.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 1.0, p.getZ(), 30, 0.5, 0.4, 0.5, 0.2);
        level.playSound(null, p.blockPosition(), SoundEvents.WOLF_SHAKE, SoundSource.PLAYERS, 0.8f, 0.9f);
        ExileXp.awardFirst(p, Skill.named("werewolf"), 3.0, "shake_dry");
    }

    // ---- Stamp Your Feet ------------------------------------------------------------------------------------------

    private static void onJump(LivingEvent.LivingJumpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, STAMP_YOUR_FEET)) return;
        Body b = body(p);
        long now = p.level().getGameTime();
        if (b.stamps == 0 || now - b.firstStamp > STAMP_WINDOW || p.position().distanceToSqr(b.stampFrom) > IN_PLACE * IN_PLACE) {
            b.stamps = 1;
            b.firstStamp = now;
            b.stampFrom = p.position();
            return;
        }
        if (++b.stamps < STAMPS) return;
        b.stamps = 0;
        BodyTemperature.warmFor(p, STAMP_WARMS);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WOOL_STEP, SoundSource.PLAYERS, 0.9f, 0.6f);
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.3, 0.05, 0.3, 0.01);
        ExileXp.awardFirst(p, Skill.named("shivering"), 2.0, "stamp_your_feet");
    }

    // ---- Straw Stuffing ---------------------------------------------------------------------------------------------

    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (!held.is(STRAW) || !ExileSkills.has(p, STRAW_STUFFING)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (p.getPersistentData().getBoolean(STUFFED) || p.isInWaterRainOrBubble()) {
            Cue.no(p);
            return;
        }
        p.getPersistentData().putBoolean(STUFFED, true);
        if (!p.getAbilities().instabuild) held.shrink(1);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GRASS_PLACE, SoundSource.PLAYERS, 0.7f, 1.1f);
        ExileXp.awardFirst(p, Skill.named("improvised_armour"), 3.0, "straw_stuffing");
    }

    // ---- Sleep Rough ------------------------------------------------------------------------------------------------

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !p.isSecondaryUseActive() || !p.getMainHandItem().isEmpty() || !ExileSkills.has(p, SLEEP_ROUGH)) return;
        ServerLevel level = p.serverLevel();
        BlockPos ground = e.getPos(), bed = ground.above();
        BlockState under = level.getBlockState(ground);
        if (!under.is(ROUGH_GROUND) || !level.getBlockState(bed).getCollisionShape(level, bed).isEmpty()
                || !level.getBlockState(bed.above()).getCollisionShape(level, bed.above()).isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (p.isSleeping() || p.isPassenger()) return;
        if (level.isDay() || !level.dimensionType().natural()) {
            Cue.no(p, bed);
            return;
        }
        if (!p.isCreative() && !level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,
                new net.minecraft.world.phys.AABB(bed).inflate(8, 5, 8), m -> m.isPreventingPlayerRest(p)).isEmpty()) {
            Cue.no(p, bed, com.cybersicilian.exile_core.cue.Why.PLACE);   // monsters about: not a place to lie down
            return;
        }
        ROUGH.add(p.getUUID());
        p.startSleeping(bed);
        level.updateSleepingPlayerList();
        level.playSound(null, bed, SoundEvents.GRAVEL_STEP, SoundSource.PLAYERS, 0.6f, 0.8f);
        ExileXp.awardFirst(p, Skill.named("survivor"), 4.0, "sleep_rough");
    }

    /** Lying on the ground is no bed: let a rough sleeper sleep on, but still wake them for the day. */
    private static void onContinueSleeping(CanContinueSleepingEvent e) {
        if (e.mayContinueSleeping() || e.getProblem() != Player.BedSleepingProblem.NOT_POSSIBLE_HERE) return;
        if (e.getEntity() instanceof ServerPlayer p && ROUGH.contains(p.getUUID())) e.setContinueSleeping(true);
    }

    // ---- Drop a Stone -----------------------------------------------------------------------------------------------

    private static void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || p.getXRot() < 30
                || !e.getEntity().getItem().is(HandVerbPerks.PEBBLES) || !ExileSkills.has(p, DROP_A_STONE)) return;
        ServerLevel level = p.serverLevel();
        Vec3 ahead = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(1.0));
        BlockPos at = BlockPos.containing(ahead.x, p.getY() - 1, ahead.z);
        int depth = 0;
        while (depth < DROP_DEPTH && at.getY() > level.getMinBuildHeight()
                && level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
            at = at.below();
            depth++;
        }
        if (depth < DROP_SHALLOW) return;
        BlockPos bottom = at;
        Cue.mark(p, bottom);
        float pitch = Math.max(0.5f, 1.4f - depth / 128f);
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.STONE_HIT),
                SoundSource.PLAYERS, bottom.getX() + 0.5, bottom.getY() + 1.0, bottom.getZ() + 0.5,
                Math.max(1f, depth / 16f), pitch, level.random.nextLong()));
        ExileXp.awardFirst(p, Skill.named("spelunking"), 3.0, "drop_a_stone:" + (depth / 16));
    }
}
