package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.LifeEvent;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

import static com.cybersicilian.exile.rules.artifact.ArtifactForm.*;

/** Stable identifiers on the card and stack. Only the commission and its recorded life roll the dice. */
public enum HeirloomPower {
    RIPOSTE(BLADE, "Riposte", "Weaken foes and gain Strength."),
    SUNDER(BLADE, "Sun cut", "Set foes in front of you ablaze."),
    FEINT(BLADE, "Feint", "Break pursuit and sprint away."),
    CLEAVE(AXE, "Cleave", "Throw foes in front of you back and wound them."),
    WOODSMAN(AXE, "Woodman's rhythm", "Clear mining fatigue and gain Haste III."),
    HOOK(AXE, "Bearded hook", "Drag the nearest foe to you and slow it."),
    VISOR(HELM, "Owl visor", "See in darkness and mark nearby foes."),
    BULWARK(HELM, "Bulwark", "Trade movement for strong resistance."),
    DIVER(HELM, "Diving bell", "Refill your breath and swim faster."),
    LEAP(RING, "Seven strides", "Leap high and land softly."),
    VEIL(RING, "Unseen hand", "Turn invisible and shed pursuit."),
    PROSPECT(RING, "Prospector", "Gain Haste and Luck."),
    ANCHOR(AMULET, "Sky anchor", "End levitation and float safely down."),
    ANTIDOTE(AMULET, "Snake tooth", "Purge poison and withering, then regenerate."),
    COALS(AMULET, "Banked coals", "Quench your flames and resist fire."),
    COMMAND(CROWN, "Command", "Hasten and guard allies. Slow foes."),
    TRUCE(CROWN, "King's peace", "Break pursuit and weaken nearby foes."),
    KNEEL(CROWN, "Kneel", "Pin nearby foes in place."),
    PURIFY(CHALICE, "Pure draught", "Cleanse and heal your company."),
    TIDE(CHALICE, "Borrowed tide", "Let allies breathe underwater and quench their flames."),
    FEAST(CHALICE, "Bottomless feast", "Feed nearby players and lift hunger."),
    HALLOW(IDOL, "Hallow", "Burn and weaken undead while allies regenerate."),
    PETRIFY(IDOL, "Stone gaze", "Halt and weaken foes in your sight."),
    EMBERS(IDOL, "Ember altar", "Burn nearby foes and shelter allies from fire."),
    STEADY(BANNER, "Stand fast", "Shield allies and clear slowness and weakness."),
    WIND(BANNER, "Fair wind", "Give allies high jumps and soft landings."),
    CHARGE(BANNER, "Charge", "Give allies speed and strength."),
    RECALL(BOOK, "Recall", "Reveal creatures and chronicle the nearest ruin."),
    NIGHT(BOOK, "Night atlas", "Clear blindness and darkness and grant night vision to allies."),
    SILENCE(BOOK, "Still page", "Stop nearby arrows in flight."),
    RALLY(INSTRUMENT, "Home call", "Call companions to you with speed and healing."),
    THUNDER(INSTRUMENT, "Thunderclap", "Blast foes away in a circle."),
    DIRGE(INSTRUMENT, "Winter dirge", "Chill nearby foes and sap their strength.");

    public final ArtifactForm form;
    public final String title;
    public final String effect;

    HeirloomPower(ArtifactForm form, String title, String effect) {
        this.form = form;
        this.title = title;
        this.effect = effect;
    }

    public static List<HeirloomPower> choices(ArtifactForm form) {
        return Arrays.stream(values()).filter(p -> p.form == form).toList();
    }

    public static Roll roll(ArtifactForm form, String identity, List<LifeEvent> life) {
        long seed = identity.hashCode();
        for (LifeEvent e : life) {
            // Enum.hashCode is process-specific. Mix stable names and the actual people, place and year.
            seed = seed * 31 + e.deed().name().hashCode();
            seed = seed * 31 + e.year();
            seed = seed * 31 + e.who().hashCode();
            seed = seed * 31 + e.where().hashCode();
        }
        List<HeirloomPower> pool = choices(form);
        // Choosing from the full life keeps every lost relic from remembering only its final loss.
        var random = new SplittableRandom(seed);
        return new Roll(pool.get(random.nextInt(pool.size())),
                life.isEmpty() ? Optional.empty() : Optional.of(life.get(random.nextInt(life.size())).deed()));
    }

    public record Roll(HeirloomPower power, Optional<Deed> memory) {
        public String encode() {
            return power.name() + memory.map(d -> "/" + d.name()).orElse("");
        }

        public Optional<String> echo() {
            return memory.map(d -> switch (d) {
                case TREASURED -> "Treasury • Gain two golden hearts.";
                case WED -> "Wedding • Heal your company.";
                case WAR -> "War • Gain Strength II.";
                case PLUNDERED -> "Plunder • Wound the nearest foe.";
                case LOST -> "Loss • Trace foes through walls.";
                case STOLEN -> "Theft • Fade from sight.";
                case RECOVERED -> "Homecoming • Regain lost health.";
            });
        }
    }

    public static Optional<Roll> decode(String saved) {
        if (saved.isEmpty()) return Optional.empty();
        String[] fields = saved.split("/", 2);
        try {
            return Optional.of(new Roll(valueOf(fields[0]),
                    fields.length == 1 ? Optional.empty() : Optional.of(Deed.valueOf(fields[1]))));
        } catch (IllegalArgumentException unknown) {
            return Optional.empty();
        }
    }
}
