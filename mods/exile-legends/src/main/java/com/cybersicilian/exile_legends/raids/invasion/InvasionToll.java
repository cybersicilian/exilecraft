package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

/**
 * The Long Toll's summons (#1171; docs/invasions-and-defense.md, row 17): a summoned invasion is called by a toll loud
 * enough at a town at night, a sound level and not one bell item (Eternal Nether's netherite bell alone, Alloyed's
 * bronze bell, or three village bells rung together). Rung loud again while its night climbs, the wave on the field
 * is the last. Tolls are kept a few seconds per town in memory; nothing is scanned.
 */
public final class InvasionToll {
    private static final Map<UUID, List<InvasionPlan.Toll>> HEARD = new HashMap<>();
    private static final Random RNG = new Random();

    private InvasionToll() {
    }

    public static void onSound(PlayLevelSoundEvent.AtPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getSound() == null) return;
        BlockPos at = BlockPos.containing(event.getPosition());
        if (!LocalSky.isNightAt(level, at)) return;   // night over the bell, by its own sun (#1689)
        SoundEvent sound = event.getSound().value();
        heard(level, at, sound.getLocation().toString(), event.getOriginalVolume());
    }

    /** One toll of {@code sound} at {@code pos}; summons or ends a summoned invasion at its town when loud enough. */
    static void heard(ServerLevel level, BlockPos pos, String sound, double volume) {
        List<InvasionDefinition> summoned = InvasionDefinitions.INSTANCE.all().stream()
                .filter(d -> d.summon().isPresent() && d.summon().get().sounds().contains(sound)).toList();
        if (summoned.isEmpty()) return;
        MinecraftServer server = level.getServer();
        SettlementData towns = SettlementData.get(server);
        Optional<SettlementData.Town> town = towns.townAt(level, pos).or(() -> towns.nearest(level, pos, InvasionPlan.TOLL_REACH));
        if (town.isEmpty()) return;
        long now = level.getGameTime();
        List<InvasionPlan.Toll> tolls = HEARD.computeIfAbsent(town.get().settlement.id, k -> new ArrayList<>());
        tolls.removeIf(t -> now - t.tick() > InvasionPlan.TOLL_WINDOW);
        tolls.add(new InvasionPlan.Toll(sound, pos.asLong(), volume, now));
        InvasionData data = InvasionData.get(server);
        if (data.active != null) {
            lastToll(level, data, town.get(), tolls, now);
            return;
        }
        if (data.herald != null || RaidData.get(server).active != null) return;
        long day = ChronicleData.day(server);
        for (InvasionDefinition def : summoned) {
            if (!InvasionManager.unlocked(server, def) || !InvasionManager.rested(data, def, day)) continue;
            if (town.get().settlement.tier.ordinal() < def.minTier()) continue;
            if (InvasionPlan.loudness(tolls, def.summon().get().sounds(), now) < def.summon().get().volume()) continue;
            if (InvasionManager.begin(server, data, def, town.get(), day, RNG.nextDouble() * Math.PI * 2).isEmpty()) tolls.clear();
            return;
        }
    }

    /** Rung loud again at its town while a summoned night climbs: the wave on the field is its last (#1171). */
    private static void lastToll(ServerLevel level, InvasionData data, SettlementData.Town town, List<InvasionPlan.Toll> tolls,
                                 long now) {
        InvasionData.Active a = data.active;
        Optional<InvasionDefinition> def = InvasionDefinitions.INSTANCE.get(a.id);
        if (def.isEmpty() || def.get().summon().isEmpty() || !a.town.equals(town.settlement.id) || a.wavesSent == 0 || a.stopAt >= 0) return;
        if (InvasionPlan.loudness(tolls, def.get().summon().get().sounds(), now) < def.get().summon().get().volume()) return;
        a.stopAt = a.wavesSent;
        data.setDirty();
        tolls.clear();
        ChronicleData.record(level, "invasion_last_toll", town.center,
                Map.of("invasion", def.get().name(), "town", town.settlement.name, "wave", String.valueOf(a.wavesSent)),
                List.of(), true);
    }

    /** Tolls are not saved: a restart forgets the last few seconds. */
    public static void onStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        HEARD.clear();
    }
}
