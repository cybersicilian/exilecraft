package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile.rules.implant.Appendages;
import com.cybersicilian.exile.rules.implant.LimbState.Kind;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.TraitExchange;
import com.cybersicilian.exile_core.implant.Implants;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The operation owns eligibility and outcome. The lab supplies one payment callback per signed quote. */
sealed interface MeatTreatment {
    String id();
    String title();
    String terms();
    String findings();
    String plate();
    default String chartText() { return findings(); }
    default String heading() { return title(); }
    default String outcome() { return findings() + "\n\nMeatboy — “" + quip() + "”"; }
    String quip();
    Item icon();
    long cost(long seed, boolean lens);
    boolean perform(ServerPlayer p, BooleanSupplier charge);

    record Cure(TraitExchange.Removal flaw) implements MeatTreatment {
        private boolean sight() { return flaw.id().equals("achromatopsia"); }
        public String id() { return flaw.id(); }
        public String title() { return sight() ? "Restore Color Sight" : "Remove " + flaw.name(); }
        public String terms() { return title() + (flaw.background() ? " from your background." : "."); }
        public String findings() {
            return sight() ? "Your color sight has returned." : "Removed " + flaw.name() + ". Its effects no longer apply.";
        }
        public String plate() { return sight() ? "EYE" : "HEART"; }
        public String quip() { return "First steps already. I will need a taller jar."; }
        public Item icon() { return Items.SHEARS; }
        public long cost(long seed, boolean lens) { return BoulBargains.fee(id(),seed,lens); }
        public boolean perform(ServerPlayer p, BooleanSupplier charge) { return TraitExchange.remove(p,flaw,charge); }
    }

    record Addition(Appendages.Change change) implements MeatTreatment {
        private Appendages.Organ specimen() { return change.after()!=null ? change.after() : change.before(); }
        public String id() { return "extra/"+change.site().name()+"/"+(change.after()==null ? "remove" : change.after().name()); }
        public String title() { return (change.after()==null ? "Remove " : "Fit ")+specimen().label; }
        public String heading() { return change.after()==null ? title() : specimen().label; }
        public String plate() { return specimen().name(); }
        public String chartText() { return change.before()==null ? change.after().effect : findings(); }
        public String terms() { return findings()+" This changes only the added part. Meatboy keeps any part removed."; }
        public String findings() {
            String previous=change.before()==null ? "" : "Removed "+change.before().label+". Its effect has ended. ";
            return previous + (change.after()==null ? "Your original anatomy is intact."
                    : "Fitted "+change.after().label+". "+change.after().effect);
        }
        public String quip() { return change.after()==null ? "Would you like to wave goodbye? It already has." : specimen().quip; }
        public Item icon() {
            if (change.after()==null) return Items.SHEARS;
            return switch (change.site()) {
                case BROW -> Items.ENDER_EYE;
                case BACK -> Items.FEATHER;
                case SPINE -> Items.RABBIT_FOOT;
            };
        }
        public long cost(long seed, boolean lens) {
            return BoulBargains.beads(change.after()==null ? 4200 : specimen().price,seed,id().hashCode(),lens);
        }
        public boolean perform(ServerPlayer p,BooleanSupplier charge) { return Implants.operate(p,change,charge); }
    }

    record Surgery(LimbState.Change change, SpecimenShelf.Jar jar, boolean own) implements MeatTreatment {
        Surgery(LimbState.Change change) { this(change,null,false); }
        private boolean consigned() {
            return change.after()==Kind.MISSING && !change.before().powered();
        }
        private boolean arm() { return change.part().isArm(); }
        public String id() { return change.part().id()+"/"+change.after().name().toLowerCase(Locale.ROOT)
                + (change.after().graft() ? "/"+change.next().name() : "") + (jar==null ? "" : "/"+jar.id()); }
        static String side(BodyPart part) {
            return (part.side == BodyPart.Side.LEFT ? "Left " : "Right ") + (part.isArm() ? "Arm" : "Leg");
        }
        static String name(BodyPart part, Kind kind) {
            return kind.label(part);
        }
        String action() {
            if (jar!=null) return own ? "Buy Back Your Own" : "Buy " + change.next().describe(name(change.part(),change.after()));
            return switch (change.after()) {
                case FLESH -> "Graft Flesh";
                case MISSING -> change.before().powered() ? "Remove Prosthesis" : "Amputate";
                case KRAKENI, CARCINI, RANARI, MERROW -> "Graft " + change.next().describe(name(change.part(),change.after()));
                default -> "Fit " + name(change.part(),change.after());
            };
        }
        public String title() { return side(change.part()) + " · " + action(); }
        public Item icon() {
            if (jar!=null) return Items.GLASS_BOTTLE;
            return switch (change.after()) {
                case KRAKENI -> Items.GLOW_INK_SAC;
                case CARCINI -> Items.TURTLE_SCUTE;
                case RANARI -> Items.LILY_PAD;
                case MERROW -> Items.PRISMARINE_SHARD;
                case MISSING -> Items.IRON_AXE;
                case FLESH -> Items.RABBIT_FOOT;
                case PRECISION -> arm() ? Items.CLOCK : Items.SLIME_BALL;
                case POWER -> Items.PISTON;
            };
        }
        String effect() {
            String base = switch (change.after()) {
                case MISSING -> (arm() ? "Attack speed −25%, mining speed −30%." : "Movement speed −30%.")
                        + " Stays missing until grafted or replaced.";
                case FLESH -> change.next()==LimbState.Trait.PLAIN ? "Normal function restored. Existing injuries remain." : "Living donor tissue. Existing injuries remain.";
                case KRAKENI -> "Punch barehanded to reel in a monster every 6s. Block reach +1.5, attack speed −10%.";
                case CARCINI -> "Punch barehanded to interrupt a monster using an item every 5s. +2 armor, +0.5 knockback, −15% mining speed.";
                case RANARI -> "Bounce unharmed off a 3+ block fall every 5s. Crouch to skip. +20% jump strength, +1 safe fall block.";
                case MERROW -> "Crouch underwater when low on air to refill and kick upward every 20s. +0.4 water movement efficiency, −8% movement speed.";
                case POWER -> arm() ? "+2 attack damage." : "+15% movement speed.";
                case PRECISION -> arm() ? "+12% attack speed, +30% mining speed." : "+4 blocks of safe fall distance.";
            };
            if (change.next()!=LimbState.Trait.PLAIN) base += " " + change.next().effect + ".";
            return base + (change.after().powered() || change.after().graft() || change.next()!=LimbState.Trait.PLAIN ? " Injury reduces bonuses." : "");
        }
        private String result() {
            String lot = jar==null ? "" : "Jar " + jar.number() + (own ? " (your own). " : " (secondhand). ");
            return lot + side(change.part()) + " · " + change.prior().describe(name(change.part(),change.before())) + " → "
                    + change.next().describe(name(change.part(),change.after())) + ". " + effect();
        }
        public String terms() { return result() + (consigned() ? " Meatboy will put it up for sale to anyone." :
                change.before()==Kind.MISSING ? "" : " Any removed part stays in the lab."); }
        public String findings() { return result() + (consigned() ? " Now for sale in Secondhand Limbs." : ""); }
        public String heading() {
            return change.after().graft() ? change.next().describe(name(change.part(),change.after())) : title();
        }
        public String plate() {
            return change.after().graft() ? change.after().name() : change.after().powered() ? "GEAR" : arm() ? "ARM" : "LEG";
        }
        public String quip() {
            if (own) return "It picked you out of a crowd. I’ve waived the introduction fee.";
            if (jar!=null) return "One previous owner. Only used on one side.";
            return switch (change.after()) {
                case FLESH -> arm() ? "It has your fingerprints. I watched them put them on." : "Wiggle the toes. Excellent. All the right ones.";
                case KRAKENI -> "The little cups kiss back. Try to be polite.";
                case CARCINI -> "Wonderful for opening bottles. Do take the bottle out of your mouth first.";
                case RANARI -> "The other leg will catch up. They always do.";
                case MERROW -> "It came in a pair. The other one went back to sea.";
                case MISSING -> !consigned() ? "I’ll keep the screws in case you miss it."
                        : arm() ? "It waved goodbye. I’ve put it in the window." : "I’ll walk it twice a day until it sells.";
                case POWER -> arm() ? "Try a handshake. Perhaps with someone you owe money." : "The knee whistles when it’s happy.";
                case PRECISION -> arm() ? "It keeps excellent time. Do not wind the thumb." : "The spring remembers every landing. I do not ask.";
            };
        }
        public long cost(long seed, boolean lens) {
            long base = jar!=null ? (change.after().graft() ? 11200 : 6200) : switch (change.after()) {
                case KRAKENI -> 22100;
                case CARCINI -> 20300;
                case RANARI -> 18800;
                case MERROW -> 16400;
                case MISSING -> 3500;
                case FLESH -> 12500;
                case POWER -> 24000;
                case PRECISION -> 28000;
            };
            return BoulBargains.beads(base,seed,id().hashCode(),lens);
        }
        public boolean perform(ServerPlayer p, BooleanSupplier charge) {
            var species = Characters.species(p);
            return EmporiumData.get(p.server).specimens.exchange(Characters.id(p),species==null ? "" : species.id(),
                    change,jar,() -> Implants.operate(p,change,charge));
        }
    }
}
