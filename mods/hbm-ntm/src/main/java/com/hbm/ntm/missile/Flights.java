package com.hbm.ntm.missile;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.nuke.Craters;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The strategic missiles in the air over one level (#2528), saved with it. Each tick a flight that has arrived loads the
 * cells its warhead works in (the impact's chunk, or a crater's reach) with a ticket of its own, finds the ground and
 * sets the warhead off; the ticket goes once the work is done (a crater: when the crater queue is idle). In between,
 * nothing is loaded for it. Players within {@link #DRAW_REACH} see a {@link MissileEntity} where it flies.
 */
public final class Flights extends SavedData {
    private static final String NAME = "hbm_missiles";
    /** Blocks within which a player sees a missile drawn. */
    static final double DRAW_REACH = 320;
    /** Ticks a conventional impact keeps its chunk. */
    static final int HOLD = 100;
    /** The tickets a landing holds; none survive a restart (a crater resumes where chunks are loaded). */
    public static final TicketController TICKETS = new TicketController(HbmNtm.id("missile"), (level, tickets) -> {
        for (UUID id : List.copyOf(tickets.getEntityTickets().keySet())) tickets.removeAllTickets(id);
    });

    private record Landing(UUID id, int cx, int cz, int reach, long since, boolean crater) {}

    private final List<Flight> flights = new ArrayList<>();
    private final List<Landing> landings = new ArrayList<>();
    /** Where the last warhead came down (not saved; for tests and the debug screen). */
    private @Nullable BlockPos lastImpact;

    private Flights() {}

    public static Flights of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Flights::new, (tag, registries) -> load(tag), null), NAME);
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level) of(level).tick(level);
        });
    }

    /** Puts {@code flight} in the air. */
    public void add(Flight flight) {
        flights.add(flight);
        setDirty();
    }

    public List<Flight> all() { return List.copyOf(flights); }

    public @Nullable BlockPos lastImpact() { return lastImpact; }

    public @Nullable Flight byId(UUID id) {
        for (Flight f : flights) if (f.id.equals(id)) return f;
        return null;
    }

    /** Flights now within {@code radius} blocks of {@code centre}, clear of their pad and not yet down. */
    public List<Flight> near(Vec3 centre, double radius, long now) {
        List<Flight> out = new ArrayList<>();
        for (Flight f : flights) {
            double t = f.progress(now);
            if (!f.intercepted && t > 0.05 && t < 1 && f.at(now).distanceToSqr(centre) <= radius * radius) out.add(f);
        }
        return out;
    }

    /** Shoots {@code flight} down: it bursts in the air where it is, harmlessly, and its warhead is lost. */
    public void intercept(ServerLevel level, Flight flight) {
        if (flight.intercepted) return;
        flight.intercepted = true;
        setDirty();
        Vec3 p = flight.at(level.getGameTime());
        if (level.isLoaded(BlockPos.containing(p))) {
            level.explode(null, p.x, p.y, p.z, 3f, Level.ExplosionInteraction.NONE);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        level.playSound(null, BlockPos.containing(p), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8f, 0.8f);
        discardDrawn(level, flight);
    }

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        for (Flight f : List.copyOf(flights)) {
            if (f.intercepted) {
                flights.remove(f);
                setDirty();
            } else if (now >= f.arrives()) {
                flights.remove(f);
                setDirty();
                land(level, f);
            } else {
                draw(level, f, now);
            }
        }
        landings.removeIf(l -> {
            boolean done = l.crater ? now - l.since > 40 && !Craters.busy(level) : now - l.since > HOLD;
            if (done) hold(level, l, false);
            return done;
        });
    }

    private void land(ServerLevel level, Flight f) {
        discardDrawn(level, f);
        int x = (int) Math.floor(f.to.x), z = (int) Math.floor(f.to.z);
        Landing l = new Landing(f.id, x >> 4, z >> 4, f.warhead.reachChunks(),
                level.getGameTime(), f.warhead == Warhead.GUN_TYPE || f.warhead == Warhead.IMPLOSION);
        hold(level, l, true);
        level.getChunk(l.cx, l.cz);   // the impact's own cell, loaded now
        BlockPos ground = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        lastImpact = ground;
        if (!f.warhead.strike(level, ground, f.owner)) {
            level.playSound(null, ground, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2f, 0.5f);
        }
        landings.add(l);
    }

    private static void hold(ServerLevel level, Landing l, boolean add) {
        for (int dx = -l.reach + 1; dx < l.reach; dx++) {
            for (int dz = -l.reach + 1; dz < l.reach; dz++) TICKETS.forceChunk(level, l.id, l.cx + dx, l.cz + dz, add, true);
        }
    }

    /** Keeps a {@link MissileEntity} where players near the flight can see it. */
    private static void draw(ServerLevel level, Flight f, long now) {
        if (f.drawn != null && level.getEntity(f.drawn) != null) return;
        f.drawn = null;
        Vec3 p = f.at(now);
        if (!level.isLoaded(BlockPos.containing(p.x, level.getMinBuildHeight(), p.z))) return;
        boolean seen = false;
        for (ServerPlayer pl : level.players()) {
            if (pl.position().distanceToSqr(p) < DRAW_REACH * DRAW_REACH) seen = true;
        }
        if (!seen) return;
        MissileEntity e = new MissileEntity(MissileRegistry.MISSILE.get(), level);
        e.follow(f.id);
        e.setPos(p);
        if (level.addFreshEntity(e)) f.drawn = e.getUUID();
    }

    private static void discardDrawn(ServerLevel level, Flight f) {
        if (f.drawn == null) return;
        Entity e = level.getEntity(f.drawn);
        if (e != null) e.discard();
        f.drawn = null;
    }

    private static Flights load(CompoundTag tag) {
        Flights data = new Flights();
        for (Tag t : tag.getList("flights", Tag.TAG_COMPOUND)) data.flights.add(Flight.load((CompoundTag) t));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Flight f : flights) list.add(f.save());
        tag.put("flights", list);
        return tag;
    }
}
