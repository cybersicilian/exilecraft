package com.cybersicilian.exile_core.trial;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Bosses an operator can call by command ({@code /exile boss <id>}, {@link BossCallCommand}): each mod registers its
 * own, with what its summon asks of the sky. The command makes the sky right (night, a thunderstorm), holds it so for
 * the fight, and calls the boss the way its summon item does, on the spot. Mod-neutral: Exile Core knows no boss.
 */
public final class BossCalls {
    private BossCalls() {}

    /** What a boss's summon asks of the place. The command brings the sky ones and checks the rest. */
    public enum Need {
        /** Night over the caller (its own sun under a local sky). Brought, and held while the boss lives. */
        NIGHT,
        /** A thunderstorm over the arena. Brought, and held while the boss lives. */
        THUNDER,
        /** Nothing over the caller's head. Checked only: a roof is the caller's to leave. */
        OPEN_SKY
    }

    /**
     * Calls the boss for {@code player}, who stands where the summon would be used; the sky is already right. Returns
     * the boss, or a plain reason it could not be called (no gel pool near, no keep).
     */
    @FunctionalInterface
    public interface Caller {
        Called call(ServerLevel level, ServerPlayer player);
    }

    /** A boss called, or why not. */
    public record Called(@Nullable LivingEntity boss, String why) {
        public static Called of(LivingEntity boss) {
            return new Called(boss, "");
        }

        public static Called no(String why) {
            return new Called(null, why);
        }
    }

    /**
     * One callable boss. {@code id} is the command's word ({@code gale_orrery}); {@code name} the plain name for chat;
     * {@code dimension} where its summon works, or null for anywhere; {@code icon} what the trial screen's Bosses tab
     * shows on its row (its spawn egg, say; empty for none, #2706).
     */
    public record Call(String id, String name, Set<Need> needs, @Nullable ResourceKey<Level> dimension, Caller caller,
                       Supplier<ItemStack> icon) {
        public Call {
            needs = needs.isEmpty() ? EnumSet.noneOf(Need.class) : EnumSet.copyOf(needs);
        }

        /** A call with no icon of its own. */
        public Call(String id, String name, Set<Need> needs, @Nullable ResourceKey<Level> dimension, Caller caller) {
            this(id, name, needs, dimension, caller, () -> ItemStack.EMPTY);
        }

        public boolean needs(Need need) {
            return needs.contains(need);
        }
    }

    private static final Map<String, Call> CALLS = Collections.synchronizedMap(new LinkedHashMap<>());

    /** Adds (or replaces) a boss's call; mods register theirs at load. */
    public static void register(Call call) {
        CALLS.put(call.id(), call);
    }

    public static @Nullable Call get(String id) {
        return CALLS.get(id);
    }

    /** Every call, in the order registered (the ladder's, by convention). */
    public static Collection<Call> all() {
        synchronized (CALLS) {
            return java.util.List.copyOf(CALLS.values());
        }
    }
}
