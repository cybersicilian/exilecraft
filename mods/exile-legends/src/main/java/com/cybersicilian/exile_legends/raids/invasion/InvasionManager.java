package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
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
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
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

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 21) return;
        InvasionData data = InvasionData.get(server);
        long day = ChronicleData.day(server);
        boolean night = server.overworld().isNight();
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
            } else if (InvasionPlan.begins(h.day(), day, night)) {
                begin(server, data, def.get(), town.get(), day, h.angle());
            }
        } else if (night && data.lastRollDay != day && RaidData.get(server).active == null) {
            data.lastRollDay = day;
            data.setDirty();
            roll(server, data, day);
        }
    }

    private static void roll(MinecraftServer server, InvasionData data, long day) {
        FoundryData flags = FoundryData.get(server);
        List<SettlementData.Town> watched = new ArrayList<>();
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            ServerLevel level = RaidManager.level(server, t.dimension);
            if (level != null && !watchers(level, t.center).isEmpty()) watched.add(t);
        }
        if (watched.isEmpty()) return;
        for (InvasionDefinition def : InvasionDefinitions.INSTANCE.all()) {
            if (!def.unlock().isEmpty() && !flags.hasFlag(def.unlock())) continue;
            Long ended = data.lastEnded.get(def.id());
            if (ended != null && day < ended + def.cooldownDays()) continue;
            if (RNG.nextDouble() >= def.chance()) continue;
            List<SettlementData.Town> fit = watched.stream()
                    .filter(t -> t.settlement.tier.ordinal() >= def.minTier()).toList();
            if (fit.isEmpty()) continue;
            herald(server, data, def, fit.get(RNG.nextInt(fit.size())), day);
            return;
        }
    }

    /** Announces {@code def} against {@code town} for the next night. */
    public static void herald(MinecraftServer server, InvasionData data, InvasionDefinition def,
                              SettlementData.Town town, long day) {
        double angle = RNG.nextDouble() * Math.PI * 2;
        data.herald = new InvasionData.Herald(def.id(), town.settlement.id, day, angle);
        data.setDirty();
        ServerLevel level = RaidManager.level(server, town.dimension);
        if (level == null) return;
        String toward = InvasionPlan.compass(angle);
        ChronicleData.record(level, "invasion_heralded", town.center,
                Map.of("invasion", def.name(), "town", town.settlement.name, "toward", toward), List.of(), true);
        Component line = Component.translatable("exile_legends.invasion.herald", def.name(), town.settlement.name,
                Component.translatable("exile_legends.compass." + toward)).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : watchers(level, town.center)) {
            p.sendSystemMessage(line);
            BlockPos far = p.blockPosition().offset((int) (Math.cos(angle) * 24), 0, (int) (Math.sin(angle) * 24));
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.5F, 0.8F);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                    far.getX(), p.getY() + 8, far.getZ(), 6, 1, 2, 1, 0.01);
        }
    }

    /** Starts {@code def} now (the herald's night, or the test command). */
    public static Optional<Component> begin(MinecraftServer server, InvasionData data, InvasionDefinition def,
                                            SettlementData.Town town, long day, double angle) {
        if (data.active != null) return Optional.of(Component.translatable("commands.exile_legends.invasion.busy"));
        if (RaidData.get(server).active != null) {
            return Optional.of(Component.translatable("commands.exile_legends.raid.busy"));
        }
        ServerLevel level = RaidManager.level(server, town.dimension);
        if (level == null) return Optional.of(Component.translatable("commands.exile_legends.raid.no_level"));
        if (InvasionSpawner.muster(level, town.center, angle).isEmpty()) {
            return Optional.of(Component.translatable("commands.exile_legends.raid.unloaded"));
        }
        data.herald = null;
        data.active = new InvasionData.Active(UUID.randomUUID(), def.id(), town.settlement.id, town.dimension,
                town.center.getX(), town.center.getY(), town.center.getZ(), day, angle);
        data.setDirty();
        ChronicleData.record(level, "invasion_begun", town.center,
                Map.of("invasion", def.name(), "town", town.settlement.name), List.of(), true);
        level.playSound(null, town.center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 96F, 0.7F);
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
        for (Iterator<Map.Entry<UUID, InvasionData.Member>> it = a.alive.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, InvasionData.Member> e = it.next();
            Entity ent = level.getEntity(e.getKey());
            if (ent instanceof Mob m && m.isAlive()) {
                e.getValue().lastPos = m.blockPosition().asLong();
                InvasionSpawner.march(m, center);
                if (e.getValue().breacher) InvasionSpawner.breach(level, m, center);
            } else if (ent == null && level.isLoaded(BlockPos.of(e.getValue().lastPos))) {
                it.remove(); // gone without dying (despawned, discarded): no points
            }
        }
        long now = level.getGameTime();
        InvasionPlan.Step step = InvasionPlan.step(a.wavesSent, def.get().waves().size(), a.fieldPoints(),
                a.lastWavePoints, now - a.lastWaveTick, a.alive.size(), a.killedPoints, a.sentPoints, day, a.startDay);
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

    private static void sendWave(ServerLevel level, InvasionData.Active a, InvasionDefinition def, BlockPos center,
                                 long now) {
        int w = a.wavesSent;
        double angle = InvasionPlan.side(w, a.firstAngle);
        Optional<BlockPos> at = InvasionSpawner.muster(level, center, angle);
        a.wavesSent++;
        a.lastWaveTick = now;
        a.lastWavePoints = 0;
        if (at.isEmpty()) return;
        int players = Math.max(1, watchers(level, center).size());
        for (InvasionDefinition.Group g : def.waves().get(w).groups()) {
            for (int i = 0; i < InvasionPlan.count(g.count(), players); i++) {
                Mob m = InvasionSpawner.spawn(level, at.get(), g, a.runId);
                if (m == null) continue;
                a.alive.put(m.getUUID(), new InvasionData.Member(g.points(), w, g.role() == InvasionDefinition.Role.BREACHER,
                        m.blockPosition().asLong()));
                a.lastWavePoints += g.points();
                a.sentPoints += g.points();
            }
        }
        level.playSound(null, at.get(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64F, 1F);
        Component line = Component.translatable("exile_legends.invasion.wave", w + 1, def.waves().size(),
                Component.translatable("exile_legends.compass." + InvasionPlan.compass(angle))).withStyle(ChatFormatting.RED);
        for (ServerPlayer p : watchers(level, center)) p.displayClientMessage(line, true);
    }

    private static void end(MinecraftServer server, InvasionData data, InvasionPlan.Step how, long day) {
        InvasionData.Active a = data.active;
        data.active = null;
        data.lastEnded.put(a.id, day);
        data.setDirty();
        if (bar != null) {
            bar.removeAllPlayers();
            bar = null;
            barRun = null;
        }
        ServerLevel level = RaidManager.level(server, a.dimension);
        String name = InvasionDefinitions.INSTANCE.get(a.id).map(InvasionDefinition::name).orElse(a.id);
        if (level == null) return;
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
                town.ifPresent(t -> t.settlement.safety = Math.min(100, t.settlement.safety + InvasionPlan.SAFETY_WON));
                ChronicleData.record(level, "invasion_won", center, args, List.copyOf(playerIds(level, center)), true);
                level.playSound(null, center, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 8F, 1F);
            }
            case LOST -> {
                town.ifPresent(t -> t.settlement.safety = Math.max(0, t.settlement.safety - InvasionPlan.SAFETY_LOST));
                ChronicleData.record(level, "invasion_lost", center, args, List.of(), true);
            }
            default -> ChronicleData.record(level, "invasion_faded", center, args, List.of(), false);
        }
        towns.setDirty();
        Component line = Component.translatable("exile_legends.invasion." + how.name().toLowerCase(java.util.Locale.ROOT),
                name, townName).withStyle(how == InvasionPlan.Step.WON ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        for (ServerPlayer p : watchers(level, center)) p.sendSystemMessage(line);
    }

    private static void showBar(ServerLevel level, InvasionData.Active a, InvasionDefinition def, BlockPos center) {
        if (bar == null || !a.runId.equals(barRun)) {
            if (bar != null) bar.removeAllPlayers();
            bar = new ServerBossEvent(Component.literal(def.name()), BossEvent.BossBarColor.RED,
                    BossEvent.BossBarOverlay.NOTCHED_10);
            barRun = a.runId;
        }
        // Like Terraria's, the bar fills with kills: what was sent plus what the waves still to come are worth.
        int planned = a.sentPoints;
        for (int w = a.wavesSent; w < def.waves().size(); w++) planned += def.waves().get(w).points();
        bar.setName(Component.translatable("exile_legends.invasion.bar", def.name(), a.wavesSent, def.waves().size()));
        bar.setProgress(Math.min(1F, (float) a.killedPoints / Math.max(1, planned)));
        List<ServerPlayer> near = watchers(level, center);
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!near.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : near) bar.addPlayer(p);
    }

    private static List<ServerPlayer> watchers(ServerLevel level, BlockPos center) {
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
        }
    }

    /** Invaders saved in a chunk after their invasion ended never come back; live ones get their town target again. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        CompoundTag tag = event.getEntity().getPersistentData();
        if (!tag.hasUUID(InvasionSpawner.TAG)) return;
        InvasionData data = InvasionData.get(level.getServer());
        if (data.active == null || !data.active.runId.equals(tag.getUUID(InvasionSpawner.TAG))) {
            event.setCanceled(true);
        } else if (event.loadedFromDisk() && event.getEntity() instanceof Mob m) {
            InvasionSpawner.targetTownsfolk(m);
        }
    }
}
