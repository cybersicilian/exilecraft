package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.command.GuardPosts;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CommonsPosts;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * A town's guard posts (#1923; docs/plans/command-post-rts.md §3, "watch"): set, beaten and taken up from the post's
 * view, saved in the {@link AlarmBook} with the town. Every {@link #ASSIGN_EVERY} ticks each town with posts looks over
 * its guards and works out who stands which post (exile-rules {@link GuardPosts}): a guard keeps its post, a fallen
 * guard's post goes to the nearest free one, and while a wave is coming the posts facing it fill first. The count goes to
 * the town's books (Exile Commons), so each post drafts a guard at the next day's watch and each manned post makes the
 * town feel safer.
 */
public final class Posts {
    /** How often each town's posts are filled. */
    static final int ASSIGN_EVERY = 100;
    /** Guards this far beyond the posts' spread are still looked for (a guard who chased a foe off the wall). */
    private static final int REACH = 48;

    private Posts() {
    }

    public static GuardPosts.Spot spot(BlockPos p) {
        return new GuardPosts.Spot(p.getX(), p.getY(), p.getZ());
    }

    public static BlockPos pos(GuardPosts.Spot s) {
        return new BlockPos(s.x(), s.y(), s.z());
    }

    public static List<GuardPosts.Post> of(ServerLevel level, UUID town) {
        return AlarmBook.get(level).find(town).map(AlarmBook.Entry::posts).orElse(List.of());
    }

    /** Sets a post at {@code at}; false when the town has {@link GuardPosts#MAX_POSTS} or one already stands there. */
    public static boolean add(ServerLevel level, UUID town, BlockPos at) {
        AlarmBook book = AlarmBook.get(level);
        AlarmBook.Entry e = book.entry(town);
        if (e.posts.size() >= GuardPosts.MAX_POSTS || GuardPosts.pick(e.posts, spot(at)) >= 0) return false;
        e.posts.add(new GuardPosts.Post(spot(at)));
        return changed(level, book, town);
    }

    /** Takes post {@code index} up; its guard goes back to the town's usual beat. */
    public static boolean remove(ServerLevel level, UUID town, int index) {
        AlarmBook book = AlarmBook.get(level);
        AlarmBook.Entry e = book.entry(town);
        if (index < 0 || index >= e.posts.size()) return false;
        e.posts.remove(index);
        e.held = GuardPosts.without(e.held, index);
        return changed(level, book, town);
    }

    /** Adds {@code to} to the end of post {@code index}'s beat; false when the beat is full. */
    public static boolean extend(ServerLevel level, UUID town, int index, BlockPos to) {
        AlarmBook book = AlarmBook.get(level);
        AlarmBook.Entry e = book.entry(town);
        if (index < 0 || index >= e.posts.size()) return false;
        GuardPosts.Post was = e.posts.get(index), now = was.extend(spot(to));
        if (now == was) return false;
        e.posts.set(index, now);
        return changed(level, book, town);
    }

    /** Clears post {@code index}'s beat: its guard stands at the post. */
    public static boolean standStill(ServerLevel level, UUID town, int index) {
        AlarmBook book = AlarmBook.get(level);
        AlarmBook.Entry e = book.entry(town);
        if (index < 0 || index >= e.posts.size() || e.posts.get(index).beat().isEmpty()) return false;
        e.posts.set(index, new GuardPosts.Post(e.posts.get(index).at()));
        return changed(level, book, town);
    }

    private static boolean changed(ServerLevel level, AlarmBook book, UUID town) {
        book.setDirty();
        AlarmBook.Entry e = book.entry(town);
        e.postSpread = null;
        assign(level, town, e);
        Readout.changed(level, town);
        return true;
    }

    /** The post {@code guard} stands, if its town gave it one. */
    public static Optional<GuardPosts.Post> postOf(ServerLevel level, PathfinderMob guard) {
        Optional<AlarmBook.Entry> e = AlarmBook.get(level).find(Alarms.town(level, guard));
        if (e.isEmpty() || e.get().posts.isEmpty()) return Optional.empty();
        UUID id = guard.getUUID();
        for (Map.Entry<Integer, UUID> h : e.get().held.entrySet()) {
            if (h.getValue().equals(id) && h.getKey() < e.get().posts.size()) return Optional.of(e.get().posts.get(h.getKey()));
        }
        return Optional.empty();
    }

    /** Every {@link #ASSIGN_EVERY} ticks: each town with posts fills them from the guards it can see. */
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % ASSIGN_EVERY != 0) return;
        AlarmBook book = AlarmBook.get(level);
        for (Map.Entry<UUID, AlarmBook.Entry> en : List.copyOf(book.towns().entrySet())) {
            if (!en.getValue().posts.isEmpty()) assign(level, en.getKey(), en.getValue());
        }
    }

    /** Works out who stands which of the town's posts, and tells the town's books. */
    static void assign(ServerLevel level, UUID town, AlarmBook.Entry e) {
        Map<UUID, GuardPosts.Spot> guards = new HashMap<>();
        if (!e.posts.isEmpty()) {
            for (PathfinderMob m : level.getEntitiesOfClass(PathfinderMob.class, spread(e),
                    m -> m.isAlive() && Roles.role(m) == RoleKind.GUARD && !m.hasData(CommandRegistries.ORDER)
                            && Alarms.town(level, m).equals(town))) {
                guards.put(m.getUUID(), spot(m.blockPosition()));
            }
        }
        double strike = e.state == Alarm.State.PEACE ? Double.NaN : Readout.strike(town);
        BlockPos c = Alarms.center(level, town).orElse(pos(e.posts.isEmpty() ? new GuardPosts.Spot(0, 0, 0) : e.posts.get(0).at()));
        e.held = Map.copyOf(GuardPosts.assign(e.posts, guards, e.held, GuardPosts.order(e.posts, c.getX() + 0.5, c.getZ() + 0.5, strike)));
        if (ModList.get().isLoaded("exile_commons")) {
            CommonsPosts.watch(level, town, e.posts.size(), e.posts.size() - GuardPosts.unmanned(e.posts.size(), e.held));
        }
    }

    /** The box round every post and beat, {@link #REACH} wider. */
    static AABB spread(AlarmBook.Entry entry) {
        if (entry.postSpread != null) return entry.postSpread;
        List<BlockPos> all = new ArrayList<>();
        for (GuardPosts.Post p : entry.posts) for (GuardPosts.Spot s : p.walk()) all.add(pos(s));
        AABB box = new AABB(all.get(0));
        for (BlockPos p : all) box = box.minmax(new AABB(p));
        entry.postSpread = box.inflate(REACH, 16, REACH);
        return entry.postSpread;
    }
}
