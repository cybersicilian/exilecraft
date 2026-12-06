package com.cybersicilian.exile_core.multiblock.form;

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

    /** Whether the master ticks on the server for this machine. A machine that waits for hands returns false. */
    default boolean ticks() { return false; }

    /** One server tick, only when {@link #ticks()}. */
    default void serverTick(FormedMachine machine) {}

    /** The machine was just formed (set up {@link FormedMachine#data()}). */
    default void formed(FormedMachine machine) {}

    /** The machine is about to unform: drop or hand back what it holds. */
    default void unforming(FormedMachine machine) {}
}
