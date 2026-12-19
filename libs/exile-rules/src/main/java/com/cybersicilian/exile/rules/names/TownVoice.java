package com.cybersicilian.exile.rules.names;

import com.cybersicilian.exile.rules.regard.Regard;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Pure per-townsperson voice model (docs/plans/town-npc-life.md, docs/conlang-culture.md, #2278):
 * every townsperson draws a persistent voice from their seed — temperament, social register, talkativeness,
 * pet idiom, code-switch oath/endearment, opener and sign-off — so two townsfolk never deliver the same
 * situation the same way, while keeping the core matter plain once understood.
 */
public final class TownVoice {
    /** How many variants each opener, address, and sign-off slot carries in lang files. */
    public static final int OPENER_VARIANTS = 4;
    public static final int ADDRESS_VARIANTS = 4;
    public static final int SIGNOFF_VARIANTS = 4;
    /** How many idioms each people group carries in lang files. */
    public static final int IDIOM_VARIANTS = 8;
    /** How many code-switch root words each switch kind draws from. */
    public static final int SWITCH_VARIANTS = 8;

    /** The six personality temperaments shaping how a townsperson frames their speech. */
    public enum Temperament {
        WARM, BLUNT, CAUTIOUS, DRY, BRISK, EARNEST;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Five social/speech registers (docs/conlang-culture.md), shifted by listener regard and station. */
    public enum Register {
        COURTLY, POLITE, PLAIN, FAMILIAR, CURT;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** How freely a townsperson adds pet idioms and sign-offs around the matter. */
    public enum Talkativeness {
        TERSE, STEADY, CHATTY
    }

    /** Kind of home-tongue interjection a bilingual townsperson drops into common. */
    public enum SwitchKind {
        OATH, ENDEARMENT, ASIDE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** One townsperson's persistent voice profile. */
    public record Voice(
            Temperament temperament,
            Register baseRegister,
            Talkativeness talkativeness,
            int idiomIndex,
            int switchIndex,
            int openerIndex,
            int addressIndex,
            int signOffIndex) {

        /** Compact, human-readable serialization for NBT persistence. */
        public String serialize() {
            return temperament.name() + "|" + baseRegister.name() + "|" + talkativeness.name()
                    + "|" + idiomIndex + "|" + switchIndex + "|" + openerIndex + "|" + addressIndex + "|" + signOffIndex;
        }

        /** Parses a serialized voice string, returning empty if blank or malformed. */
        public static Optional<Voice> parse(String raw) {
            if (raw == null || raw.isEmpty()) return Optional.empty();
            String[] parts = raw.split("\\|");
            if (parts.length != 8) return Optional.empty();
            try {
                return Optional.of(new Voice(
                        Temperament.valueOf(parts[0]),
                        Register.valueOf(parts[1]),
                        Talkativeness.valueOf(parts[2]),
                        Math.floorMod(Integer.parseInt(parts[3]), IDIOM_VARIANTS),
                        Math.floorMod(Integer.parseInt(parts[4]), SWITCH_VARIANTS),
                        Math.floorMod(Integer.parseInt(parts[5]), OPENER_VARIANTS),
                        Math.floorMod(Integer.parseInt(parts[6]), ADDRESS_VARIANTS),
                        Math.floorMod(Integer.parseInt(parts[7]), SIGNOFF_VARIANTS)));
            } catch (IllegalArgumentException ex) {
                return Optional.empty();
            }
        }
    }

    private static final List<String> OATH_ROOTS = List.of(
            "ash", "stone", "iron", "storm", "ember", "salt", "root", "bone");
    private static final List<String> ENDEARMENT_ROOTS = List.of(
            "friend", "hearth", "kin", "dawn", "seed", "light", "haven", "star");
    private static final List<String> ASIDE_ROOTS = List.of(
            "road", "wind", "tide", "rain", "dust", "river", "frost", "night");

    /** Four cultural idiom pools mapped from a town's home tongue so distinct peoples carry distinct sayings. */
    public static final List<String> IDIOM_GROUPS = List.of("hearth", "stone", "road", "tide");

    private TownVoice() {}

    /**
     * Deterministically draws a townsperson's persistent voice from their UUID and optional profession/station.
     * Craftsmen/scribes/stewards lean slightly more formal; labourers/guards lean plain or curt.
     */
    public static Voice forPerson(UUID id, String profession) {
        long seed = id.getMostSignificantBits() * 0x9E3779B97F4A7C15L ^ id.getLeastSignificantBits();
        if (profession != null && !profession.isEmpty()) seed ^= profession.hashCode() * 0xBF58476D1CE4E5B9L;
        SplittableRandom r = new SplittableRandom(seed);
        Temperament[] temps = Temperament.values();
        Temperament temperament = temps[r.nextInt(temps.length)];
        Register baseRegister = pickRegister(r, profession);
        Talkativeness[] talks = Talkativeness.values();
        Talkativeness talkativeness = talks[r.nextInt(talks.length)];
        return new Voice(
                temperament,
                baseRegister,
                talkativeness,
                r.nextInt(IDIOM_VARIANTS),
                r.nextInt(SWITCH_VARIANTS),
                r.nextInt(OPENER_VARIANTS),
                r.nextInt(ADDRESS_VARIANTS),
                r.nextInt(SIGNOFF_VARIANTS));
    }

    private static Register pickRegister(SplittableRandom r, String profession) {
        if (profession != null) {
            String p = profession.toLowerCase(Locale.ROOT);
            if (p.contains("scribe") || p.contains("steward") || p.contains("mayor") || p.contains("merchant")
                    || p.contains("clerk") || p.contains("jeweler")) {
                return r.nextBoolean() ? Register.COURTLY : Register.POLITE;
            }
            if (p.contains("guard") || p.contains("watch") || p.contains("miner") || p.contains("smith")) {
                return switch (r.nextInt(3)) {
                    case 0 -> Register.CURT;
                    case 1 -> Register.PLAIN;
                    default -> Register.FAMILIAR;
                };
            }
        }
        Register[] regs = Register.values();
        return regs[r.nextInt(regs.length)];
    }

    /**
     * Shifts the speaker's base register for this listener based on regard and whether they are a stranger.
     */
    public static Register effectiveRegister(Register base, int regard, boolean stranger) {
        Regard.Level level = Regard.level(regard);
        if (level == Regard.Level.HOSTILE || level == Regard.Level.WARY) {
            return base == Register.COURTLY ? Register.POLITE : Register.CURT;
        }
        if (stranger) {
            return base == Register.FAMILIAR ? Register.PLAIN : base;
        }
        if (level == Regard.Level.TRUSTED || level == Regard.Level.DEVOTED) {
            return base == Register.CURT ? Register.PLAIN
                    : base == Register.COURTLY ? Register.POLITE : Register.FAMILIAR;
        }
        if (level == Regard.Level.FRIENDLY && base == Register.CURT) {
            return Register.PLAIN;
        }
        return base;
    }

    /**
     * Maps a tongue id to one of the pack's four cultural idiom pools ({@link #IDIOM_GROUPS}) so two towns
     * speaking different tongues draw distinct sayings.
     */
    public static String idiomGroup(String tongueId) {
        if (tongueId == null || tongueId.isEmpty()) return IDIOM_GROUPS.get(0);
        return switch (tongueId) {
            case "cinder", "deepsong", "urun", "fell" -> "stone";
            case "tide", "fen", "warren" -> "tide";
            case "between", "cant", "starwatch", "hollowed" -> "road";
            default -> IDIOM_GROUPS.get(Math.floorMod(tongueId.hashCode(), IDIOM_GROUPS.size()));
        };
    }

    /**
     * Decides whether a bilingual speaker code-switches into their home/birth tongue for an oath, endearment, or
     * aside. Drops in more readily when angry/low mood, warm/friendly, or among their own people.
     */
    public static Optional<SwitchKind> codeSwitchKind(Voice voice, double mood, int regard,
                                                      boolean bilingual, boolean sameHomeTongue) {
        if (!bilingual) return Optional.empty();
        Regard.Level level = Regard.level(regard);
        if (mood < 35.0 || level == Regard.Level.HOSTILE || level == Regard.Level.WARY
                || (voice.temperament() == Temperament.BLUNT && mood < 55.0)) {
            return Optional.of(SwitchKind.OATH);
        }
        if (sameHomeTongue || level == Regard.Level.TRUSTED || level == Regard.Level.DEVOTED
                || (voice.temperament() == Temperament.WARM && level == Regard.Level.FRIENDLY)) {
            return Optional.of(SwitchKind.ENDEARMENT);
        }
        if (voice.talkativeness() != Talkativeness.TERSE
                || voice.temperament() == Temperament.DRY
                || voice.temperament() == Temperament.CAUTIOUS) {
            return Optional.of(SwitchKind.ASIDE);
        }
        return Optional.empty();
    }

    /**
     * Coins a capitalized native-tongue interjection from {@code tongue}'s own phonology for code-switching.
     * Because it is capitalized mid-sentence after punctuation (e.g. {@code , Keln,}), {@link Tongue#hear}
     * leaves it in the native tongue rather than double-encoding it.
     */
    public static String codeSwitchPhrase(Tongue tongue, SwitchKind kind, int switchIndex) {
        List<String> roots = switch (kind) {
            case OATH -> OATH_ROOTS;
            case ENDEARMENT -> ENDEARMENT_ROOTS;
            case ASIDE -> ASIDE_ROOTS;
        };
        int idx = Math.floorMod(switchIndex, roots.size());
        String first = Spelling.capitalise(tongue.word(roots.get(idx)));
        if (kind == SwitchKind.OATH) {
            String second = Spelling.capitalise(tongue.word(roots.get((idx + 3) % roots.size())));
            return first + "-" + second;
        }
        return first;
    }

    /** Lines longer than this carry detail (happiness, shortages, the law) and are said without any framing. */
    public static final int COMPACT = 120;

    /**
     * The one piece of a speaker's voice that frames a line (2026-12-19, Ian: "clean up dialogue work"). Stacking an
     * address, an opener, an oath, the line, an idiom and a sign-off read as five people talking at once, so a line
     * gets at most one: before it (an address, a temperament opener, an oath or endearment in their tongue) or after
     * it (a pet idiom, a sign-off, an aside in their tongue).
     */
    public enum Piece {
        NONE(false), ADDRESS(true), OPENER(true), SWITCH(true), IDIOM(false), SIGNOFF(false);

        /** Whether the piece comes before the line. A switch's place depends on its kind ({@link #leads}). */
        private final boolean before;

        Piece(boolean before) {
            this.before = before;
        }

        /** Whether this piece is said before the line; an aside in their tongue follows it. */
        public boolean leads(Optional<SwitchKind> sw) {
            return this == SWITCH ? sw.map(k -> k != SwitchKind.ASIDE).orElse(false) : before;
        }
    }

    /**
     * Which single piece frames {@code matter}: none for a long line; an oath when the speaker is angry or wary (it
     * says how they feel); a curt or familiar address when regard has moved how they speak to you; otherwise one of
     * the pieces their voice uses, chosen by the line, so a speaker varies from line to line but says the same line
     * the same way.
     */
    public static Piece frame(Voice voice, Register effective, Optional<SwitchKind> sw, String matter) {
        if (matter.length() > COMPACT) return Piece.NONE;
        if (sw.isPresent() && sw.get() == SwitchKind.OATH) return Piece.SWITCH;
        if (effective != voice.baseRegister() && (effective == Register.CURT || effective == Register.FAMILIAR)) {
            return Piece.ADDRESS;
        }
        List<Piece> can = new ArrayList<>(List.of(Piece.ADDRESS, Piece.OPENER));
        if (sw.isPresent()) can.add(Piece.SWITCH);
        if (includeIdiom(voice)) can.add(Piece.IDIOM);
        if (includeSignOff(voice, effective)) can.add(Piece.SIGNOFF);
        if (voice.talkativeness() == Talkativeness.TERSE) can.add(Piece.NONE);
        long h = (voice.serialize().hashCode() * 0x9E3779B97F4A7C15L) ^ (matter.hashCode() * 0xBF58476D1CE4E5B9L);
        return can.get(Math.floorMod(h ^ (h >>> 31), can.size()));
    }

    /** Whether this speaker appends their pet idiom to an ordinary greeting or short line. */
    public static boolean includeIdiom(Voice voice) {
        return voice.talkativeness() != Talkativeness.TERSE
                || voice.temperament() == Temperament.EARNEST
                || voice.temperament() == Temperament.DRY;
    }

    /** Whether this speaker adds a register sign-off to a greeting or short line. */
    public static boolean includeSignOff(Voice voice, Register effective) {
        if (effective == Register.CURT && voice.talkativeness() == Talkativeness.TERSE) return false;
        return voice.talkativeness() == Talkativeness.CHATTY
                || effective == Register.COURTLY
                || effective == Register.POLITE
                || voice.temperament() == Temperament.WARM;
    }
}
