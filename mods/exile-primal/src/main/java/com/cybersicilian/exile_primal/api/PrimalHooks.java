package com.cybersicilian.exile_primal.api;

import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Where a pack plugs into Exile Primal. Primal never shows text on screen and never trains a skill itself: it tells
 * these hooks what happened, and the pack decides what that means. Every hook has a plain default, so Primal works
 * alone. Set them once, from your mod's constructor or common setup.
 */
public final class PrimalHooks {
    private PrimalHooks() {
    }

    /** A finished piece of hands-on work. */
    public record Work(ServerPlayer player, ResourceLocation process, ResourceLocation pattern, ItemStack result,
                       double effort, String skill) {
    }

    /** Called when a player finishes a piece (knapped, carved, formed, forged, quenched...). Default: nothing. */
    public interface WorkListener {
        void finished(Work work);
    }

    /** What a dial shows. */
    public enum Gauge { PROGRESS, HEAT, FUEL, WEAR }

    /**
     * How Primal tells a player something without words. The default is sounds and particles; a pack with its own
     * diegetic kit (Exile Core's cues) replaces it.
     */
    public interface Feedback {
        /** It won't: nothing changes. */
        void no(ServerPlayer player, BlockPos pos);

        /** It won't, and this is what it needs (shown as a ghost of the items). */
        void want(ServerPlayer player, BlockPos pos, List<ItemStack> what);

        /** What this is set to make, or holds (a ghost without the refusal). */
        void show(ServerPlayer player, BlockPos pos, ItemStack what);

        /** A look at how far along something is: a share from 0 to 1. */
        void glance(ServerPlayer player, BlockPos pos, Gauge gauge, double share, ItemStack holds);

        /** It worked: heard by everyone near. */
        void done(ServerLevel level, BlockPos pos);
    }

    /** The plain feedback: a knock for no, a chime for done, no ghosts or dials. */
    public static final Feedback PLAIN = new Feedback() {
        @Override
        public void no(ServerPlayer player, BlockPos pos) {
            player.serverLevel().playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.5F, 0.6F);
        }

        @Override
        public void want(ServerPlayer player, BlockPos pos, List<ItemStack> what) {
            no(player, pos);
        }

        @Override
        public void show(ServerPlayer player, BlockPos pos, ItemStack what) {
        }

        @Override
        public void glance(ServerPlayer player, BlockPos pos, Gauge gauge, double share, ItemStack holds) {
        }

        @Override
        public void done(ServerLevel level, BlockPos pos) {
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6F, 1.2F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    6, 0.25, 0.1, 0.25, 0.0);
        }
    };

    /** Whether a finished result may be handed out (a pack can refuse parts its material can't make). */
    public interface ResultFilter {
        boolean allowed(ItemStack result, String material);
    }

    /** How much burn energy an item gives a hearth (1 = one furnace tick). Default: its furnace burn time. */
    public interface FuelEnergy {
        int energy(ItemStack stack);
    }

    /** A player hurt by holding something too hot. Default: fire damage. */
    public interface Burn {
        void burn(ServerPlayer player, ItemStack hot, double temperature);
    }

    private static volatile WorkListener work = w -> {
    };
    private static volatile Feedback feedback = PLAIN;
    private static volatile ResultFilter results = (stack, material) -> true;
    private static volatile FuelEnergy fuel = stack -> stack.getBurnTime(null);
    private static volatile Burn burn = (player, hot, t) -> player.hurt(player.damageSources().hotFloor(), 1.0F);

    public static void onWork(WorkListener listener) {
        work = Objects.requireNonNull(listener);
    }

    public static void setFeedback(Feedback f) {
        feedback = Objects.requireNonNull(f);
    }

    public static void setResultFilter(ResultFilter f) {
        results = Objects.requireNonNull(f);
    }

    public static void setFuelEnergy(FuelEnergy f) {
        fuel = Objects.requireNonNull(f);
    }

    public static void setBurn(Burn b) {
        burn = Objects.requireNonNull(b);
    }

    public static WorkListener work() {
        return work;
    }

    public static Feedback feedback() {
        return feedback;
    }

    public static ResultFilter results() {
        return results;
    }

    public static FuelEnergy fuel() {
        return fuel;
    }

    public static Burn burn() {
        return burn;
    }
}
