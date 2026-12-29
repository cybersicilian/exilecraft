package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile.rules.implant.LimbState.Kind;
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
    String outcome();
    String quip();
    Item icon();
    long cost(long seed, boolean lens);
    boolean perform(ServerPlayer p, BooleanSupplier charge);

    record Cure(TraitExchange.Removal flaw) implements MeatTreatment {
        private boolean sight() { return flaw.id().equals("achromatopsia"); }
        public String id() { return flaw.id(); }
        public String title() { return sight() ? "Restore Color Sight" : "Remove " + flaw.name(); }
        public String terms() { return title() + (flaw.background() ? " from your background." : "."); }
        public String outcome() {
            return (sight() ? "Your color sight has returned." : "Removed " + flaw.name() + ". Its effects no longer apply.")
                    + "\n\nMeatboy — “First steps already. I will need a taller jar.”";
        }
        public String quip() { return "Take a deep breath. Keep it. I have plenty."; }
        public Item icon() { return Items.SHEARS; }
        public long cost(long seed, boolean lens) { return BoulBargains.fee(id(),seed,lens); }
        public boolean perform(ServerPlayer p, BooleanSupplier charge) { return TraitExchange.remove(p,flaw,charge); }
    }

    record Surgery(LimbState.Change change) implements MeatTreatment {
        private boolean arm() { return change.part().isArm(); }
        public String id() { return change.part().id()+"/"+change.after().name().toLowerCase(Locale.ROOT); }
        static String side(BodyPart part) {
            return (part.side == BodyPart.Side.LEFT ? "Left " : "Right ") + (part.isArm() ? "Arm" : "Leg");
        }
        static String name(BodyPart part, Kind kind) {
            return switch (kind) {
                case POWER -> part.isArm() ? "Piston Arm" : "Piston Leg";
                case PRECISION -> part.isArm() ? "Clockwork Hand" : "Shock Absorber";
                case FLESH -> "Flesh";
                case MISSING -> "Missing";
            };
        }
        String action() {
            return switch (change.after()) {
                case FLESH -> "Graft Flesh";
                case MISSING -> change.before().powered() ? "Remove Prosthesis" : "Amputate";
                default -> "Fit " + name(change.part(),change.after());
            };
        }
        public String title() { return side(change.part()) + " · " + action(); }
        public Item icon() {
            return switch (change.after()) {
                case MISSING -> Items.IRON_AXE;
                case FLESH -> Items.RABBIT_FOOT;
                case PRECISION -> arm() ? Items.CLOCK : Items.SLIME_BALL;
                case POWER -> Items.PISTON;
            };
        }
        String effect() {
            return switch (change.after()) {
                case MISSING -> (arm() ? "Attack speed −25%, mining speed −30%." : "Movement speed −30%.")
                        + " Stays missing until grafted or replaced.";
                case FLESH -> "Normal function restored. Existing injuries remain.";
                case POWER -> arm() ? "+2 attack damage." : "+15% movement speed.";
                case PRECISION -> arm() ? "+12% attack speed, +30% mining speed." : "+4 blocks of safe fall distance.";
            } + (change.after().powered() ? " Rated at full health. Injury reduces output." : "");
        }
        private String result() {
            return side(change.part()) + " · " + name(change.part(),change.before()) + " → "
                    + name(change.part(),change.after()) + ". " + effect();
        }
        public String terms() { return result() + " Any removed part stays in the lab."; }
        public String outcome() { return result() + "\n\nMeatboy — “" + quip() + "”"; }
        public String quip() {
            return switch (change.after()) {
                case FLESH -> "It has your fingerprints. I watched them put them on.";
                case MISSING -> arm() ? "It waved goodbye. Very good manners." : "I will walk it twice a day.";
                case POWER -> arm() ? "Try a handshake. Perhaps with someone you owe money." : "The knee whistles when it’s happy.";
                case PRECISION -> arm() ? "It keeps excellent time. Do not wind the thumb." : "The spring remembers every landing. I do not ask.";
            };
        }
        public long cost(long seed, boolean lens) {
            long base = switch (change.after()) {
                case MISSING -> 3500;
                case FLESH -> 12500;
                case POWER -> 24000;
                case PRECISION -> 28000;
            };
            return BoulBargains.beads(base,seed,id().hashCode(),lens);
        }
        public boolean perform(ServerPlayer p, BooleanSupplier charge) { return Implants.operate(p,change,charge); }
    }
}
