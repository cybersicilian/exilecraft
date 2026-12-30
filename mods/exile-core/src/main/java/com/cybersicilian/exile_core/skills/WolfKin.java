package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile_core.character.Characters;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** A wolf can remember several hunters. Following is temporary and never tames the wolf. */
final class WolfKin {
    private static final String KILL = "pack_kill", GUIDE = "wolf_guide", FOLLOW = "wolf_follow", REST = "wolf_rest";
    private WolfKin() {}

    static boolean sharing(ServerPlayer p) {
        return ExileSkills.has(p, "werewolf.share_the_kill")
                && com.cybersicilian.exile_core.forms.Forms.has(p, com.cybersicilian.exile_core.forms.Werewolf.FORM);
    }

    static void share(ItemEntity drop, ServerPlayer p) {
        if (!drop.getItem().is(ItemTags.WOLF_FOOD)) return;
        var food = drop.getItem().copy();
        mark(food, KILL, Characters.id(p).toString());
        drop.setItem(food);
        state(drop).putString("lure", "wolves");
        state(drop).putUUID("host", p.getUUID());
    }

    static boolean ownKill(ServerPlayer p, ItemStack food) {
        return food.is(ItemTags.WOLF_FOOD) && read(food, KILL).equals(Characters.id(p).toString());
    }

    static void remember(Wolf w, UUID hunter) {
        state(w).putBoolean("hunter_" + hunter, true);
        if (w.getTarget() != null && w.getTarget().getUUID().equals(hunter)) w.setTarget(null);
        if (hunter.equals(w.getPersistentAngerTarget())) w.stopBeingAngry();
    }

    static boolean knows(Wolf w, ServerPlayer p) {
        return state(w).getBoolean("hunter_" + p.getUUID()) || ExileSkills.has(p, WildPerks.WOLF_KIN);
    }

    static void tick(ServerLevel level, Wolf w) {
        if (w.getTarget() instanceof ServerPlayer p && knows(w, p)) {
            w.setTarget(null);
            w.stopBeingAngry();
        }
        if (w.getTarget() != null || w.isLeashed() || w.isPassenger() || Servants.isServant(w)) return;
        var data = state(w);
        if (!active(w, FOLLOW)) {
            if (active(w, REST)) return;
            ServerPlayer guide = null;
            double nearest = 100;
            for (ServerPlayer p : level.players()) {
                double d = w.distanceToSqr(p);
                if (d > nearest || p.isSpectator() || !p.isAlive() || !ExileSkills.has(p, WildPerks.WOLF_KIN)
                        || !w.hasLineOfSight(p)) continue;
                guide = p;
                nearest = d;
            }
            if (guide == null) return;
            data.putUUID(GUIDE, guide.getUUID());
            start(w, FOLLOW, 600);
            start(w, REST, 2400);
        }
        if (data.hasUUID(GUIDE) && level.getPlayerByUUID(data.getUUID(GUIDE)) instanceof ServerPlayer p
                && p.isAlive() && !p.isSpectator() && ExileSkills.has(p, WildPerks.WOLF_KIN)
                && w.distanceToSqr(p) > 9 && w.distanceToSqr(p) < 1024)
            w.getNavigation().moveTo(p, 1.15);
    }
}
