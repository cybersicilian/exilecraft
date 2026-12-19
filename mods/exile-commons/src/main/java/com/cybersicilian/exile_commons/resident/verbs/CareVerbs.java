package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.implant.Implants;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.vanity.dye.CarriedDye;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import com.cybersicilian.exile_core.vanity.dye.WearableDyeItem;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;

/**
 * Verbs that do one service for a fee paid to the town (2026-12-18): the Stablemaster tends your animals, the
 * Marshal drills the watch, the Chirurgeon lifts an implant, the Barber changes your look, the Dyer dyes what you
 * hold and the Clothier washes a dye out.
 */
public final class CareVerbs {
    private CareVerbs() {
    }

    private static boolean pay(Verb.Context c, long fee) {
        if (!Purse.pay(c.player(), fee)) {
            Cue.no(c.player(), c.entity(), Why.EMPTY);
            return false;
        }
        c.town().settlement.market.addTreasury(fee);
        return true;
    }

    private static long fee(Verb.Context c, long fallback) {
        return Verbs.price(c, c.spec().copper() > 0 ? c.spec().copper() : fallback);
    }

    /** {@code exile_commons:tend}: heals every hurt animal of yours within {@link #REACH}, owned or on your lead, {@code copper} a point. */
    static final class Tend implements Verb {
        static final double REACH = 12;

        private static List<Animal> hurt(Context c) {
            return c.level().getEntitiesOfClass(Animal.class, c.player().getBoundingBox().inflate(REACH),
                    a -> a.isAlive() && a.getHealth() < a.getMaxHealth() && (a.getLeashHolder() == c.player()
                            || a instanceof OwnableEntity o && c.player().getUUID().equals(o.getOwnerUUID())));
        }

        private static long cost(Context c, List<Animal> hurt) {
            double missing = hurt.stream().mapToDouble(a -> a.getMaxHealth() - a.getHealth()).sum();
            return Verbs.price(c, Math.max(1, Math.round(missing * (c.spec().copper() > 0 ? c.spec().copper() : 2))));
        }

        @Override
        public List<ItemStack> icons(Context c) {
            List<Animal> hurt = hurt(c);
            return hurt.isEmpty() ? List.of() : Purse.asCoins(cost(c, hurt));
        }

        @Override
        public Component press(Context c) {
            List<Animal> hurt = hurt(c);
            if (hurt.isEmpty()) return Component.translatable("exile_commons.verb.tend.fine");
            if (!pay(c, cost(c, hurt))) return Component.translatable("exile_commons.verb.tend.short");
            hurt.forEach(a -> a.setHealth(a.getMaxHealth()));
            Cue.done(c.level(), c.entity().blockPosition());
            return Component.translatable("exile_commons.verb.tend.done", hurt.size());
        }
    }

    /** {@code exile_commons:drill}: once a day for the town, everyone on the watch gains {@link #XP} in their duty's skill. */
    static final class Drill implements Verb {
        static final long XP = 50;

        @Override
        public List<ItemStack> icons(Context c) { return Purse.asCoins(fee(c, 200)); }

        @Override
        public Component press(Context c) {
            List<Townsperson> watch = c.town().settlement.people.stream().filter(p -> Duties.watches(p.profession)).toList();
            if (watch.isEmpty()) return Component.translatable("exile_commons.verb.drill.none");
            String key = c.tally(false);
            if (c.used(key) >= Math.max(1, c.spec().perDay())) return Component.translatable("exile_commons.verb.drill.full");
            if (!pay(c, fee(c, 200))) return Component.translatable("exile_commons.verb.drill.short");
            c.use(key);
            for (Townsperson p : watch) {
                Profession job = DailyTick.professions.get(p.profession);
                if (job != null) p.addXp(job.skill(), XP);
            }
            Cue.done(c.level(), c.entity().blockPosition());
            return Component.translatable("exile_commons.verb.drill.done", watch.size());
        }
    }

    /** {@code exile_commons:lift_implant}: takes out the implant fitted last in the first part that has one, and hands it back. */
    static final class LiftImplant implements Verb {
        private static BodyPart fitted(Context c) {
            for (BodyPart part : BodyPart.values()) if (Implants.data(c.player()).loadout().count(part) > 0) return part;
            return null;
        }

        @Override
        public List<ItemStack> icons(Context c) { return fitted(c) == null ? List.of() : Purse.asCoins(fee(c, 300)); }

        @Override
        public Component press(Context c) {
            BodyPart part = fitted(c);
            if (part == null) return Component.translatable("exile_commons.verb.lift_implant.none");
            if (!pay(c, fee(c, 300))) return Component.translatable("exile_commons.verb.lift_implant.short");
            ItemStack out = Implants.remove(c.player(), part, Implants.data(c.player()).loadout().count(part) - 1);
            Component name = out.getHoverName();
            if (!out.isEmpty() && !c.player().addItem(out)) c.player().drop(out, false);
            Cue.done(c.level(), c.entity().blockPosition());
            return Component.translatable("exile_commons.verb.lift_implant.done", name);
        }
    }

    /** {@code exile_commons:restyle}: opens your look editor here, as at a Wake Hall pod, for {@link #TICKS}. */
    static final class Restyle implements Verb {
        static final int TICKS = 20 * 60 * 5;

        @Override
        public List<ItemStack> icons(Context c) { return Purse.asCoins(fee(c, 100)); }

        @Override
        public Component press(Context c) {
            long fee = fee(c, 100);
            if (!pay(c, fee)) return Component.translatable("exile_commons.verb.restyle.short");
            if (!Characters.openLook(c.player(), TICKS)) {
                Purse.refund(c.player(), fee);
                c.town().settlement.market.addTreasury(-fee);
                return Component.translatable("exile_commons.verb.restyle.short");
            }
            return null;   // the editor takes the screen
        }
    }

    /** {@code exile_commons:dye}: puts the dye in one hand on the piece in the other ({@code exile_core:takes_dye}); the dye is used. */
    static final class Dye implements Verb {
        @Override
        public List<ItemStack> icons(Context c) { return Purse.asCoins(fee(c, 20)); }

        @Override
        public Component press(Context c) {
            ItemStack piece = c.holding(s -> s.is(CarriedDye.TAKES_DYE));
            ItemStack dye = c.holding(s -> s != piece && (Dyes.plainColour(s) != null || s.getItem() instanceof WearableDyeItem));
            if (piece.isEmpty() || dye.isEmpty()) return Component.translatable("exile_commons.verb.dye.bring");
            if (!pay(c, fee(c, 20))) return Component.translatable("exile_commons.verb.dye.short");
            CarriedDye.set(piece, dye.copyWithCount(1));
            dye.shrink(1);
            Cue.done(c.level(), c.entity().blockPosition());
            return Component.translatable("exile_commons.verb.dye.done", piece.getHoverName());
        }
    }

    /** {@code exile_commons:launder}: washes the dye out of the piece you hold. */
    static final class Launder implements Verb {
        @Override
        public List<ItemStack> icons(Context c) { return Purse.asCoins(fee(c, 10)); }

        @Override
        public Component press(Context c) {
            ItemStack piece = c.holding(s -> !CarriedDye.of(s).isEmpty());
            if (piece.isEmpty()) return Component.translatable("exile_commons.verb.launder.bring");
            if (!pay(c, fee(c, 10))) return Component.translatable("exile_commons.verb.launder.short");
            CarriedDye.set(piece, ItemStack.EMPTY);
            Cue.done(c.level(), c.entity().blockPosition());
            return Component.translatable("exile_commons.verb.launder.done", piece.getHoverName());
        }
    }
}
