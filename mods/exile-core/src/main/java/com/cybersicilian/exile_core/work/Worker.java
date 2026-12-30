package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Whoever works a station by hand (docs/station-work.md): a player, or a townsperson or automaton working it for
 * them. Stations take a worker instead of a player, so the player's clicks and a worker's actions run the same code.
 * What differs is answered here: whether what it uses is spent, where what it is handed goes, and who sees the cues.
 */
public interface Worker {
    /** Its body, standing at the station. */
    LivingEntity body();

    /** A self-operating station has no moving worker to animate. */
    default boolean unattended() { return false; }

    /** False when nothing it uses is spent (a creative player). */
    boolean spends();

    /** Its level in a skill, for pace ({@link com.cybersicilian.exile.rules.work.StationPace}). */
    int level(Skill skill);

    /** Whether it takes everything at once (a sneaking player); a townsperson takes one stack at a time. */
    boolean bulk();

    /** Hands it an item: into its inventory, else set down at its feet. */
    void receive(ItemStack stack);

    /** Shows a cue to whoever should see this worker's feedback (the player; players near a townsperson). */
    void cue(Consumer<ServerPlayer> show);

    /** The player working it themself, for what only a player gets (XP from the station's own door); empty otherwise. */
    default Optional<ServerPlayer> asPlayer() {
        return Optional.empty();
    }

    /** Uses a tool once: a tool with durability wears by one, anything else is spent. Nothing when it doesn't spend. */
    default void use(ItemStack tool) {
        if (!spends() || tool.isEmpty()) return;
        if (tool.isDamageableItem() && body().level() instanceof ServerLevel sl) tool.hurtAndBreak(1, sl, body(), item -> {});
        else tool.shrink(1);
    }

    /** A player working a station themself. */
    static Worker of(ServerPlayer player) {
        return new PlayerWorker(player);
    }

    /**
     * Anything else working a station: its {@code levels} per skill, and {@code receive} for what it is handed
     * (its hands or a crate; dropped at its feet when that returns what didn't fit). Its cues go to the players
     * within {@link MobWorker#VIEW} blocks.
     */
    static Worker mob(LivingEntity body, ToIntFunction<Skill> levels, java.util.function.UnaryOperator<ItemStack> receive) {
        return new MobWorker(body, levels, receive);
    }

    record PlayerWorker(ServerPlayer player) implements Worker {
        @Override public LivingEntity body() { return player; }
        @Override public boolean spends() { return !player.getAbilities().instabuild; }
        @Override public int level(Skill skill) { return ExileSkills.level(player, skill); }
        @Override public boolean bulk() { return player.isShiftKeyDown(); }
        @Override public void receive(ItemStack stack) {
            if (!stack.isEmpty() && !player.getInventory().add(stack)) player.drop(stack, false);
        }
        @Override public void cue(Consumer<ServerPlayer> show) { show.accept(player); }
        @Override public Optional<ServerPlayer> asPlayer() { return Optional.of(player); }
    }

    record MobWorker(LivingEntity body, ToIntFunction<Skill> levels, java.util.function.UnaryOperator<ItemStack> hands)
            implements Worker {
        /** How far a townsperson's cues are seen. */
        public static final double VIEW = 16;

        @Override public boolean spends() { return true; }
        @Override public int level(Skill skill) { return levels.applyAsInt(skill); }
        @Override public boolean bulk() { return false; }
        @Override public void receive(ItemStack stack) {
            if (stack.isEmpty()) return;
            ItemStack rest = hands.apply(stack);
            if (!rest.isEmpty()) body.spawnAtLocation(rest);
        }
        @Override public void cue(Consumer<ServerPlayer> show) {
            if (!(body.level() instanceof ServerLevel sl)) return;
            for (ServerPlayer p : sl.players()) if (p.distanceToSqr(body) <= VIEW * VIEW) show.accept(p);
        }
    }
}
