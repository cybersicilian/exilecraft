package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.realm.people.TraitTag;

import java.util.Optional;

/**
 * The closed lists a figure's inner life is picked from (docs/exile-ai.md § Fleshing out the world). Each value is a
 * phrase with {@code {who}} for the figure and {@code {about}} for whom or what the fact behind it names; the director
 * offers only the values a figure's facts make true ({@link FigureFacts}), and the judge picks among them.
 */
public final class Inner {
    private Inner() {
    }

    /** A value with its phrase. */
    public interface Phrased {
        String phrase();
    }

    /** What they want; read after "wants". */
    public enum Want implements Phrased {
        VENGEANCE("to see {about} answer for an old wrong"),
        THE_CLAIM("the seat of {about}"),
        RESTORATION("to win back {about}"),
        THE_HEIRLOOM("to bring {about} home"),
        VICTORY("to see {about} beaten"),
        TO_HOLD("to hold {about} and hand it on whole"),
        JUSTICE("to learn who killed {about}"),
        MORE_LAND("more land than the house has ever held"),
        RICHES("a fuller treasury than any before"),
        RENOWN("a name the songs will keep"),
        GRACE("to keep faith when others will not"),
        PEACE("a quiet hall and a full table");

        private final String phrase;

        Want(String phrase) { this.phrase = phrase; }

        @Override public String phrase() { return phrase; }

        /** The want a trait leans to when no wrong or claim drives them. */
        static Optional<Want> of(TraitTag t) {
            return Optional.ofNullable(switch (t) {
                case AMBITIOUS -> MORE_LAND;
                case GREEDY -> RICHES;
                case PROUD -> RENOWN;
                case PIOUS -> GRACE;
                case CONTENT, HUMBLE, GENEROUS -> PEACE;
                default -> null;
            });
        }
    }

    /** What hurt them; read after "since". */
    public enum Wound implements Phrased {
        PARENT_SLAIN("{about} was slain"),
        KIN_MURDERED("{about} was murdered"),
        PARENT_LOST("{about} was laid in the crypt"),
        SPOUSE_LOST("{about} was buried"),
        CHILD_LOST("{about} died before {who} could see the child grown"),
        DISPOSSESSED("{about} was taken from {who}"),
        HOME_SACKED("{about} sacked a town of the house"),
        BETRAYED("{about} broke faith with the house"),
        UNHURT("nothing has broken {who} yet");

        private final String phrase;

        Wound(String phrase) { this.phrase = phrase; }

        @Override public String phrase() { return phrase; }
    }

    /** What they fear; read after "fears". */
    public enum Fear implements Phrased {
        REPRISAL("that {about} will come for the house"),
        A_RIVAL_CLAIM("that {about} will press a claim"),
        DEFEAT("that {about} will win the war"),
        THE_BLADE("another hand like the one {about} hired"),
        THE_BEAST("that {about} will come again"),
        EXPOSURE("that a plot will come to light"),
        OBSCURITY("dying unremembered"),
        WANT("an empty treasury"),
        IDLENESS("growing old with nothing done");

        private final String phrase;

        Fear(String phrase) { this.phrase = phrase; }

        @Override public String phrase() { return phrase; }
    }

    /** What they hide; read after "hides that". */
    public enum Secret implements Phrased {
        PLOTTING("{who} means harm to {about}"),
        THIN_TITLE("the right to {about} is thinner than it looks"),
        TAKEN_TITLE("{about} was taken, not inherited"),
        OLD_GRUDGE("the house never forgave {about}"),
        NOTHING("there is nothing much to hide");

        private final String phrase;

        Secret(String phrase) { this.phrase = phrase; }

        @Override public String phrase() { return phrase; }
    }

    /** How they talk; read after the figure's name. */
    public enum Voice implements Phrased {
        LOFTY("speaks like a herald"),
        PLAIN("speaks plainly"),
        COLD("speaks coldly and seldom"),
        WARM("speaks warmly to everyone"),
        SLY("speaks in half-truths"),
        DEVOUT("speaks in the words of the rites"),
        MEASURED("weighs every word"),
        HAGGLING("talks of prices"),
        EAGER("talks fast and of tomorrow"),
        EASY("talks slow and easy"),
        BOASTFUL("tells of a great deed to anyone who stays"),
        GRIEVING("speaks softly of the dead");

        private final String phrase;

        Voice(String phrase) { this.phrase = phrase; }

        @Override public String phrase() { return phrase; }

        static Voice of(TraitTag t) {
            return switch (t) {
                case PROUD -> LOFTY;
                case HUMBLE -> PLAIN;
                case CRUEL -> COLD;
                case GENEROUS -> WARM;
                case CRAFTY -> SLY;
                case PIOUS -> DEVOUT;
                case JUST -> MEASURED;
                case GREEDY -> HAGGLING;
                case AMBITIOUS -> EAGER;
                case CONTENT -> EASY;
            };
        }
    }

    /** What they do; read after the figure's name. */
    public enum Habit implements Phrased {
        PRAYS("prays at dawn"),
        COUNTS_COIN("counts the beads twice"),
        GIVES_ALMS("gives at the gate"),
        WRITES_LETTERS("writes letters late into the night"),
        RIDES_THE_BOUNDS("rides the bounds of the lands each season"),
        VISITS_THE_CRYPT("visits the grave of {about}"),
        KEEPS_A_TROPHY("keeps a trophy of {about} over the hearth"),
        TELLS_OF_THE_WAR("tells of {about} to anyone who stays"),
        WEARS_THE_HEIRLOOM("wears {about} on feast days"),
        SLEEPS_ARMED("sleeps with a blade by the bed"),
        HUNTS("hunts when there is nothing to judge");

        private final String phrase;

        Habit(String phrase) { this.phrase = phrase; }

        @Override public String phrase() { return phrase; }

        static Optional<Habit> of(TraitTag t) {
            return Optional.ofNullable(switch (t) {
                case PIOUS -> PRAYS;
                case GREEDY -> COUNTS_COIN;
                case GENEROUS -> GIVES_ALMS;
                case CRAFTY -> WRITES_LETTERS;
                case AMBITIOUS, JUST -> RIDES_THE_BOUNDS;
                default -> null;
            });
        }
    }
}
