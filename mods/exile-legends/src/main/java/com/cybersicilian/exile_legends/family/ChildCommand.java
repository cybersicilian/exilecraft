package com.cybersicilian.exile_legends.family;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.order.Order;
import com.cybersicilian.exile_command.order.OrderGoal;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * {@link ChildFollow}'s view of Exile Command (#3357): a grown child's follow and stay are the Command Post's own
 * standing orders (MOVE and HOLD, stamped with the parent as the commander who gave them). Called only once
 * {@link #loaded} says Command is there.
 */
final class ChildCommand {
    private ChildCommand() {}

    static boolean loaded() {
        return ModList.get().isLoaded("exile_command");
    }

    /** Walk to {@code to}, then hold there: one beat of following. */
    static void walkTo(PathfinderMob child, BlockPos to, UUID parent) {
        OrderGoal.attach(child);
        child.setData(CommandRegistries.ORDER, Order.move(to).by(parent));
    }

    /** Stay: hold where they stand. */
    static void hold(PathfinderMob child, UUID parent) {
        OrderGoal.attach(child);
        child.setData(CommandRegistries.ORDER, Order.hold(child.blockPosition()).by(parent));
    }

    /** Back to their own life: the standing order goes; their trade and station stay. */
    static void free(PathfinderMob child) {
        child.removeData(CommandRegistries.ORDER);
    }

    /**
     * Whether the child's standing order is still the parent's: false once a commander at a post ordered them
     * elsewhere or released them, which ends the following.
     */
    static boolean stillTheirs(PathfinderMob child, UUID parent) {
        return child.hasData(CommandRegistries.ORDER) && child.getData(CommandRegistries.ORDER).by().filter(parent::equals).isPresent();
    }
}
