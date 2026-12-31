package io.github.stainlessstasis.manifold.factory;

import io.github.stainlessstasis.manifold.rules.FactoryLine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Lines nobody is near, run elsewhere (#2216, #1757). With a {@link Keeper} installed (Exile's economy database, say),
 * a line with no piece loaded is suspended ({@link FactoryNetwork#suspend}) and handed to the keeper under a number
 * newer than any before; when any piece loads it is taken back and resumed with the keeper's stores. Without a keeper,
 * or while the keeper can't be reached at hand-over, lines stay on Manifold's own measured clock.
 *
 * <p>A line is never run in two places, and a cut link neither loses nor duplicates an item: a handed line stays
 * suspended here until a take settles it. A hand-over whose answer never came is settled by a take at once: the keeper
 * either has the line (its stores come back) or never got it ({@link Taken#absent}, and the line resumes as it stood).
 * A take that can't reach the keeper is tried again; the line waits, suspended. The handed lines and their numbers are
 * saved with the network, so a restart suspends them again. Runs on the server thread; the keeper's callbacks must too.
 *
 * <p>A held line keeps the places it was handed with (#2638). A belt link learnt while it is away ({@link LineBelts})
 * can join it to another line or split it, so its id no longer names its pieces: it is then taken back at once, found
 * by those places, and no line that shares a place with a held one is handed until that take settles. The joined line
 * goes out whole on a later look.
 */
public final class LineHandOff {
    /** What a take found: the line's stores as the keeper left them, or that it doesn't hold the line under that number. */
    public record Taken(@Nullable FactoryLine line, boolean absent) {
        public static final Taken UNREACHABLE = new Taken(null, false);
        public static final Taken ABSENT = new Taken(null, true);
    }

    /** How a hand-over went: the keeper holds the line, surely doesn't (never reached, or refused), or can't say. */
    public enum Handed { HELD, REFUSED, UNKNOWN }

    /** Where lines go. Each call answers once, on the server thread. */
    public interface Keeper {
        /** Holds {@code line} under {@code seq}. */
        void hand(String lineId, long seq, GlobalPos at, FactoryLine line, Consumer<Handed> done);

        /** Gives the line held under {@code seq} back (its stores as they stand), or says it has none, or can't be reached. */
        void take(String lineId, long seq, Consumer<Taken> done);
    }

    private static @Nullable Keeper keeper;
    /** The save's key for the held lines' places; never a line id (those are places, "dim@x,y,z", or "lane:"). */
    private static final String PLACES = "#places";

    /** Installs the keeper (null: lines stay here). */
    public static void setKeeper(@Nullable Keeper k) {
        keeper = k;
    }

    private final Map<String, Long> held = new LinkedHashMap<>(); // line -> its hand-over's number
    private final Map<String, List<GlobalPos>> handedAt = new LinkedHashMap<>(); // line -> its places at hand-over (#2638)
    private final Set<String> pending = new HashSet<>();
    private final Set<String> unsure = new HashSet<>();
    private final Set<String> scheduled = new HashSet<>();
    private final Map<String, Long> waitUntil = new LinkedHashMap<>(); // after a refusal, no new hand-over before then
    private boolean resuspend = true;
    /** Ticks a refused line stays here before it is offered again. */
    private static final long RETRY_TICKS = 1_200;

    /** One look at every line (each step): hand the unloaded, take back the loaded. */
    void tick(FactoryNetwork n, long now, Predicate<GlobalPos> loaded) {
        Keeper k = keeper;
        if (k == null && held.isEmpty()) return;
        Map<String, List<GlobalPos>> places = n.linePlaces();
        if (resuspend) { // after a load, lines the keeper holds are suspended again, by the places they went with
            resuspend = false;
            for (String id : held.keySet()) n.suspend(id, now, handedAt.get(id));
        }
        if (k == null) return;
        Set<GlobalPos> away = new HashSet<>(); // every place of a line the keeper holds
        for (String id : new ArrayList<>(held.keySet())) {
            Long seq = held.get(id);
            List<GlobalPos> was = handedAt.getOrDefault(id, places.getOrDefault(id, List.of()));
            away.addAll(was);
            if (seq == null || pending.contains(id)) continue;
            List<GlobalPos> current = places.get(id);
            boolean regrouped = current == null || !new HashSet<>(was).equals(new HashSet<>(current)); // a belt link changed it (#2638)
            if (regrouped || unsure.contains(id) || was.stream().anyMatch(loaded)) take(k, n, id, seq);
        }
        for (var e : places.entrySet()) {
            String id = e.getKey();
            if (held.containsKey(id) || pending.contains(id) || n.isSuspended(id)) continue;
            if (e.getValue().stream().anyMatch(away::contains)) continue; // shares a piece with a held line: after its take
            boolean near = e.getValue().stream().anyMatch(loaded);
            if (!near && now >= waitUntil.getOrDefault(id, Long.MIN_VALUE)) hand(k, n, id, Math.max(now, 1), e.getValue(), now, loaded);
        }
    }

    private void hand(Keeper k, FactoryNetwork n, String id, long seq, List<GlobalPos> places, long now, Predicate<GlobalPos> loaded) {
        FactoryLine data = n.suspend(id, now);
        if (data == null) return;
        LineBelts.measure(n, id, places, data, loaded); // the belts touching it go with it (#2400)
        if (data.stages.stream().anyMatch(s -> s.craft != null)) scheduled.add(id);
        held.put(id, seq);
        handedAt.put(id, List.copyOf(places));
        pending.add(id);
        k.hand(id, seq, places.getFirst(), data, handed -> {
            pending.remove(id);
            switch (handed) {
                case HELD -> waitUntil.remove(id);
                case UNKNOWN -> unsure.add(id); // it may have landed: a take settles it
                case REFUSED -> { // it surely didn't: the line goes on here, on the measured clock
                    held.remove(id);
                    scheduled.remove(id);
                    n.resume(id, null, handedAt.remove(id));
                    LineBelts.release(id); // its belts too (#2626)
                    waitUntil.put(id, now + RETRY_TICKS);
                }
            }
            n.setDirty();
        });
    }

    private void take(Keeper k, FactoryNetwork n, String id, long seq) {
        pending.add(id);
        k.take(id, seq, taken -> {
            pending.remove(id);
            if (taken.line() == null && !taken.absent()) return; // unreachable: the line waits, suspended
            // A missing or incompatible schedule must leave the original owner suspended.
            var line = taken.line();
            if (line != null && (!id.equals(line.id)
                    || scheduled.contains(id) && line.stages.stream().noneMatch(s -> s.craft != null))) return;
            n.resume(id, line, handedAt.get(id));
            if (n.isSuspended(id)) return;
            handedAt.remove(id);
            held.remove(id);
            scheduled.remove(id);
            unsure.remove(id);
            if (taken.line() != null) LineBelts.restore(id, taken.line()); // their cargo as the keeper left it (#2400)
            else LineBelts.release(id); // the keeper never had it: its belts run on as they stood (#2626)
            n.setDirty();
        });
    }

    /** Whether the keeper holds (or may hold) the line. */
    public boolean isHeld(String lineId) {
        return held.containsKey(lineId);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        held.forEach(tag::putLong);
        CompoundTag at = new CompoundTag(); // each held line's places, as dimension and packed positions (#2638)
        handedAt.forEach((id, places) -> {
            if (places.isEmpty()) return;
            CompoundTag c = new CompoundTag();
            c.putString("dim", places.getFirst().dimension().location().toString());
            c.putLongArray("pos", places.stream().mapToLong(p -> p.pos().asLong()).toArray());
            if (scheduled.contains(id)) c.putBoolean("scheduled", true);
            at.put(id, c);
        });
        tag.put(PLACES, at);
        return tag;
    }

    void load(CompoundTag tag) {
        for (String id : tag.getAllKeys()) if (!id.equals(PLACES)) held.put(id, tag.getLong(id));
        CompoundTag at = tag.getCompound(PLACES);
        for (String id : at.getAllKeys()) {
            CompoundTag c = at.getCompound(id);
            ResourceLocation dim = ResourceLocation.tryParse(c.getString("dim"));
            if (dim == null || !held.containsKey(id)) continue;
            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, dim);
            List<GlobalPos> places = new ArrayList<>();
            for (long p : c.getLongArray("pos")) places.add(GlobalPos.of(key, BlockPos.of(p)));
            if (c.getBoolean("scheduled")) scheduled.add(id);
            handedAt.put(id, List.copyOf(places));
        }
        unsure.addAll(held.keySet()); // what happened while the server was off is the keeper's to say
    }
}
