package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.Roles;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * The battle report (docs/plans/command-post-rts.md §3, "sees results"): while a town's alarm stands at battle, every
 * foe that falls in it is counted by who felled it (players, the post's units, or the town's works: turrets, traps,
 * fire), and every unit of the town that falls is counted as lost. When the battle ends the tally is kept with the
 * town's alarm, and the post's prep list shows it, live during the fight and as the last battle after. Icons and
 * figures; the words wait on hover.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class Battles {
    /** One battle's figures. {@code ticks} is how long it ran (so far, while {@code running}). */
    public record Report(int byPlayers, int byUnits, int byWorks, int lost, long ticks, boolean running) {
        public int felled() {
            return byPlayers + byUnits + byWorks;
        }

        public void write(FriendlyByteBuf b) {
            b.writeVarInt(byPlayers);
            b.writeVarInt(byUnits);
            b.writeVarInt(byWorks);
            b.writeVarInt(lost);
            b.writeVarLong(Math.max(0, ticks));
            b.writeBoolean(running);
        }

        public static Report read(FriendlyByteBuf b) {
            return new Report(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readBoolean());
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("players", byPlayers);
            t.putInt("units", byUnits);
            t.putInt("works", byWorks);
            t.putInt("lost", lost);
            t.putLong("ticks", ticks);
            return t;
        }

        static Report load(CompoundTag t) {
            return new Report(t.getInt("players"), t.getInt("units"), t.getInt("works"), t.getInt("lost"), t.getLong("ticks"), false);
        }
    }

    /** A battle being fought: the counts so far and when it began. */
    private static final class Tally {
        final long start;
        int players, units, works, lost;

        Tally(long start) {
            this.start = start;
        }

        Report report(long now, boolean running) {
            return new Report(players, units, works, lost, now - start, running);
        }
    }

    /** Battles under way, by town. Lost on a restart; a death in a town still at battle starts a fresh count. */
    private static final Map<UUID, Tally> RUNNING = new HashMap<>();

    private Battles() {
    }

    /**
     * The town's alarm moved ({@link Alarms}): a battle begins its count, and one that ends is kept as the town's last
     * battle. Returns the report of a battle that just ended, else null.
     */
    @Nullable
    static Report moved(ServerLevel level, UUID town, AlarmBook.Entry entry, Alarm.State was, Alarm.State next) {
        long now = level.getGameTime();
        if (next == Alarm.State.BATTLE) {
            RUNNING.putIfAbsent(town, new Tally(now));
            return null;
        }
        if (was != Alarm.State.BATTLE) return null;
        Tally t = RUNNING.remove(town);
        if (t == null) return null;
        Report r = t.report(now, false);
        entry.last = r;
        return r;
    }

    /** What the post shows: the battle under way, else the town's last one. */
    public static Optional<Report> report(ServerLevel level, UUID town) {
        Tally t = RUNNING.get(town);
        if (t != null) return Optional.of(t.report(level.getGameTime(), true));
        return AlarmBook.get(level).find(town).flatMap(AlarmBook.Entry::last);
    }

    /** After Commanding's Not Today has had its say: a death that stands is counted. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent e) {
        if (e.isCanceled()) return;
        LivingEntity dead = e.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || AlarmBook.get(level).quiet()) return;
        boolean unit = Roles.unit(dead);
        boolean foe = !unit && (dead instanceof Enemy || Defences.invader(dead));
        if (!unit && !foe) return;
        UUID town = Alarms.town(level, dead.blockPosition());
        Tally t = RUNNING.get(town);
        if (t == null) {
            if (Alarms.state(level, town) != Alarm.State.BATTLE) return;
            t = new Tally(level.getGameTime());
            RUNNING.put(town, t);
        }
        if (unit) {
            t.lost++;
            return;
        }
        Entity by = e.getSource().getEntity();
        if (by instanceof ServerPlayer) t.players++;
        else if (by instanceof PathfinderMob m && Roles.unit(m)) t.units++;
        else t.works++;
    }
}
