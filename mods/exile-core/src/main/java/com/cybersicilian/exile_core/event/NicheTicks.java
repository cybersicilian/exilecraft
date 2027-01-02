package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.skills.passive.OddJobs;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.Footing;
import com.cybersicilian.exile_core.skills.Piloting;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The niche skills trained by a state held over time, checked once a second per player (a position, a block and a
 * light lookup; no scans): Swimming, Riding, Helm, Gliding and Hitchhiking by distance, driving a machine (a minecart,
 * a train or contraption, an Offroad car: any vehicle that is no boat or mount, steered or unsteered) Exploration and
 * Engineering by distance (#956), Navigation by distance with a compass in a world with a north, Getting Lost by
 * distance where none of the maps you carry is drawn ({@code ChartPerks.lost}, #3014), Skating by fast distance on
 * ice, and Spelunking, Storm Chasing, Standing Still, Fasting and Shivering by seconds spent so. A distance act pays
 * every {@link #METRES} metres and a seconds act every {@link #SECONDS} seconds, from {@code exile/act_xp/niche.json}.
 * The tally lives in memory and starts over at login, so nothing is saved.
 */
public final class NicheTicks {
    public static final ResourceLocation PILOT = act("pilot");
    public static final ResourceLocation SWIM = act("swim"), RIDE = act("ride"), HELM = act("helm"), GLIDE = act("glide"),
            HITCHHIKE = act("hitchhike"), SKATE = act("skate"), SPELUNK = act("spelunk"), STORM = act("storm"),
            STILL = act("stand_still"), FAST = act("fast"), SHIVER = act("shiver"),
            DRIVE = act("drive"), LOST = act("get_lost"), INSOMNIA = act("sleepless_night"), SNEEZE = act("sneeze"), DISGUISE = act("disguise");
    /** Persistent keys (in {@link NicheActs#memo}): the day number + 1 of the last night slept, awake at midnight. */
    static final String SLEPT = "slept", AWAKE = "awake_night", STREAK = "sleepless";

    static final double METRES = 50, TELEPORT = 64, SKATE_SPEED = 4, MOVED = 0.01;
    static final int SECONDS = 30, STILL_AFTER = 10;
    static final float HUNGRY = 0.25F;
    static final int MIDNIGHT_FROM = 17_000, MIDNIGHT_TO = 19_000, DAY = 24_000;
    static final int POLLEN_RANGE = 3, POLLEN_SAMPLES = 6, POLLEN_FLOWERS = 2, SNEEZE_ODDS = 40;
    static final double SNEEZE_NUDGE = 0.15;

    static final int DISGUISE_EVERY = 5;
    static final double DISGUISE_RANGE = 8;

    private static final Map<UUID, Tally> TALLIES = new ConcurrentHashMap<>();

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    /** One player's running totals between payouts. */
    static final class Tally {
        final UUID character;
        Tally(UUID character) { this.character = character; }

        Vec3 pos;
        UUID aircraft;
        ResourceKey<Level> dim;
        float yRot, xRot;
        int stillFor;
        long day = -1;
        long localDay = Long.MIN_VALUE;
        final Map<ResourceLocation, Double> sums = new HashMap<>();

        /** Adds {@code amount} to {@code act}; pays once per {@code every}, keeping the rest. */
        void add(ServerPlayer p, ResourceLocation act, double amount, double every) {
            double sum = sums.getOrDefault(act, 0.0) + amount;
            while (sum >= every) {
                sum -= every;
                ActXpTable.award(p, act, null, 0);
            }
            sums.put(act, sum);
        }
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0 && NicheActs.real(p)) second(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { TALLIES.remove(e.getEntity().getUUID()); }

    /** One second of a player's life. Public so GameTests can step it. */
    public static void second(ServerPlayer p) {
        UUID character = com.cybersicilian.exile_core.character.Characters.id(p);
        Tally t = TALLIES.compute(p.getUUID(),(k,last) ->
                last != null && last.character.equals(character) ? last : new Tally(character));
        Vec3 now = p.position();
        boolean fresh = t.pos == null || t.dim != p.level().dimension();
        double moved = fresh ? 0 : now.distanceTo(t.pos);
        if (moved > TELEPORT) moved = 0;
        boolean turned = !fresh && (t.yRot != p.getYRot() || t.xRot != p.getXRot());
        t.pos = now;
        t.dim = p.level().dimension();
        t.yRot = p.getYRot();
        t.xRot = p.getXRot();
        if (!p.isAlive()) return;

        Entity vehicle = p.getVehicle();
        UUID previousAircraft = t.aircraft;
        t.aircraft = null;
        if (vehicle != null && Piloting.aircraft(vehicle)) {
            if (Piloting.atControls(p, vehicle)) {
                t.aircraft = vehicle.getUUID();
                if (!vehicle.onGround()) {
                    if (t.aircraft.equals(previousAircraft)) t.add(p, PILOT, moved, METRES);
                    Piloting.instruments(p, vehicle);
                }
            } else {
                t.add(p, HITCHHIKE, moved, METRES);
            }
        } else if (vehicle != null) {
            Entity driver = vehicle.getControllingPassenger();
            boolean machine = !(vehicle instanceof Boat || vehicle instanceof LivingEntity);
            if (driver == p || machine && driver == null)
                t.add(p, vehicle instanceof Boat ? HELM : vehicle instanceof LivingEntity ? RIDE : DRIVE, moved, METRES);
            // An unpiloted minecart or rail carriage still trains machinery as well as passenger travel.
            if (driver != p && (!machine || driver != null
                    || com.cybersicilian.exile_core.skills.Hitchhiking.publicTransport(vehicle)))
                t.add(p,HITCHHIKE,moved,METRES);
        } else if (p.isFallFlying()) {
            t.add(p, GLIDE, moved, METRES);
        } else if (p.isSwimming() || p.isUnderWater()) {
            t.add(p, SWIM, moved, METRES);
        } else if (p.onGround() && moved >= SKATE_SPEED && p.level().getBlockState(p.getOnPos()).is(BlockTags.ICE)) {
            t.add(p, SKATE, moved, METRES);
        } else if (p.isSprinting()) {
            t.add(p, Footing.SPRINT, moved, METRES);
        }
        Footing.second(p);
        if (moved > MOVED && Footing.unseen(p)) t.add(p, Footing.SNEAK, 1, SECONDS);
        if (moved > MOVED && p.level().dimensionType().natural()
                && com.cybersicilian.exile_core.survey.Survey.carries(p, com.cybersicilian.exile.rules.survey.Readings.Instrument.COMPASS)) {
            t.add(p, com.cybersicilian.exile_core.skills.Senses.NAVIGATE, moved, METRES);   // Navigation: any way of going, compass along
        }
        if (moved > MOVED && com.cybersicilian.exile_core.skills.ChartPerks.lost(p)) t.add(p, LOST, moved, METRES);   // Getting Lost: off every map you carry

        Level level = p.level();
        BlockPos at = p.blockPosition();
        boolean sky = level.canSeeSky(at.above());
        if (!sky && at.getY() < level.getSeaLevel() && moved > MOVED && level.getMaxLocalRawBrightness(at.above()) == 0) {
            t.add(p, SPELUNK, 1, SECONDS);
        }
        if (sky && Sky.thunderingNear(level, at) && level.isRainingAt(at.above())) t.add(p, STORM, 1, SECONDS);

        boolean idle = vehicle == null && moved < MOVED && !turned && !p.isUsingItem() && !p.swinging && !p.isSleeping();
        t.stillFor = idle ? t.stillFor + 1 : 0;
        if (t.stillFor >= STILL_AFTER) t.add(p, STILL, 1, SECONDS);

        if (ExileXp.of(p).calories().fraction() < HUNGRY) t.add(p, FAST, 1, SECONDS);
        if (p.getTicksFrozen() > 0 || p.isInPowderSnow) t.add(p, SHIVER, 1, SECONDS);
        night(p, t);
        if (p.tickCount % (20 * DISGUISE_EVERY) == 0 && disguised(p)) t.add(p, DISGUISE, DISGUISE_EVERY, SECONDS);
        if (pollen(p) && p.getRandom().nextInt(SNEEZE_ODDS) == 0 && OddJobs.sneezes(p)) sneeze(p);
    }

    /** Insomnia: awake at midnight and no night slept, counted at dawn; level is the nights in a row. */
    private static void night(ServerPlayer p, Tally t) {
        if (p.level().dimension() != Level.OVERWORLD) return;
        long time = p.level().getDayTime();
        long day = time / DAY;
        long local = LocalSky.localDayAt(p.level(), p.blockPosition());
        long tod = LocalSky.solarTickOfDayAt(p.level(), p.blockPosition());
        var memo = NicheActs.memo(p);
        if (tod >= MIDNIGHT_FROM && tod < MIDNIGHT_TO && !p.isSleeping()
                && LocalSky.isNightAt(p.level(), p.blockPosition())) memo.putLong(AWAKE, local + 1);
        if (t.localDay != Long.MIN_VALUE && local > t.localDay) {
            boolean sleepless = local == t.localDay + 1 && memo.contains(AWAKE) && memo.getLong(AWAKE) == local
                    && (!memo.contains(SLEPT) || memo.getLong(SLEPT) != local);
            int streak = sleepless ? memo.getInt(STREAK) + 1 : 0;
            memo.putInt(STREAK, streak);
            if (sleepless) ActXpTable.award(p, INSOMNIA, null, streak);
        }
        // Crossing a longitude twice must not pay for the same dawn twice. Implants stay on world days.
        t.localDay = Math.max(t.localDay, local);
        if (t.day >= 0 && day > t.day) {
            int implants = com.cybersicilian.exile_core.implant.Implants.count(p);   // Cybernetics: a credit per implant
            if (implants > 0) ActXpTable.award(p, NicheActs.IMPLANTS, null, implants);
        }
        t.day = day;
    }

    /** Disguise: a mob's head on, hostiles about, and none of them after you. Public so GameTests can check it. */
    public static boolean disguised(ServerPlayer p) {
        if (!NicheActs.wears(p, net.minecraft.tags.ItemTags.SKULLS)) return false;
        var near = p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(DISGUISE_RANGE),
                m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive());
        return !near.isEmpty() && near.stream().noneMatch(m -> m.getTarget() == p);
    }

    /** Allergies: a few sampled blocks around the player's feet, enough of them flowers, in pollen season. */
    private static boolean pollen(ServerPlayer p) {
        var season = com.cybersicilian.exile_core.world.weather.Wildfires.season(p.level(), p.blockPosition());   // NONE: no seasons mod, any time
        if (season != com.cybersicilian.exile.rules.weather.Wildfire.Season.SPRING
                && season != com.cybersicilian.exile.rules.weather.Wildfire.Season.NONE) return false;
        BlockPos feet = p.blockPosition();
        int flowers = 0;
        for (int i = 0; i < POLLEN_SAMPLES && flowers < POLLEN_FLOWERS; i++) {
            BlockPos at = feet.offset(p.getRandom().nextInt(2 * POLLEN_RANGE + 1) - POLLEN_RANGE, 0,
                    p.getRandom().nextInt(2 * POLLEN_RANGE + 1) - POLLEN_RANGE);
            if (p.level().getBlockState(at).is(BlockTags.FLOWERS)) flowers++;
        }
        return flowers >= POLLEN_FLOWERS;
    }

    /** A sneeze: a sound, a little stagger, and Allergies XP. Public so GameTests can sneeze on cue. */
    public static void sneeze(ServerPlayer p) {
        if (com.cybersicilian.exile_core.skills.FieldMedicine.holdSneeze(p)) return;
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PANDA_SNEEZE,
                net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1.4F);
        p.push(-p.getLookAngle().x * SNEEZE_NUDGE, 0, -p.getLookAngle().z * SNEEZE_NUDGE);
        p.hurtMarked = true;
        OddJobs.sneezed(p);
        ActXpTable.award(p, SNEEZE, null, 0);
    }
}
