package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.cue.Tell;
import javax.annotation.Nullable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

/**
 * What a formed machine does (#2298). One per definition, registered in {@link FormBehaviours}. A use anywhere on the
 * machine reaches {@link #use} with the part under the crosshair, so a machine with two uses has two parts and never
 * a sneak mode. A definition with no behaviour forms and unforms but does nothing else.
 */
public interface FormedBehaviour {
    /** A player uses {@code part} holding {@code stack} (possibly empty). */
    ItemInteractionResult use(FormedMachine machine, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit);

    /** A kept chest may accept unrelated cargo by hand. A fitted inlet
     * only accepts materials the machine processes. Explicit opt-in. */
    default boolean acceptsFeed(FormedMachine machine,ItemStack stack) { return false; }
    default boolean acceptsReagent(FormedMachine machine,net.neoforged.neoforge.fluids.FluidStack stack) { return false; }

    /** Maximum independently payable passes per cycle. Single operations opt out by default. */
    default int maxPanelLanes() { return 1; }

    /** Whether the master ticks on the server for this machine. A machine that waits for hands returns false. */
    default boolean ticks() { return false; }

    /** One server tick, only when {@link #ticks()}. */
    default void serverTick(FormedMachine machine) {}

    /** Validate a complete candidate before any world cells are replaced. */
    default boolean canForm(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos controller,
                            com.cybersicilian.exile.rules.multiblock.form.FormLayout layout, boolean framed) { return true; }

    /** Release transient external resources when the master chunk unloads. */
    default void unloaded(FormedMachine machine) {}

    /** The machine was just formed (set up {@link FormedMachine#data()}). */
    default void formed(FormedMachine machine) {}

    /** The machine is about to unform: drop or hand back what it holds. */
    default void unforming(FormedMachine machine) {}

    /**
     * What {@code part} tells a player whose crosshair rests on it (cue/Tell, docs/diegetic-tells.md layer 2, #2624):
     * mostly the dial its click glance shows, read without the click. Server side, a few times a second; no side
     * effects. Null for a part that tells nothing.
     */
    @Nullable
    default Tell tell(FormedMachine machine, String part) { return null; }
}
