package com.cybersicilian.exile.compat.zeta;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * One Zeta wrapper per NeoForge event, shared by every Quark handler of it (#1394). Zeta's {@code ForgeEventsRemapper}
 * gives each handler a consumer that turns the NeoForge event into a fresh Zeta wrapper (by a reflective constructor
 * call) before calling it, so a GUI layer event with about 13 Quark handlers made 13 wrappers, every layer of every
 * frame, and each living entity's tick made 4: 2.3% of the client's allocation in the 1 Dec tour.
 *
 * <p>The wrapper function comes from Zeta's per-event-class map, so all handlers of one Zeta event already share it;
 * {@link #share} puts one memo in front of each such function, remembering the last event and its wrapper. Sharing is
 * safe for the classes in {@link #STATELESS}, read from Zeta 1.1-41: each holds only the final NeoForge event it was made
 * from, and its subclasses add no fields, so a handler sees the same thing through a shared wrapper as through its own.
 * Any other wrapper is made fresh each time, as before. Recheck the list when Zeta updates.
 *
 * <p>The memo holds its last event until the next one; {@link #forget} drops them all when a level unloads, so a left
 * world is not kept alive by its last ticked entity.
 */
public final class SharedWrappers {
    private static final String CLIENT = "org.violetmoon.zetaimplforge.client.event.play.";
    private static final String PLAY = "org.violetmoon.zetaimplforge.event.play.";
    /** Per-frame and per-tick wrappers that hold only their event (Zeta 1.1-41, checked field by field). */
    static final Set<String> STATELESS = Set.of(
            CLIENT + "ForgeZRenderGuiOverlay", CLIENT + "ForgeZRenderGuiOverlay$Pre", CLIENT + "ForgeZRenderGuiOverlay$Post",
            CLIENT + "ForgeZRenderLiving", CLIENT + "ForgeZRenderLiving$PreHighest", CLIENT + "ForgeZRenderLiving$PostLowest",
            CLIENT + "ForgeZRenderPlayer", CLIENT + "ForgeZRenderPlayer$Pre", CLIENT + "ForgeZRenderPlayer$Post",
            CLIENT + "ForgeZClientTick", CLIENT + "ForgeZClientTick$Start", CLIENT + "ForgeZClientTick$End",
            CLIENT + "ForgeZRenderFrame", CLIENT + "ForgeZInputUpdate", CLIENT + "ForgeZHighlightBlock",
            CLIENT + "ForgeZScreen$Render", CLIENT + "ForgeZScreen$Render$Pre", CLIENT + "ForgeZScreen$Render$Post",
            CLIENT + "ForgeZRenderContainerScreen$Background", CLIENT + "ForgeZRenderContainerScreen$Foreground",
            PLAY + "entity.living.ForgeZLivingTick",
            PLAY + "entity.player.ForgeZPlayerTick$Pre", PLAY + "entity.player.ForgeZPlayerTick$Post",
            PLAY + "ForgeZLevelTick$Start", PLAY + "ForgeZLevelTick$End",
            PLAY + "ForgeZServerTick$Pre", PLAY + "ForgeZServerTick$Post");

    /** Guarded by itself; touched only while Zeta registers handlers and when a level unloads. */
    private static final Map<Function<Object, Object>, Memo> MEMOS = new IdentityHashMap<>();

    private SharedWrappers() {
    }

    /** Drops every remembered event when a level unloads. Call once, while the mod is constructed. */
    public static void install() {
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> forget());
    }

    /** The memo in front of one of Zeta's wrapper functions: the same memo for the same function. */
    public static Function<Object, Object> share(Function<Object, Object> make) {
        if (make == null || make instanceof Memo) return make;
        synchronized (MEMOS) {
            return MEMOS.computeIfAbsent(make, Memo::new);
        }
    }

    static void forget() {
        synchronized (MEMOS) {
            for (Memo memo : MEMOS.values()) memo.last = null;
        }
    }

    /** One event and the wrapper made from it; published whole, so a reader on another thread never mixes two. */
    private record Last(Object event, Object wrapper) {
    }

    private record Checked(Class<?> type, boolean shareable) {
    }

    private static final class Memo implements Function<Object, Object> {
        private final Function<Object, Object> make;
        private volatile Last last;
        /** The last wrapper class checked against {@link #STATELESS}, with the answer. */
        private volatile Checked checked;

        Memo(Function<Object, Object> make) {
            this.make = make;
        }

        @Override
        public Object apply(Object event) {
            Last seen = last;
            if (seen != null && seen.event() == event) return seen.wrapper();
            Object wrapper = make.apply(event);
            if (wrapper == null || event == null) return wrapper;
            Checked check = checked;
            if (check == null || check.type() != wrapper.getClass()) {
                check = new Checked(wrapper.getClass(), STATELESS.contains(wrapper.getClass().getName()));
                checked = check;
            }
            if (check.shareable()) last = new Last(event, wrapper);
            return wrapper;
        }
    }
}
