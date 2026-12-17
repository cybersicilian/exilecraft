package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CommonsPosts;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.skill.Commanding;
import com.cybersicilian.exile_command.squad.SquadTowns;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Each town's alarm (#1922; docs/plans/command-post-rts.md §3): peace, alert or battle, moved by exile-rules'
 * {@link Alarm} from the post's peg, the alarm bell, a herald, the waves and their end, first light and a town gone
 * calm; and the rally point a commander plants. Units read their duty from it ({@link #duty}), and every open post over
 * the town sees a change at once ({@link Readout#changed}).
 */
public final class Alarms {
    /** How often the alarm looks for first light and a calm town. */
    static final int TICK_EVERY = 100;
    /** A bell rung again within this many ticks tolls once. */
    static final int BELL_COOLDOWN = 20;
    /** Invaders this near a ringing bell glow for {@link #GLOW} ticks, as round a village bell. */
    static final int RESONATE = 48, GLOW = 60;
    /** Without Exile Commons a town has no hall: its calm is judged this far round the muster point. */
    static final int LOOSE_TOWN = 64;
    /** A guard who sees an invader rings the nearest bell this near. */
    public static final int BELL_REACH = 48;
    private static final float TOLL_VOLUME = 3.0F;
    /** How thick a roof the rally point looks through, and how far under it for the room's floor. */
    static final int ROOF = 3, UNDER_ROOF = 10;

    private static final Map<GlobalPos, Long> RUNG = new HashMap<>();
    private static final Map<ResourceKey<Level>, Boolean> NIGHT = new HashMap<>();
    private static final Map<UUID, Boolean> TOWN_NIGHT = new HashMap<>();

    private Alarms() {
    }

    /** The town {@code pos} belongs to, keyed as its squads are. */
    public static UUID town(ServerLevel level, BlockPos pos) {
        return SquadTowns.key(level, pos);
    }

    /** The town a unit answers the alarm of: its home's, else the one it stands in. */
    public static UUID town(ServerLevel level, PathfinderMob mob) {
        return SquadTowns.key(level, SquadTowns.home(level, mob));
    }

    public static Alarm.State state(ServerLevel level, UUID town) {
        return AlarmBook.get(level).find(town).map(AlarmBook.Entry::state).orElse(Alarm.State.PEACE);
    }

    /** What a unit in {@code role} does under its town's alarm. */
    public static Alarm.Duty duty(ServerLevel level, PathfinderMob mob, RoleKind role) {
        if (AlarmBook.get(level).quiet()) return Alarm.Duty.USUAL;
        return Alarm.duty(role.hand(), state(level, town(level, mob)));
    }

    /** A commander's choice from the post's peg. */
    public static void set(ServerLevel level, UUID town, Alarm.State asked) {
        if (move(level, town, Alarm.Cause.PEG, asked)) Readout.changed(level, town);
    }

    public static void cause(ServerLevel level, UUID town, Alarm.Cause cause) {
        if (move(level, town, cause, null)) Readout.changed(level, town);
    }

    /** A herald's word for the town stands ({@code standing}) or has lapsed. */
    public static void herald(ServerLevel level, UUID town, boolean standing) {
        AlarmBook book = AlarmBook.get(level);
        AlarmBook.Entry e = book.entry(town);
        boolean changed = e.heralded != standing;
        e.heralded = standing;
        if (standing) changed |= move(level, town, Alarm.Cause.HERALD, null);
        else if (e.state == Alarm.State.ALERT) changed |= move(level, town, Alarm.Cause.OVER, null);
        if (changed) {
            book.setDirty();
            Readout.changed(level, town);
        }
    }

    /**
     * The bell at {@code bell} rings: a toll heard across the town, the town goes to battle with its guards mustering at
     * this bell, and invaders near it glow a moment. Rung twice within {@link #BELL_COOLDOWN} ticks, it tolls once.
     */
    public static void ring(ServerLevel level, BlockPos bell) {
        ring(level, bell, false);
    }

    /**
     * As {@link #ring(ServerLevel, BlockPos)}; a bell a player rang ({@code lure}: by hand, with an arrow or by wire, not
     * a guard's or a drum's) also lures the raiders' next wave to its side of the town (#1912, through {@link Defences}).
     */
    public static void ring(ServerLevel level, BlockPos bell, boolean lure) {
        long now = level.getGameTime();
        GlobalPos at = GlobalPos.of(level.dimension(), bell.immutable());
        Long last = RUNG.get(at);
        if (last != null && now - last < BELL_COOLDOWN) return;
        RUNG.put(at, now);
        level.playSound(null, bell, CommandRegistries.ALARM_BELL_RING.get(), SoundSource.BLOCKS, TOLL_VOLUME, 1.0F);
        AlarmBellBlockEntity.toll(level, bell);
        level.gameEvent(null, GameEvent.BLOCK_CHANGE, bell);
        UUID town = town(level, bell);
        AlarmBook book = AlarmBook.get(level);
        book.entry(town).muster = at.pos();
        book.setDirty();
        move(level, town, Alarm.Cause.BELL, null);
        if (lure) Defences.lure(level, at.pos(), town);
        Readout.changed(level, town);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(bell).inflate(RESONATE), Defences::invader)) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW));
        }
    }

    /** Moves the town's alarm; true when it changed. A call to arms restarts the calm count. */
    private static boolean move(ServerLevel level, UUID town, Alarm.Cause cause, @Nullable Alarm.State asked) {
        AlarmBook book = AlarmBook.get(level);
        AlarmBook.Entry e = book.entry(town);
        Alarm.State next = Alarm.next(e.state, cause, asked, e.heralded);
        if (next == Alarm.State.BATTLE) e.lastHostile = level.getGameTime();
        if (next == e.state) return false;
        Battles.Report ended = Battles.moved(level, town, e, e.state, next);
        Commanding.alarmMoved(level, town, ended);
        e.state = next;
        if (next == Alarm.State.PEACE) e.muster = null;
        book.setDirty();
        return true;
    }

    public static Optional<BlockPos> rally(ServerLevel level, UUID town) {
        return AlarmBook.get(level).find(town).flatMap(AlarmBook.Entry::rally);
    }

    /** Plants the town's rally point, or takes it up ({@code at} null). */
    public static void rally(ServerLevel level, UUID town, @Nullable BlockPos at) {
        AlarmBook book = AlarmBook.get(level);
        book.entry(town).rally = at == null ? null : at.immutable();
        book.setDirty();
        Readout.changed(level, town);
    }

    /**
     * Where a rally point goes for the block the view looked at: a roof seen from above (up to {@link #ROOF} blocks
     * thick) puts it on the floor of the room beneath, if that is a room (inside one of the town's rooms with Exile
     * Commons, under a roof without); anything else puts it on top of the block.
     */
    public static BlockPos rallySpot(ServerLevel level, BlockPos seen) {
        int top = 1;
        while (top <= ROOF && !clear(level, seen.below(top))) top++;
        if (top > ROOF) return seen.above();
        for (int dy = top; dy <= UNDER_ROOF; dy++) {
            BlockPos p = seen.below(dy);
            if (!clear(level, p)) break;
            if (!clear(level, p.below())) {
                boolean room = !level.canSeeSky(p) && (!commons() || CommonsPosts.inRoom(level, p));
                return room ? p : seen.above();
            }
        }
        return seen.above();
    }

    private static boolean clear(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    /** Where a unit's town gathers in battle: the bell that rang if it still hangs, else the rally point, else the hall. */
    public static BlockPos muster(ServerLevel level, PathfinderMob mob) {
        UUID town = town(level, mob);
        Optional<AlarmBook.Entry> e = AlarmBook.get(level).find(town);
        BlockPos bell = e.flatMap(AlarmBook.Entry::muster).orElse(null);
        if (bell != null && standing(level, bell)) return bell;
        return e.flatMap(AlarmBook.Entry::rally).orElseGet(() -> center(level, town).orElse(mob.blockPosition()));
    }

    /** The town's hall, with Exile Commons. */
    public static Optional<BlockPos> center(ServerLevel level, UUID town) {
        return commons() ? CommonsPosts.center(level, town) : Optional.empty();
    }

    /** The nearest alarm bell within {@code reach} of {@code from}. */
    public static Optional<BlockPos> nearestBell(ServerLevel level, BlockPos from, int reach) {
        BlockPos best = null;
        double bestD = (double) reach * reach;
        for (long p : AlarmBook.get(level).bells()) {
            BlockPos b = BlockPos.of(p);
            double d = b.distSqr(from);
            if (d <= bestD && standing(level, b)) {
                best = b;
                bestD = d;
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean standing(ServerLevel level, BlockPos bell) {
        return level.isLoaded(bell) && level.getBlockState(bell).is(CommandRegistries.ALARM_BELL.get());
    }

    /** Every {@link #TICK_EVERY} ticks per level: first light steps alarms down, and a battle with no hostile left ends. */
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % TICK_EVERY != 0) return;
        boolean night = level.isNight();
        boolean dawn = Boolean.TRUE.equals(NIGHT.put(level.dimension(), night)) && !night;
        long now = level.getGameTime();
        RUNG.values().removeIf(t -> now - t > BELL_COOLDOWN);
        AlarmBook book = AlarmBook.get(level);
        // With Commons each town has first light by its own clock (a cavern town's lamp-day, #2758).
        java.util.Set<UUID> dawns = commons() ? townDawns(level, book.towns().keySet()) : null;
        if (book.quiet() && (dawns == null ? !dawn : dawns.isEmpty())) return;
        for (Map.Entry<UUID, AlarmBook.Entry> en : List.copyOf(book.towns().entrySet())) {
            UUID town = en.getKey();
            AlarmBook.Entry e = en.getValue();
            if (dawns == null ? dawn : dawns.contains(town)) {
                cause(level, town, Alarm.Cause.DAWN);
            } else if (e.state == Alarm.State.BATTLE) {
                if (hostileIn(level, town, e)) e.lastHostile = now;
                else if (now - e.lastHostile >= Alarm.CALM_TICKS) cause(level, town, Alarm.Cause.CALM);
            }
        }
    }

    /** Towns whose night has just ended by their own clock ({@code TownClock}, #2758); remembers each town's night. */
    private static java.util.Set<UUID> townDawns(ServerLevel level, java.util.Set<UUID> towns) {
        java.util.Set<UUID> out = new java.util.HashSet<>();
        for (UUID town : towns) {
            boolean night = CommonsPosts.night(level, town);
            if (Boolean.TRUE.equals(TOWN_NIGHT.put(town, night)) && !night) out.add(town);
        }
        return out;
    }

    /** Whether a hostile or an invader is inside the town (its hall's radius, else round its muster point). */
    private static boolean hostileIn(ServerLevel level, UUID town, AlarmBook.Entry e) {
        Optional<BlockPos> hall = center(level, town);
        BlockPos c = hall.or(e::muster).or(e::rally).orElse(null);
        if (c == null) return false;
        int r = hall.isPresent() ? CommonsPosts.radius() : LOOSE_TOWN;
        AABB box = new AABB(c).inflate(r, Math.min(r, 48), r);
        return !level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && (m instanceof Enemy && !Roles.unit(m) || Defences.invader(m)))
                .isEmpty();
    }

    private static boolean commons() {
        return ModList.get().isLoaded("exile_commons");
    }
}
