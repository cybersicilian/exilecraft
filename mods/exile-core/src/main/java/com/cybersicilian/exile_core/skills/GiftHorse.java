package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/** An offer grants no control. Both characters, the party, the animal and its lead must still match at acceptance. */
final class GiftHorse {
    static final String ACCEPT = "gift.accept_pet";
    private record Offer(UUID from, UUID to, long until, java.lang.ref.WeakReference<ServerPlayer> giver,
                         java.lang.ref.WeakReference<ServerPlayer> recipient) {}
    private static final Map<Mob,Offer> offers = new WeakHashMap<>();
    private GiftHorse() {}

    static void init() {
        PerkAction.add("gift_giving.gift_horse", "a party member and one tamed animal on a lead",
                "Offer your leashed animal. Your friend accepts at the animal. Crouch to withdraw.",
                c -> c.ally() && led(c.p) != null, c -> offer(c.p,(ServerPlayer)c.target,c.crouched));
    }

    private static boolean mine(ServerPlayer p, Mob mob) {
        if (mob == null || !mob.isAlive() || mob.isVehicle() || mob.isPassenger()
                || mob.getLeashHolder() != p || p.distanceToSqr(mob) > 64 || p.level() != mob.level()) return false;
        if (mob instanceof TamableAnimal pet) return pet.isTame() && p.getUUID().equals(pet.getOwnerUUID());
        return mob instanceof AbstractHorse horse && horse.isTamed() && p.getUUID().equals(horse.getOwnerUUID());
    }

    private static Mob led(ServerPlayer p) {
        var animals = p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(8),m -> mine(p,m));
        return animals.size() == 1 ? animals.getFirst() : null;
    }

    private static boolean ready(ServerPlayer from, ServerPlayer to) {
        return from != null && from != to && from.isAlive() && !from.isSpectator() && to.isAlive() && !to.isSpectator()
                && from.level() == to.level() && from.distanceToSqr(to) <= 64 && Fellows.sameParty(from,to)
                && ExileSkills.has(from,OddJobsWaveSevenPerks.GIFT_HORSE);
    }

    static boolean offer(ServerPlayer from, ServerPlayer to, boolean withdraw) {
        var pet = led(from);
        if (pet == null || !ready(from,to)) return false;
        if (withdraw) {
            Offer prior = offers.get(pet);
            if (prior == null || !Characters.is(from,prior.from()) || !Characters.is(to,prior.to())) return false;
            offers.remove(pet);
            to.displayClientMessage(Component.translatable("exile_core.gift.horse_withdrawn"),true);
        } else {
            offers.put(pet,new Offer(Characters.id(from),Characters.id(to),from.level().getGameTime()+600,
                    new java.lang.ref.WeakReference<>(from),new java.lang.ref.WeakReference<>(to)));
            to.displayClientMessage(Component.translatable("exile_core.gift.horse",Characters.name(from),pet.getDisplayName()),false);
        }
        Cue.done(from.serverLevel(),pet.blockPosition());
        return true;
    }

    private static ServerPlayer offered(ServerPlayer to, Mob animal) {
        var o = animal == null ? null : offers.get(animal);
        if (o == null || o.recipient().get() != to || !Characters.is(to,o.to()) || to.level().getGameTime() >= o.until()
                || to.distanceToSqr(animal) > 25 || !to.hasLineOfSight(animal)) return null;
        var owner = Characters.awake(to.server,o.from());
        return o.giver().get() == owner && ready(owner,to) && mine(owner,animal) ? owner : null;
    }

    static void options(PerkAction c, List<String> rows, Set<String> ids) {
        if (offered(c.p,c.mob) == null || !ids.add(ACCEPT)) return;
        rows.add(ACCEPT+"\n"+Component.translatable("exile_core.gift.pet_accept").getString()+"\n"
                +c.mob.getDisplayName().getString().replace('\n',' ')+"\nAlt + Use · "
                +Component.translatable("exile_core.gift.pet_take").getString());
    }

    static boolean accept(ServerPlayer to, Mob animal) {
        if (offered(to,animal) == null) return false;
        offers.remove(animal);
        if (animal instanceof TamableAnimal pet) pet.setOwnerUUID(to.getUUID());
        else ((AbstractHorse)animal).setOwnerUUID(to.getUUID());
        animal.setLeashedTo(to,true);
        Cue.done(to.serverLevel(),animal.blockPosition());
        return true;
    }
}
