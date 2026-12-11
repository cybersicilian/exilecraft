package com.cybersicilian.exile_core.survey;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.BlockSense;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Server-side readings for the nine second-wave carried instruments (#2949): Tide's fish finder, climate gauge,
 * weather radio and lunar calendar, and Terra Curio's stopwatch, metal detector, Strike Tally (DPS meter),
 * Naturalist's Lens (life-form analyzer) and tally counter. Each instrument counts when carried anywhere in the bag,
 * worn as a Curio, or fused into a combination ({@link Survey#carriesTag}). Sampled every half-second and synced to
 * the client only when a carried meter or its reading changes.
 */
public final class InstrumentReadings {
    private static final int EVERY = 10;
    private static final int ORE_RADIUS = 16;
    private static final int LIFE_RADIUS = 32;
    private static final long DPS_WINDOW_TICKS = 100L;
    private static final String[] MOON_PHASES = {
            "Full", "Waning Gibbous", "Last Quarter", "Waning Crescent",
            "New", "Waxing Crescent", "First Quarter", "Waxing Gibbous"
    };

    /** The nine second-wave instruments, in HUD row order. */
    public enum Meter {
        FISH_FINDER("fish_finder"),
        CLIMATE_GAUGE("climate_gauge"),
        WEATHER_RADIO("weather_radio"),
        LUNAR_CALENDAR("lunar_calendar"),
        STOPWATCH("stopwatch"),
        METAL_DETECTOR("metal_detector"),
        DPS_METER("dps_meter"),
        LIFE_FORM_ANALYZER("life_form_analyzer"),
        TALLY_COUNTER("tally_counter");

        private final String id;
        private final TagKey<Item> tag;

        Meter(String id) {
            this.id = id;
            this.tag = Survey.part(id);
        }

        public String id() { return id; }

        public TagKey<Item> tag() { return tag; }

        public int bit() { return 1 << ordinal(); }
    }

    /** One meter's synced reading: normalized bar fill, alert flag, and concise detail figure. */
    public record Reading(float fraction, boolean alert, String detail) {
        public static final Reading EMPTY = new Reading(0f, false, "");
    }

    /** Compact S2C snapshot of every second-wave instrument the player currently carries. */
    public record Snapshot(int carriedMask, int alertMask, float[] fractions, String[] details)
            implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "instrument_readings"));

        private static final int COUNT = Meter.values().length;

        public static final Snapshot EMPTY = new Snapshot(0, 0, new float[COUNT], emptyDetails());

        public static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (buf, s) -> {
                    buf.writeVarInt(s.carriedMask);
                    buf.writeVarInt(s.alertMask);
                    for (int i = 0; i < COUNT; i++) {
                        if ((s.carriedMask & (1 << i)) == 0) continue;
                        buf.writeFloat(s.fractions[i]);
                        buf.writeUtf(s.details[i], 64);
                    }
                },
                buf -> {
                    int carried = buf.readVarInt();
                    int alert = buf.readVarInt();
                    float[] fracs = new float[COUNT];
                    String[] dets = emptyDetails();
                    for (int i = 0; i < COUNT; i++) {
                        if ((carried & (1 << i)) == 0) continue;
                        fracs[i] = buf.readFloat();
                        dets[i] = buf.readUtf(64);
                    }
                    return new Snapshot(carried, alert, fracs, dets);
                });

        private static String[] emptyDetails() {
            String[] a = new String[COUNT];
            Arrays.fill(a, "");
            return a;
        }

        public boolean has(Meter m) {
            return (carriedMask & m.bit()) != 0;
        }

        public Reading of(Meter m) {
            int i = m.ordinal();
            return new Reading(fractions[i], (alertMask & m.bit()) != 0, details[i]);
        }

        boolean sameAs(@Nullable Snapshot other) {
            if (other == null || carriedMask != other.carriedMask || alertMask != other.alertMask) return false;
            for (int i = 0; i < COUNT; i++) {
                if ((carriedMask & (1 << i)) == 0) continue;
                if (Math.abs(fractions[i] - other.fractions[i]) >= 0.01f) return false;
                if (!Objects.equals(details[i], other.details[i])) return false;
            }
            return true;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private record Hit(long tick, float damage) {}

    private static final class Tracker {
        Vec3 lastPos;
        long lastTick;
        final Deque<Hit> hits = new ArrayDeque<>();
        @Nullable EntityType<?> lastKill;
        int lastKillCount;
    }

    private static final Map<UUID, Tracker> TRACKERS = new HashMap<>();
    private static final Map<UUID, Snapshot> SENT = new HashMap<>();
    private static volatile Snapshot client = Snapshot.EMPTY;

    private InstrumentReadings() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(
                Snapshot.TYPE, Snapshot.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> client = msg)));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % EVERY == 0) sync(sp);
        });
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Post e) -> {
            if (e.getSource().getEntity() instanceof ServerPlayer sp && e.getNewDamage() > 0f && e.getEntity() != sp) {
                recordHit(sp, e.getNewDamage());
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e) -> {
            if (e.getSource().getEntity() instanceof ServerPlayer sp && !(e.getEntity() instanceof Player)) {
                recordKill(sp, e.getEntity().getType());
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            UUID id = e.getEntity().getUUID();
            TRACKERS.remove(id);
            SENT.remove(id);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            UUID id = e.getEntity().getUUID();
            SENT.remove(id);
            if (e.getEntity() instanceof ServerPlayer sp) sync(sp);
        });
    }

    /** Records a hit dealt by {@code player} for the Strike Tally (DPS meter). */
    public static void recordHit(ServerPlayer player, float damage) {
        Tracker t = TRACKERS.computeIfAbsent(player.getUUID(), k -> new Tracker());
        long now = player.serverLevel().getGameTime();
        t.hits.addLast(new Hit(now, damage));
        pruneHits(t, now);
    }

    /** Records a kill by {@code player} for the Tally Counter. */
    public static void recordKill(ServerPlayer player, EntityType<?> type) {
        Tracker t = TRACKERS.computeIfAbsent(player.getUUID(), k -> new Tracker());
        t.lastKill = type;
        int stat = player.getStats().getValue(Stats.ENTITY_KILLED.get(type));
        t.lastKillCount = Math.max(stat, t.lastKillCount + 1);
    }

    private static void pruneHits(Tracker t, long now) {
        while (!t.hits.isEmpty() && now - t.hits.peekFirst().tick() > DPS_WINDOW_TICKS) {
            t.hits.removeFirst();
        }
    }

    private static void sync(ServerPlayer player) {
        Snapshot snap = sample(player);
        Snapshot prev = SENT.get(player.getUUID());
        if (snap.sameAs(prev)) return;
        if (ToClient.send(player, snap)) SENT.put(player.getUUID(), snap);
    }

    /** Samples every second-wave instrument carried by {@code player} right now. Server side. */
    public static Snapshot sample(ServerPlayer player) {
        int carried = 0;
        for (Meter m : Meter.values()) {
            if (Survey.carriesTag(player, m.tag())) carried |= m.bit();
        }
        if (carried == 0) return Snapshot.EMPTY;

        int count = Meter.values().length;
        float[] fractions = new float[count];
        String[] details = new String[count];
        Arrays.fill(details, "");
        int alert = 0;

        for (Meter m : Meter.values()) {
            if ((carried & m.bit()) == 0) continue;
            Reading r = read(player, m);
            fractions[m.ordinal()] = Mth.clamp(r.fraction(), 0f, 1f);
            details[m.ordinal()] = r.detail();
            if (r.alert()) alert |= m.bit();
        }
        return new Snapshot(carried, alert, fractions, details);
    }

    private static Reading read(ServerPlayer player, Meter meter) {
        return switch (meter) {
            case FISH_FINDER -> fishFinder(player);
            case CLIMATE_GAUGE -> climateGauge(player);
            case WEATHER_RADIO -> weatherRadio(player);
            case LUNAR_CALENDAR -> lunarCalendar(player);
            case STOPWATCH -> stopwatch(player);
            case METAL_DETECTOR -> metalDetector(player);
            case DPS_METER -> dpsMeter(player);
            case LIFE_FORM_ANALYZER -> lifeFormAnalyzer(player);
            case TALLY_COUNTER -> tallyCounter(player);
        };
    }

    private static Reading fishFinder(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        boolean nearWater = !BlockSense.near(level, player.blockPosition(), 6,
                s -> s.getFluidState().is(FluidTags.WATER), 1).isEmpty();
        int skill = ExileXp.of(player).level(Skill.FISHING);
        double luck = player.getAttributeValue(Attributes.LUCK);
        int rainBonus = level.isRainingAt(player.blockPosition()) ? 15 : 0;
        int power = Mth.clamp((int) Math.round(25 + skill * 0.6 + luck * 8.0 + rainBonus), 0, 100);
        if (!nearWater) return new Reading(0.12f, false, "Dry · " + power + "%");
        return new Reading(power / 100f, power >= 80, power + "%");
    }

    private static Reading climateGauge(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        float mcTemp = level.getBiome(player.blockPosition()).value().getBaseTemperature();
        // Matches Tide's TideUtils.mcTempToRealTemp formula (in Celsius).
        float celsius = (float) (11.0 * Math.pow(mcTemp - 0.23, 3) + 30.0 * mcTemp + 15.0);
        float frac = Mth.clamp((mcTemp + 0.5f) / 2.5f, 0f, 1f);
        boolean extreme = celsius <= 0f || celsius >= 40f;
        return new Reading(frac, extreme, String.format(Locale.ROOT, "%.1f°C", celsius));
    }

    private static Reading weatherRadio(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!(level.getLevelData() instanceof ServerLevelData data)) {
            return new Reading(0.2f, false, "Clear");
        }
        int clearTime = data.getClearWeatherTime();
        int rainTime = data.getRainTime();
        int thunderTime = data.getThunderTime();
        boolean raining = data.isRaining();
        boolean thundering = data.isThundering();

        String nextName;
        int nextTicks;
        boolean stormNext = false;
        if (clearTime > 0) {
            nextName = "Storm";
            nextTicks = clearTime;
            stormNext = true;
        } else if ((thunderTime < rainTime && raining) || (thunderTime == rainTime && !raining)) {
            nextName = thundering ? "Rain" : "Storm";
            nextTicks = thunderTime;
            stormNext = !thundering;
        } else {
            nextName = raining ? "Clear" : "Rain";
            nextTicks = rainTime;
        }
        float frac = thundering ? 1.0f : raining ? 0.65f : 0.22f;
        boolean alert = thundering || (stormNext && nextTicks <= 2400);
        return new Reading(frac, alert, nextName + " " + shortDuration(nextTicks));
    }

    private static String shortDuration(int ticks) {
        int secs = Math.max(1, Mth.positiveCeilDiv(ticks, 20));
        if (secs < 60) return secs + "s";
        int mins = Mth.positiveCeilDiv(secs, 60);
        if (mins < 60) return mins + "m";
        return Mth.positiveCeilDiv(mins, 60) + "h";
    }

    private static Reading lunarCalendar(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        int phase = Math.floorMod(level.getMoonPhase(), MOON_PHASES.length);
        float brightness = Mth.clamp(level.getMoonBrightness(), 0f, 1f);
        return new Reading(brightness, phase == 0, MOON_PHASES[phase]);
    }

    private static Reading stopwatch(ServerPlayer player) {
        Tracker t = TRACKERS.computeIfAbsent(player.getUUID(), k -> new Tracker());
        long now = player.serverLevel().getGameTime();
        Vec3 pos = player.position();
        double speed = 0.0;
        if (t.lastPos != null && now > t.lastTick) {
            long dt = Math.min(40L, now - t.lastTick);
            double horiz = Math.hypot(pos.x - t.lastPos.x, pos.z - t.lastPos.z);
            speed = horiz * 20.0 / dt;
        }
        t.lastPos = pos;
        t.lastTick = now;
        float frac = Mth.clamp((float) (speed / 12.0), 0f, 1f);
        return new Reading(frac, speed >= 10.0, String.format(Locale.ROOT, "%.1f m/s", speed));
    }

    private static Reading metalDetector(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos origin = player.blockPosition();
        List<BlockPos> ores = BlockSense.near(level, origin, ORE_RADIUS, s -> s.is(Tags.Blocks.ORES), 32);
        if (ores.isEmpty()) return new Reading(0f, false, "None");
        BlockPos bestPos = null;
        Block bestBlock = null;
        int bestTier = -1;
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos pos : ores) {
            Block b = level.getBlockState(pos).getBlock();
            int tier = oreTier(b);
            double dSq = pos.distSqr(origin);
            if (tier > bestTier || (tier == bestTier && dSq < bestDistSq)) {
                bestTier = tier;
                bestDistSq = dSq;
                bestPos = pos;
                bestBlock = b;
            }
        }
        if (bestPos == null || bestBlock == null) return new Reading(0f, false, "None");
        double dist = Math.sqrt(bestDistSq);
        float frac = Mth.clamp(1f - (float) (dist / ORE_RADIUS), 0.12f, 1f);
        return new Reading(frac, dist <= 6.0 || bestTier >= 5,
                bestBlock.getName().getString() + " " + Math.round(dist) + "m");
    }

    private static int oreTier(Block block) {
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (path.contains("debris") || path.contains("netherite") || path.contains("prismium")
                || path.contains("nullium") || path.contains("pyrrhium") || path.contains("tensium")
                || path.contains("fulgurium") || path.contains("resonium")) return 6;
        if (path.contains("diamond") || path.contains("emerald") || path.contains("platinum")
                || path.contains("uranium") || path.contains("titanium")) return 5;
        if (path.contains("gold") || path.contains("silver") || path.contains("cobalt")
                || path.contains("tungsten") || path.contains("osmium")) return 4;
        if (path.contains("redstone") || path.contains("lapis") || path.contains("quartz")
                || path.contains("amethyst")) return 3;
        if (path.contains("iron") || path.contains("zinc") || path.contains("tin")
                || path.contains("lead") || path.contains("nickel")) return 2;
        return 1;
    }

    private static Reading dpsMeter(ServerPlayer player) {
        Tracker t = TRACKERS.computeIfAbsent(player.getUUID(), k -> new Tracker());
        long now = player.serverLevel().getGameTime();
        pruneHits(t, now);
        if (t.hits.isEmpty()) return new Reading(0f, false, "0.0/s");
        float total = 0f;
        for (Hit h : t.hits) total += h.damage();
        long spanTicks = Math.max(20L, now - t.hits.peekFirst().tick() + 1L);
        float dps = total / (spanTicks / 20f);
        float frac = Mth.clamp(dps / 40f, 0.08f, 1f);
        return new Reading(frac, dps >= 30f, String.format(Locale.ROOT, "%.1f/s", dps));
    }

    private static Reading lifeFormAnalyzer(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(LIFE_RADIUS),
                e -> e != player && !(e instanceof Player) && e.isAlive());
        if (nearby.isEmpty()) return new Reading(0f, false, "None");
        LivingEntity best = null;
        double bestScore = -1.0;
        double bestDistSq = Double.MAX_VALUE;
        for (LivingEntity e : nearby) {
            double score = e.getMaxHealth() + (e.hasCustomName() ? 40.0 : 0.0);
            double dSq = e.distanceToSqr(player);
            if (score > bestScore || (score == bestScore && dSq < bestDistSq)) {
                bestScore = score;
                bestDistSq = dSq;
                best = e;
            }
        }
        if (best == null) return new Reading(0f, false, "None");
        double dist = Math.sqrt(bestDistSq);
        float frac = Mth.clamp(1f - (float) (dist / LIFE_RADIUS), 0.12f, 1f);
        boolean notable = best.getMaxHealth() >= 60f || best.hasCustomName();
        return new Reading(frac, notable, best.getDisplayName().getString() + " " + Math.round(dist) + "m");
    }

    private static Reading tallyCounter(ServerPlayer player) {
        Tracker t = TRACKERS.computeIfAbsent(player.getUUID(), k -> new Tracker());
        if (t.lastKill == null) return new Reading(0f, false, "None");
        int count = Math.max(t.lastKillCount, player.getStats().getValue(Stats.ENTITY_KILLED.get(t.lastKill)));
        float frac = count <= 0 ? 0f : Mth.clamp((count % 50) / 50f, 0.08f, 1f);
        if (count > 0 && count % 50 == 0) frac = 1f;
        return new Reading(frac, count > 0 && count % 50 == 0,
                t.lastKill.getDescription().getString() + " x" + count);
    }

    /** Client side: whether the server reports {@code meter} is carried. */
    public static boolean clientHas(Meter meter) {
        return client.has(meter);
    }

    /** Client side: the server's latest reading for {@code meter}. */
    public static Reading clientReading(Meter meter) {
        return client.of(meter);
    }

    /** Client side: drops the cached snapshot when leaving a world. */
    public static void clearClient() {
        client = Snapshot.EMPTY;
    }
}
