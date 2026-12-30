package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Werewolf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** A bite is a request. Only the recipient can spend it, from their own picker. */
final class Moonsworn {
    static final String ACCEPT = WerewolfHunt.MOONSWORN + ".accept.";
    private static final Map<UUID, Invite> invitations = new HashMap<>();
    private Moonsworn() {}

    record Invite(UUID sender, UUID wolf, UUID friend, String choice, long until) {
        boolean matches(UUID account, UUID from, UUID to, String id, long now) {
            return now < until && choice.equals(id) && sender.equals(account)
                    && wolf.equals(from) && friend.equals(to);
        }
    }

    static void forget(UUID account) {
        invitations.remove(account);
        if (!invitations.isEmpty()) invitations.values().removeIf(i -> i.sender.equals(account));
    }

    private static boolean awake(ServerPlayer p) {
        return NicheActs.real(p) && p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isSleeping();
    }

    static boolean eligible(ServerPlayer wolf, ServerPlayer friend) {
        return wolf != friend && awake(wolf) && awake(friend) && wolf.level() == friend.level()
                && wolf.distanceToSqr(friend) <= 9 && wolf.getMainHandItem().isEmpty()
                && ExileSkills.has(wolf, WerewolfHunt.MOONSWORN) && Fellows.sameParty(wolf, friend)
                && Werewolf.beast(wolf) && wolf.hasLineOfSight(friend) && friend.hasLineOfSight(wolf)
                && !Forms.has(friend, Werewolf.FORM);
    }

    static boolean offer(ServerPlayer wolf, ServerPlayer friend) {
        if (!eligible(wolf, friend)) return false;
        long now = wolf.level().getGameTime();
        var invitation = new Invite(wolf.getUUID(), Characters.id(wolf), Characters.id(friend),
                ACCEPT + UUID.randomUUID(), now + 200);
        invitations.put(friend.getUUID(), invitation);
        friend.displayClientMessage(Component.literal(Characters.name(wolf)
                + " offers the werewolf curse. To accept, face them and crouch with an empty hand, then press Alt + Use within ten seconds."), false);
        wolf.displayClientMessage(Component.literal("Moonsworn · Waiting for " + Characters.name(friend)), true);
        return true;
    }

    private static boolean valid(PerkAction c, Invite invitation, String choice) {
        return invitation != null && c.crouched && c.h.isEmpty() && c.target instanceof ServerPlayer wolf
                && invitation.matches(wolf.getUUID(), Characters.id(wolf), Characters.id(c.p), choice, c.now)
                && eligible(wolf, c.p);
    }

    static void options(PerkAction c, List<String> rows, Set<String> ids) {
        var invitation = invitations.get(c.p.getUUID());
        if (invitation == null || !valid(c, invitation, invitation.choice) || !ids.add(invitation.choice)) return;
        rows.add(invitation.choice + "\nAccept Werewolf Curse\n" + Characters.name((ServerPlayer)c.target).replace('\n',' ')
                + "\nAccept their bite and become a werewolf. Close to leave the offer unanswered.");
    }

    static boolean accept(PerkAction c, String choice) {
        var invitation = invitations.get(c.p.getUUID());
        if (!valid(c, invitation, choice) || !invitations.remove(c.p.getUUID(), invitation)) return false;
        if (!Forms.afflict(c.p, Werewolf.FORM)) return false;
        c.l.playSound(null, c.p.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, 1F, .9F);
        return true;
    }

    static void tick(ServerPlayer friend) {
        if (invitations.isEmpty()) return;
        var invite = invitations.get(friend.getUUID());
        if (invite == null) return;
        var wolf = friend.server.getPlayerList().getPlayer(invite.sender);
        if (wolf == null || !invite.matches(wolf.getUUID(), Characters.id(wolf), Characters.id(friend),
                invite.choice, friend.level().getGameTime()) || !eligible(wolf, friend))
            invitations.remove(friend.getUUID());
    }
}
