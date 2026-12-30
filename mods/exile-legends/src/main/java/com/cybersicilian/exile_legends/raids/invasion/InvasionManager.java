package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_legends.raids.defence.CommandDefence;
import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile.rules.defence.Front;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_legends.raids.roles.RaiderRoles;
import com.cybersicilian.exile.rules.story.Blow;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_legends.factions.FactionHooks;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_legends.pace.PaceHooks;
import com.cybersicilian.exile_legends.pace.TownPace;
import com.cybersicilian.exile_legends.raids.ForceHabits;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Invasions in the world (docs/invasions-and-command.md): once a night, an unlocked invasion may be heralded against
 * a town a player is near; it comes the next night in waves from different sides, under a boss bar that fills with
 * kills, and ends in victory (its flag is set), defeat at the second dawn, or fading. One at a time, never beside a
 * raid band. Only entities near players; no world scans.
 */
public final class InvasionManager {
    private static final int CHECK_TICKS = 40;
    private static final Random RNG = new Random();
    /** The boss bar of the invasion under way; not saved, rebuilt on the first check after a restart. */
    private static ServerBossEvent bar;
    private static UUID barRun;

    private InvasionManager() {
    }

    /** Moves the town's alarm on the Command Post, when there is one (#1922). */
    private static void alarm(MinecraftServer server, String dimension, java.util.function.Consumer<ServerLevel> move) {
        ServerLevel level = RaidManager.level(server, dimension);
        if (level != null && CommandDefence.loaded()) move.accept(level);
    }

    /** Whether an entity was sent by an invasion. */
    public static boolean invader(net.minecraft.world.entity.Entity e) {
        return e.getPersistentData().hasUUID(InvasionSpawner.TAG);
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        InvasionData data = InvasionData.get(server);
        if (data.active != null && data.active.leader != null) leaderTick(server, data.active);
        if (server.getTickCount() % CHECK_TICKS != 21) return;
        long day = ChronicleData.day(server);
        boolean night = server.overworld().isNight();   // the nightly roll keeps the world clock (docs/sky.md, #1689)
        if (data.active != null) {
            fight(server, data, day);
        } else if (data.herald != null) {
            InvasionData.Herald h = data.herald;
            Optional<InvasionDefinition> def = InvasionDefinitions.INSTANCE.get(h.id());
            Optional<SettlementData.Town> town = SettlementData.get(server).town(h.town());
            // A herald nobody was near to see begin (no loaded ground to muster on) lapses after a few days.
            if (def.isEmpty() || town.isEmpty() || day > h.day() + InvasionPlan.HERALD_LAPSE_DAYS) {
                data.herald = null;
                data.setDirty();
                town.ifPresent(t -> alarm(server, t.dimension, l -> CommandDefence.herald(l, h.town(), false)));
            } else if (InvasionPlan.begins(def.get().when(), h.day(), day, townNight(server, town.get()))) { // the town's (#2758)
                int sw = h.siegeWar(), st = h.siegeTown();
                if (begin(server, data, def.get(), town.get(), day, h.angle(), h.roles()).isEmpty()
                        && data.active != null && sw >= 0 && st >= 0) {
                    data.active.siegeWar = sw;
                    data.active.siegeTown = st;
                    data.setDirty();
                }
            } else if (def.get().landers() && townNight(server, town.get())) {
                // The Wreckers' herald (#1295): lights over the shore where they will land, the night before, by the
                // town's own night (#1689).
                ServerLevel level = RaidManager.level(server, town.get().dimension);
                if (level != null) InvasionSpawner.shoreLights(level, town.get().center, watchers(level, town.get().center));
            }
        } else if (RaidData.get(server).active == null && !first(server, data, day) && night && data.lastRollDay != day) {
            data.lastRollDay = day;
            data.setDirty();
            roll(server, data, day);
        }
    }

    /**
     * A first-on invasion whose flag has been set and that has never come begins at once, day or night, at a watched
     * town that fits, with no chance or pace to wait on (#2978); after that it is heralded like a night one. Returns
     * whether one began.
     */
    private static boolean first(MinecraftServer server, InvasionData data, long day) {
        for (InvasionDefinition def : InvasionDefinitions.INSTANCE.all()) {
            if (def.when() != InvasionDefinition.When.FIRST_ON || data.lastEnded.containsKey(def.id()) || !unlocked(server, def)) continue;
            for (SettlementData.Town t : watched(server)) {
                if (fits(server, t, def) && begin(server, data, def, t, day, RNG.nextDouble() * Math.PI * 2).isEmpty()) return true;
            }
        }
        return false;
    }

    /** The towns a player is near enough to see an invasion at. */
    private static List<SettlementData.Town> watched(MinecraftServer server) {
        List<SettlementData.Town> out = new ArrayList<>();
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            ServerLevel level = RaidManager.level(server, t.dimension);
            if (level != null && !watchers(level, t.center).isEmpty()) out.add(t);
        }
        return out;
    }

    /** Whether {@code def} may come to {@code t}: its tier, air, biomes, machine, and no friendly faction sparing it (#1239). */
    private static boolean fits(MinecraftServer server, SettlementData.Town t, InvasionDefinition def) {
        return t.settlement.tier.ordinal() >= def.minTier() && aboveLine(server, t, def) && near(server, t, def)
                && (def.block().isEmpty() || machine(server, t, def).isPresent())
                && !FactionHooks.sparesInvasion(server, t.settlement.id, def.id());
    }

    /** Night in a town by its own clock ({@code TownClock}, #2758: a cavern town's lamp-day), else the overworld's. */
    private static boolean townNight(MinecraftServer server, SettlementData.Town town) {
        ServerLevel level = RaidManager.level(server, town.dimension);
        return level == null ? server.overworld().isNight() : com.cybersicilian.exile_commons.world.TownClock.night(level, town);
    }

    /**
     * Whether it may come: its unlock flag is set (Frontier's {@code boss/} or Commons' {@code killed/}; none: always)
     * and its {@code ends} flag is not (the Star's fall ends the Hollowed, #1909).
     */
    static boolean unlocked(MinecraftServer server, InvasionDefinition def) {
        return flag(server, def.unlock(), true) && !flag(server, def.ends(), false);
    }

    /** Whether a world flag is set in Frontier's or Commons' flags; {@code empty} when there is none. */
    private static boolean flag(MinecraftServer server, String flag, boolean empty) {
        if (flag.isEmpty()) return empty;
        return FoundryData.get(server).hasFlag(flag) || SettlementData.get(server).hasFlag(flag);
    }

    /** Whether its cooldown since it last ended is over. */
    static boolean rested(InvasionData data, InvasionDefinition def, long day) {
        Long ended = data.lastEnded.get(def.id());
        return ended == null || day >= ended + def.cooldownDays();
    }

    private static void roll(MinecraftServer server, InvasionData data, long day) {
        List<SettlementData.Town> watched = watched(server);
        if (watched.isEmpty()) return;
        TownPace pace = TownPace.get(server);
        OutriderData riders = OutriderData.get(server);
        for (InvasionDefinition def : InvasionDefinitions.INSTANCE.all()) {
            if (!unlocked(server, def) || !rested(data, def, day) || !InvasionPlan.heralds(def.when(), day)) continue;
            List<SettlementData.Town> fit = watched.stream()
                    .filter(t -> pace.may(t.settlement.id, Blow.INVASION)) // its pace holds it back, never once heralded (#1718)
                    .filter(t -> fits(server, t, def))
                    .filter(t -> !riders.held(def.id(), t.settlement.id, day)).toList(); // a slain outrider's delay (#2185)
            if (fit.isEmpty()) continue;
            SettlementData.Town town = fit.get(RNG.nextInt(fit.size()));
            double chance = riders.odds(def.id(), town.settlement.id, def.chance()); // outriders home make it likelier
            if (RNG.nextDouble() >= TownPace.PACE.odds(pace.tension(town.settlement.id), chance, 1)) continue;
            herald(server, data, def, town, day);
            return;
        }
    }

    /** Whether a town's air is over the invasion's pollution line (always, for an invasion with none). */
    private static boolean aboveLine(MinecraftServer server, SettlementData.Town t, InvasionDefinition def) {
        if (def.minPollution() <= 0) return true;
        ServerLevel level = RaidManager.level(server, t.dimension);
        return level != null && ExileServices.pollution().pressure(level, t.center, RaidManager.AIR_RADIUS) >= def.minPollution();
    }

    /** Whether one of the invasion's biomes is near the town (the Drowned Muster's sea, #1240); any town for none. */
    private static boolean near(MinecraftServer server, SettlementData.Town t, InvasionDefinition def) {
        ServerLevel level = RaidManager.level(server, t.dimension);
        return level != null && ForceHabits.near(level, t.center, def.biomes());
    }

    /** Where the waves march: the machine of a {@code "target": "block"} invasion (#1172), if the town has one, else its target. */
    private static Optional<BlockPos> machine(MinecraftServer server, SettlementData.Town t, InvasionDefinition def) {
        ServerLevel level = RaidManager.level(server, t.dimension);
        if (level == null) return Optional.empty();
        if (def.block().isEmpty()) return Optional.of(InvasionTargets.first(level, t.center, def.target())); // #2978
        Optional<BlockPos> found = TargetBlocks.find(level, t.center, def.block().get().block());
        if (found.isPresent() || def.when() != InvasionDefinition.When.SIEGE) return found;
        // Every town can be besieged (#1910): plant a standing standard at the town centre's surface if none stands.
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                t.center.getX(), t.center.getZ());
        BlockPos stand = new BlockPos(t.center.getX(), Math.max(level.getMinBuildHeight() + 1, y), t.center.getZ());
        if (!level.isLoaded(stand)) return Optional.empty();
        level.setBlockAndUpdate(stand, net.minecraft.world.level.block.Blocks.WHITE_BANNER.defaultBlockState());
        return Optional.of(stand);
    }

    /**
     * A feast's muster (docs/calendar.md, Hearthwatch, #1641): heralds invasion {@code id} now against a watched town it
     * fits and {@code also} accepts, with no chance, pace or rest to wait on. Nothing when an invasion is already
     * heralded or under way, a raid band is out, it is still locked, or no town fits. Returns whether it was heralded.
     */
    public static boolean heraldNow(MinecraftServer server, String id, java.util.function.Predicate<SettlementData.Town> also) {
        InvasionData data = InvasionData.get(server);
        if (data.herald != null || data.active != null || RaidData.get(server).active != null) return false;
        Optional<InvasionDefinition> def = InvasionDefinitions.INSTANCE.get(id);
        if (def.isEmpty() || !unlocked(server, def.get())) return false;
        List<SettlementData.Town> fit = eligibleTowns(server, def.get()).stream().filter(also).toList();
        if (fit.isEmpty()) return false;
        herald(server, data, def.get(), fit.get(RNG.nextInt(fit.size())), ChronicleData.day(server));
        return true;
    }

    /** Towns that can receive this invasion now, before a caller chooses a specific target. */
    public static List<SettlementData.Town> eligibleTowns(MinecraftServer server, String id) {
        return InvasionDefinitions.INSTANCE.get(id).map(def -> eligibleTowns(server, def)).orElseGet(List::of);
    }

    private static List<SettlementData.Town> eligibleTowns(MinecraftServer server, InvasionDefinition def) {
        return watched(server).stream().filter(t -> fits(server, t, def)).toList();
    }

    /** Heralds an on-screen realm siege carrying its {@code siegeWar} and {@code siegeTown} ids (#1910). */
    public static void heraldSiege(MinecraftServer server, InvasionData data, InvasionDefinition def,
                                   SettlementData.Town town, long day, int siegeWar, int siegeTown) {
        herald(server, data, def, town, day);
        if (data.herald != null) {
            InvasionData.Herald h = data.herald;
            data.herald = new InvasionData.Herald(h.id(), h.town(), h.day(), h.angle(), h.roles(), siegeWar, siegeTown);
            data.setDirty();
        }
    }

    /**
     * Announces {@code def} against {@code town} for the next night, from the side it will come (the water's, if from
     * it), naming the roles that march with it (docs/invasions-and-defense.md, "The muster reads the walls").
     */
    public static void herald(MinecraftServer server, InvasionData data, InvasionDefinition def,
                              SettlementData.Town town, long day) {
        ServerLevel level = RaidManager.level(server, town.dimension);
        // From the camp its outriders rode home to, if they did (#2185); what they told it is spent.
        OutriderData riders = OutriderData.get(server);
        double angle = riders.camp(def.id(), town.settlement.id).orElse(RNG.nextDouble() * Math.PI * 2);
        riders.heralded(def.id(), town.settlement.id);
        if (level != null && def.fromWater()) angle = InvasionSpawner.waterSide(level, town.center, angle).orElse(angle);
        List<RaidRole> roles = InvasionAftermath.named(data, def.id(), town.settlement.id,
                level == null ? List.copyOf(def.roles()) : InvasionMuster.named(level, def, town.center, angle));
        data.herald = new InvasionData.Herald(def.id(), town.settlement.id, day, angle, roles);
        data.setDirty();
        alarm(server, town.dimension, l -> CommandDefence.herald(l, town.settlement.id, true)); // the town's posts go to alert
        com.cybersicilian.exile_core.skills.Naps.warning(level,town.center);
        TownPace.get(server).blow(town.settlement.id, Blow.INVASION, def.id());
        if (level == null) return;
        String toward = InvasionPlan.compass(angle);
        // Every threat warned: the line names the specialists coming, so the day before is spent answering them.
        String words = InvasionPlan.roleWords(roles);
        Map<String, String> args = new HashMap<>(Map.of("invasion", def.name(), "town", town.settlement.name, "toward", toward));
        if (!words.isEmpty()) args.put("roles", words);
        ChronicleData.record(level, words.isEmpty() ? "invasion_heralded" : "invasion_heralded_roles", town.center, args,
                List.of(), true);
        // Heard, not read (docs/feedback.md): a horn from the quarter they will come from and a smoke signal over it;
        // the name and the town are in the Chronicle.
        for (ServerPlayer p : watchers(level, town.center)) {
            BlockPos far = p.blockPosition().offset((int) (Math.cos(angle) * 24), 0, (int) (Math.sin(angle) * 24));
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.5F, 0.8F);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                    far.getX(), p.getY() + 8, far.getZ(), 6, 1, 2, 1, 0.01);
        }
    }

    /** Starts {@code def} now (the test command): the roles that march are read from the walls as they stand. */
    public static Optional<Component> begin(MinecraftServer server, InvasionData data, InvasionDefinition def,
                                            SettlementData.Town town, long day, double angle) {
        return begin(server, data, def, town, day, angle, List.of());
    }

    /** Starts {@code def} now with the roles its herald {@code named} (none: read from the walls as they stand). */
    public static Optional<Component> begin(MinecraftServer server, InvasionData data, InvasionDefinition def,
                                            SettlementData.Town town, long day, double angle, List<RaidRole> named) {
        if (data.active != null) return Optional.of(Component.translatable("commands.exile_legends.invasion.busy"));
        if (RaidData.get(server).active != null) {
            return Optional.of(Component.translatable("commands.exile_legends.raid.busy"));
        }
        ServerLevel level = RaidManager.level(server, town.dimension);
        if (level == null) return Optional.of(Component.translatable("commands.exile_legends.raid.no_level"));
        if (InvasionSpawner.muster(level, town.center, angle, def.fromWater()).isEmpty()) {
            return Optional.of(Component.translatable("commands.exile_legends.raid.unloaded"));
        }
        Optional<BlockPos> target = machine(server, town, def);
        if (target.isEmpty()) return Optional.of(Component.translatable("commands.exile_legends.invasion.no_target"));
        data.herald = null;
        data.active = new InvasionData.Active(UUID.randomUUID(), def.id(), town.settlement.id, town.dimension,
                town.center.getX(), town.center.getY(), town.center.getZ(), day, angle);
        data.active.named.addAll(named.isEmpty()
                ? InvasionAftermath.named(data, def.id(), town.settlement.id, InvasionMuster.named(level, def, town.center, angle))
                : named);
        InvasionAftermath.begun(data, data.active); // a repeat comes as big as its record says, with its trick (#1909)
        BlockPos goal = target.get();
        data.active.targetX = goal.getX();
        data.active.targetY = goal.getY();
        data.active.targetZ = goal.getZ();
        data.setDirty();
        TownPace.get(server).blow(town.settlement.id, Blow.INVASION, def.id());
        ChronicleData.record(level, "invasion_begun", town.center,
                Map.of("invasion", def.name(), "town", town.settlement.name), List.of(), true);
        level.playSound(null, town.center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 96F, 0.7F);
        if (def.when() == InvasionDefinition.When.THUNDER) { // Storm Night brings its own storm (#2702)
            com.cybersicilian.exile_core.world.weather.Sky.summonThunder(level, town.center);
        }
        return Optional.empty();
    }

    private static void fight(MinecraftServer server, InvasionData data, long day) {
        InvasionData.Active a = data.active;
        Optional<InvasionDefinition> def = InvasionDefinitions.INSTANCE.get(a.id);
        ServerLevel level = RaidManager.level(server, a.dimension);
        Optional<SettlementData.Town> town = SettlementData.get(server).town(a.town);
        if (def.isEmpty() || level == null || town.isEmpty()) {
            end(server, data, InvasionPlan.Step.FADED, day);
            return;
        }
        BlockPos center = new BlockPos(a.centerX, a.centerY, a.centerZ);
        // The stores, the loudest block and the players move: the goal follows them (#2978).
        BlockPos goal = InvasionTargets.aim(level, a, def.get().target(), center, new BlockPos(a.targetX, a.targetY, a.targetZ));
        for (Iterator<Map.Entry<UUID, InvasionData.Member>> it = a.alive.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, InvasionData.Member> e = it.next();
            Entity ent = level.getEntity(e.getKey());
            if (ent instanceof Mob m && m.isAlive()) {
                e.getValue().lastPos = m.blockPosition().asLong();
                InvasionTargets.steer(level, m, def.get().target(), goal, center);
                InvasionSpawner.march(m, goal, def.get().block().isPresent() ? 1.5 : 12);
                if (e.getValue().breacher) InvasionSpawner.breach(level, m, goal);
            } else if (ent == null && level.isLoaded(BlockPos.of(e.getValue().lastPos))) {
                it.remove(); // gone without dying (despawned, discarded): no points
            }
        }
        // The Backlash's loss (#1172): its machine broken by the invaders' blows, or by anyone.
        if (def.get().block().isPresent() && TargetBlocks.gone(level, a, def.get().block().get())) {
            end(server, data, InvasionPlan.Step.LOST, day);
            return;
        }
        // A summoned night climbs till dawn at most (#1171), and a dark-only one (Smog Night's biters) comes only in the
        // dark: the wave on the field at first light is its last.
        if (def.get().stopsAtDawn() && a.stopAt < 0 && !com.cybersicilian.exile_commons.world.TownClock.night(level, town.get())) a.stopAt = a.wavesSent;
        if (a.stopAt >= 0) InvasionAftermath.bearerAtStop(level, a); // its last wave is known now: it carries the standard
        long now = level.getGameTime();
        int last = InvasionPlan.lastWave(def.get().waveCount(), a.stopAt);
        InvasionPlan.Step step = InvasionPlan.step(a.wavesSent, last, a.fieldPoints(),
                a.lastWavePoints, now - a.lastWaveTick, a.alive.size() + com.cybersicilian.exile_legends.raids.Eruptions.pending(a.runId),
                a.killedPoints, a.sentPoints, day, a.startDay, def.get().when() == InvasionDefinition.When.SIEGE);
        switch (step) {
            case NEXT_WAVE -> sendWave(level, a, def.get(), center, now);
            case WON, LOST, FADED -> {
                end(server, data, step, day);
                return;
            }
            case NONE -> {
            }
        }
        data.setDirty();
        showBar(level, a, def.get(), center);
    }

    /** The leader's every-tick work: leash, scaling, its verb and its bar (#1166). */
    private static void leaderTick(MinecraftServer server, InvasionData.Active a) {
        ServerLevel level = RaidManager.level(server, a.dimension);
        Optional<InvasionDefinition.Leader> l = InvasionDefinitions.INSTANCE.get(a.id).flatMap(InvasionDefinition::leader);
        if (level == null || l.isEmpty()) return;
        InvasionLeader.tick(level, a, l.get(), watchers(level, new BlockPos(a.centerX, a.centerY, a.centerZ)));
    }

    /** Sends the next wave (package-private for the Long Toll's GameTest, #1171). */
    static void sendWave(ServerLevel level, InvasionData.Active a, InvasionDefinition def, BlockPos center, long now) {
        int w = a.wavesSent;
        int players = Math.max(1, watchers(level, center).size());
        // The muster reads the walls (docs/invasions-and-defense.md): a muster file's wave is bought against them, already
        // scaled for the players watching, and every wave after the first strikes the side its roles pull hardest.
        List<Front> fronts = InvasionMuster.fronts(level, def, center, a.firstAngle);
        boolean bought = def.muster().isPresent();
        InvasionDefinition.Wave wave = bought
                ? InvasionMuster.wave(def, a, w, fronts, RaidManager.act(level, center), players) : def.wave(w);
        double angle = Approach.angle(a.firstAngle, InvasionMuster.side(a, w, fronts, wave));
        Optional<BlockPos> at = InvasionSpawner.muster(level, center, angle, def.fromWater());
        a.wavesSent++;
        a.lastWaveTick = now;
        a.lastWavePoints = 0;
        if (at.isEmpty()) return;
        if (CommandDefence.loaded()) CommandDefence.wave(level, a.town); // the town's posts go to battle
        // Landers come ashore each at its own point along the shore (#1172); with no shore, at the muster.
        boolean landers = wave.groups().stream().anyMatch(g -> g.role() == RaidRole.LANDER);
        List<BlockPos> shore = landers ? InvasionSpawner.landings(level, center) : List.of();
        // Erupters come up out of the ground inside a town over the eruption's line (biters played for horror).
        boolean erupt = def.eruption().map(e -> e.erupts(ExileServices.pollution().pressure(level, center, RaidManager.AIR_RADIUS)))
                .orElse(false);
        BlockPos goal = new BlockPos(a.targetX, a.targetY, a.targetZ);
        // Each invader marches at its role's weak point on the wave's side, then on the goal (#1906); not from the water.
        Map<RaidRole, BlockPos> aims = def.fromWater() ? Map.of() : RaiderRoles.aims(level, center, angle);
        // The last wave carries the standard (#1909): its first invader that isn't a breacher bears it.
        boolean standard = a.bearer == null && InvasionRecord.bearerWave(w, InvasionPlan.lastWave(def.waveCount(), a.stopAt));
        for (InvasionDefinition.Group g : wave.groups()) {
            // A repeat after a win comes a step bigger (#1909); a muster's budget has grown already.
            int count = bought ? g.count() : InvasionRecord.grown(InvasionPlan.count(g.count(), players), a.steps);
            if (erupt && g.role() == RaidRole.ERUPTER) {
                for (int i = 0; i < count; i++) {
                    InvasionSpawner.erupt(level, a, g, w, goal, center, at.get(), def.eruption().get());
                }
                continue;
            }
            List<RaidRole> roles = InvasionRecord.roles(g.role(), count, a.trick); // its trick turns some fighters
            for (int i = 0; i < count; i++) {
                boolean ashore = g.role() == RaidRole.LANDER && !shore.isEmpty();
                Mob m = InvasionSpawner.spawn(level, ashore ? shore.get(RNG.nextInt(shore.size())) : at.get(), g, a.runId);
                if (m == null) continue;
                InvasionSpawner.variant(level, m, def.variant()); // the Eclipse's Starborn (#2287)
                RaidRole role = roles.get(i);
                RaiderRoles.give(m, role, ashore ? null : aims.get(role), goal);
                InvasionAftermath.ward(m, a.trick, role);
                if (standard && a.bearer == null && g.role() != RaidRole.BREACHER) InvasionAftermath.bear(a, m);
                a.alive.put(m.getUUID(), new InvasionData.Member(g.points(), w, g.role() == RaidRole.BREACHER,
                        m.blockPosition().asLong()));
                a.lastWavePoints += g.points();
                a.sentPoints += g.points();
            }
        }
        def.leader().filter(l -> l.wave() == w).ifPresent(l -> {
            Mob m = InvasionLeader.spawn(level, at.get(), l, a.runId);
            if (m == null) return;
            InvasionSpawner.variant(level, m, def.variant());
            // The Gleaning's elder is a thief of the stores, and can't blink while it holds the stack (#1166).
            if (l.verb() == InvasionDefinition.Verb.BLINK) RaiderRoles.give(m, RaidRole.THIEF, null, goal);
            a.leader = m.getUUID();
            a.alive.put(m.getUUID(), new InvasionData.Member(l.points(), w, false, m.blockPosition().asLong()));
            a.lastWavePoints += l.points();
            a.sentPoints += l.points();
        });
        if (standard) InvasionAftermath.bearerAtStop(level, a); // a wave of breachers only: one of them bears it
        // The horn sounds at the muster point, conveying the direction of the incoming wave.
        Cue.burst(level, net.minecraft.world.phys.Vec3.atCenterOf(at.get()), SoundEvents.RAID_HORN.value(),
                64F, 1F, net.minecraft.core.particles.ParticleTypes.SMOKE, 6);
    }

    /** Ends the active invasion with {@code how}; public for GameTests (#1910). */
    public static void finish(MinecraftServer server, InvasionData data, InvasionPlan.Step how, long day) {
        if (data.active != null) end(server, data, how, day);
    }

    private static void end(MinecraftServer server, InvasionData data, InvasionPlan.Step how, long day) {
        InvasionData.Active a = data.active;
        data.active = null;
        data.lastEnded.put(a.id, day);
        InvasionAftermath.ended(data, a, how); // its record at the town: a win makes the repeat bigger (#1909)
        data.setDirty();
        if (a.isSiege() && (how == InvasionPlan.Step.WON || how == InvasionPlan.Step.LOST
                || how == InvasionPlan.Step.FADED)) {
            com.cybersicilian.exile_core.api.ExileServices.sim().deed(
                    "siege:" + a.runId,
                    new com.cybersicilian.exile.rules.realm.world.SiegeOutcome(
                            new com.cybersicilian.exile.rules.realm.model.Ids.WarId(a.siegeWar),
                            new com.cybersicilian.exile.rules.realm.model.Ids.TownId(a.siegeTown),
                            how == InvasionPlan.Step.LOST));
        }
        TownPace pace = TownPace.get(server);
        pace.blow(a.town, Blow.INVASION, a.id); // the rest starts when it ends
        if (how == InvasionPlan.Step.LOST) pace.hurt(a.town, PaceHooks.SACKED);
        if (bar != null) {
            bar.removeAllPlayers();
            bar = null;
            barRun = null;
        }
        InvasionLeader.clear();
        InvasionTargets.listen(null, BlockPos.ZERO); // the Hush stops listening
        ServerLevel level = RaidManager.level(server, a.dimension);
        String name = InvasionDefinitions.INSTANCE.get(a.id).map(InvasionDefinition::name).orElse(a.id);
        if (level == null) return;
        if (CommandDefence.loaded()) CommandDefence.over(level, a.town); // the town's posts stand down
        for (UUID u : a.alive.keySet()) {
            Entity e = level.getEntity(u);
            if (e != null && e.isAlive()) e.discard();
        }
        BlockPos center = new BlockPos(a.centerX, a.centerY, a.centerZ);
        SettlementData towns = SettlementData.get(server);
        Optional<SettlementData.Town> town = towns.town(a.town);
        String townName = town.map(t -> t.settlement.name).orElse("?");
        Map<String, String> args = new HashMap<>(Map.of("invasion", name, "town", townName));
        switch (how) {
            case WON -> {
                InvasionDefinitions.INSTANCE.get(a.id).ifPresent(d -> FoundryData.get(server).setFlag(d.victoryFlag()));
                com.cybersicilian.exile_core.progress.Ordeals.survived(watchers(level, center), a.id);   // lived through it (#907)
                town.ifPresent(t -> t.settlement.safety = Math.min(100, t.settlement.safety + InvasionPlan.SAFETY_WON));
                ChronicleData.record(level, "invasion_won", center, args, List.copyOf(playerIds(level, center)), true);
                level.playSound(null, center, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 8F, 1F);
            }
            case LOST -> {
                town.ifPresent(t -> t.settlement.safety = Math.max(0, t.settlement.safety - InvasionPlan.SAFETY_LOST));
                ChronicleData.record(level, "invasion_lost", center, args, List.of(), true);
                // Sacked (rule 6): a share of every store taken and relief asks up, as a disaster is (#555, #1909).
                town.ifPresent(t -> com.cybersicilian.exile_legends.relief.ReliefHooks.sacked(server, t));
                level.playSound(null, center, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 8F, 0.5F);   // a low knell
            }
            default -> ChronicleData.record(level, "invasion_faded", center, args, List.of(), false);
        }
        towns.setDirty();
    }

    private static void showBar(ServerLevel level, InvasionData.Active a, InvasionDefinition def, BlockPos center) {
        if (bar == null || !a.runId.equals(barRun)) {
            if (bar != null) bar.removeAllPlayers();
            bar = new ServerBossEvent(Component.literal(def.name()), BossEvent.BossBarColor.RED,
                    BossEvent.BossBarOverlay.NOTCHED_10);
            barRun = a.runId;
        }
        // Like Terraria's, the bar fills with kills: what was sent plus what the waves still to come are worth.
        int planned = a.sentPoints, last = InvasionPlan.lastWave(def.waveCount(), a.stopAt);
        for (int w = a.wavesSent; w < last; w++) planned += InvasionRecord.grown(def.wavePoints(w), a.steps);
        bar.setName(Component.translatable("exile_legends.invasion.bar", def.name(), a.wavesSent, last));
        bar.setProgress(Math.min(1F, (float) a.killedPoints / Math.max(1, planned)));
        List<ServerPlayer> near = watchers(level, center);
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!near.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : near) bar.addPlayer(p);
    }

    static List<ServerPlayer> watchers(ServerLevel level, BlockPos center) {
        List<ServerPlayer> out = new ArrayList<>();
        double r = RaidManager.WATCH_RANGE;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            double dx = p.getX() - center.getX(), dz = p.getZ() - center.getZ();
            if (dx * dx + dz * dz <= r * r) out.add(p);
        }
        return out;
    }

    private static List<UUID> playerIds(ServerLevel level, BlockPos center) {
        return watchers(level, center).stream().map(Entity::getUUID).toList();
    }

    // --- events ---

    /** The bar holds players; a new server (or a reloaded world in the same game) starts without it. */
    public static void onStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
        barRun = null;
        InvasionLeader.clear();
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        CompoundTag tag = event.getEntity().getPersistentData();
        if (!tag.hasUUID(InvasionSpawner.TAG)) return;
        InvasionData data = InvasionData.get(level.getServer());
        if (data.active == null || !data.active.runId.equals(tag.getUUID(InvasionSpawner.TAG))) return;
        InvasionData.Member m = data.active.alive.remove(event.getEntity().getUUID());
        if (m != null) {
            data.active.killedPoints += m.points;
            data.setDirty();
            Optional<InvasionDefinition> def = InvasionDefinitions.INSTANCE.get(data.active.id);
            InvasionAftermath.fell(event, data.active, def); // how it died, and the standard-bearer's banner (#1909)
            // Its drops, and on a climbing night those its wave has reached: the deeper wave pays more (#1171).
            def.ifPresent(d -> d.dropsFor(m.wave).forEach(x -> drop(event, x)));
            if (InvasionLeader.leader(event.getEntity())) def.ifPresent(d -> leaderFell(level, data.active, d, event));
        }
    }

    /** The leader's own drop, and its fall in the Chronicle with the defenders who saw it (#1166). */
    private static void leaderFell(ServerLevel level, InvasionData.Active a, InvasionDefinition def, LivingDeathEvent event) {
        def.leader().flatMap(InvasionDefinition.Leader::drop).ifPresent(d -> drop(event, d));
        InvasionLeader.clear();
        BlockPos center = new BlockPos(a.centerX, a.centerY, a.centerZ);
        String town = SettlementData.get(level.getServer()).town(a.town).map(t -> t.settlement.name).orElse("?");
        String leader = def.leader().map(InvasionDefinition.Leader::name).orElse(def.name());
        ChronicleData.record(level, "invasion_leader_slain", center,
                Map.of("leader", leader, "invasion", def.name(), "town", town), playerIds(level, center), true);
    }

    /** Invasion rule 4: each invader killed leaves the stuff of its answer (the Drowned Muster's abyssmarine, #1240). */
    private static void drop(LivingDeathEvent event, InvasionDefinition.Drop d) {
        ResourceLocation rl = ResourceLocation.tryParse(d.item());
        Optional<Item> item = rl == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(rl);
        item.ifPresent(i -> event.getEntity().spawnAtLocation(new ItemStack(i, d.count())));
    }

    /**
     * Invaders saved in a chunk after their invasion ended never come back; live ones get their town target again.
     * Only a mob read back from disk is turned away. A fresh one always joins: {@link InvasionSpawner#spawn} makes it
     * for the run it was asked for, and turning it away because that run is not the one in {@link InvasionData#active}
     * left the mob made, tagged and returned but never in the world (the leader GameTests, 2026-12-14: five of six
     * failed on a leader no entity query could find).
     */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)) return;
        CompoundTag tag = event.getEntity().getPersistentData();
        if (!tag.hasUUID(InvasionSpawner.TAG)) return;
        InvasionData data = InvasionData.get(level.getServer());
        if (data.active == null || !data.active.runId.equals(tag.getUUID(InvasionSpawner.TAG))) {
            event.setCanceled(true);
        } else if (event.getEntity() instanceof Mob m) {
            InvasionSpawner.targetTownsfolk(m);
        }
    }
}
