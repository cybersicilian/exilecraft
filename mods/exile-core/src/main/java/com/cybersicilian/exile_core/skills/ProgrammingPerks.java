package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.compat.computercraft.TurtleDrive;
import com.cybersicilian.exile_core.compat.computercraft.TurtleLinks;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

/** Commands for the other five nodes live in CraftOS, where the player already has the file and keyboard. */
final class ProgrammingPerks {
    private ProgrammingPerks() {}

    static void actions() {
        PerkAction.add("programming.turtle_recall", "one compass and a turtle you placed and started",
                "Bind the compass to your turtle. Use it on a clear landing face to call that turtle with its cargo. Crouch to unlink.",
                c -> recall(c, false), c -> recall(c, true));
        PerkAction.add("programming.remote_hands", "a powered-down turtle you placed",
                "Drive from its camera for a minute once a day. Use movement keys to drive and turn, jump and crouch for height, Esc to leave.",
                c -> pilot(c, false), c -> pilot(c, true));
    }

    private static boolean recall(PerkAction c, boolean apply) {
        if (!c.h.is(Items.COMPASS) || !ModList.get().isLoaded("computercraft")
                || (!c.crouched && !c.edit())) return false;
        boolean linked = TurtleLinks.bound(c.h);
        var at = linked ? c.b.relative(c.face) : c.b;
        if (!TurtleLinks.available(c.p, c.h, at, c.crouched, apply)) return false;
        if (apply) c.p.displayClientMessage(Component.translatable("exile_core.programming."
                + (c.crouched ? "unlink" : linked ? "home" : "linked")), true);
        return true;
    }

    private static boolean pilot(PerkAction c, boolean apply) {
        return c.edit() && ModList.get().isLoaded("computercraft") && TurtleDrive.take(c.p, c.b, c.data, apply);
    }
}
