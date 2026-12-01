package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.LifeEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;

/**
 * An artifact's history in words (docs/realms.md R9): one sentence for its making, one per event of its life, oldest
 * first, from small templates in the Chronicle's plain Starfall voice. Each event has two wordings; the seed picks.
 * Years read as the Chronicle reads them, counted from the Wake.
 */
final class ArtifactHistory {
    private ArtifactHistory() {}

    static List<String> write(ArtifactRequest req, ArtifactForm form, List<Artifact.PartMaterial> materials,
                              SplittableRandom rng) {
        List<String> out = new ArrayList<>();
        String what = materialsPhrase(materials);
        String made = when(req.year());
        out.add(rng.nextBoolean()
                ? capital(req.maker()) + " of " + req.house() + " made it " + made + ", of " + what + "."
                : "It came off " + req.maker() + "'s bench in the hall of " + req.house() + " " + made + ": " + what
                        + ".");
        for (LifeEvent e : req.life()) out.add(sentence(e, form, req.house(), rng.nextBoolean()));
        return out;
    }

    private static String sentence(LifeEvent e, ArtifactForm form, String house, boolean first) {
        String t = when(e.year());
        String thing = "the " + form.noun.toLowerCase(Locale.ROOT);
        return switch (e.deed()) {
            case TREASURED -> first ? capital(e.who()) + " kept it in their treasury " + t + "."
                    : "It lay in the treasury of " + e.who() + " " + t + ", shown on feast days.";
            case WED -> first ? "It went to " + e.who() + " as a bride-gift " + t + "."
                    : capital(thing) + " was given at the wedding of " + e.who() + " " + t + ".";
            case WAR -> first ? "It was carried to war at " + e.where() + " " + t + "."
                    : capital(thing) + " went to " + e.where() + " with the levies of " + e.who() + " " + t + ".";
            case PLUNDERED -> first ? capital(e.who()) + " took it as plunder at " + e.where() + " " + t + "."
                    : capital(e.where()) + " fell " + t + ", and " + e.who() + " carried " + thing + " off.";
            case LOST -> first ? "It was lost at " + e.where() + " " + t + ", and the ledgers lost it too."
                    : "No one has seen " + thing + " since " + e.where() + ", " + t + ".";
            case STOLEN -> first ? capital(e.who()) + " stole it " + t + "."
                    : "It went missing " + t + "; the house of " + house + " still names " + e.who() + " for it.";
            case RECOVERED -> first ? capital(e.who()) + " brought it home to " + house + " " + t + "."
                    : "It came back to " + house + " " + t + ", in the hands of " + e.who() + ".";
        };
    }

    /** {@code 212 years before the Wake}, {@code in the year of the Wake}, {@code 3 years after the Wake}. */
    static String when(int year) {
        if (year == 0) return "in the year of the Wake";
        int n = Math.abs(year);
        return n + (n == 1 ? " year " : " years ") + (year > 0 ? "before" : "after") + " the Wake";
    }

    /** {@code silver and oak, set with amethyst}. */
    static String materialsPhrase(List<Artifact.PartMaterial> materials) {
        List<String> worked = new ArrayList<>();
        String gem = null;
        for (Artifact.PartMaterial pm : materials) {
            String w = pm.material().word().toLowerCase(Locale.ROOT);
            if (pm.part() == Part.GEM) gem = w;
            else if (!worked.contains(w)) worked.add(w);
        }
        String joined = worked.size() == 1 ? worked.get(0)
                : String.join(", ", worked.subList(0, worked.size() - 1)) + " and " + worked.get(worked.size() - 1);
        return gem == null ? joined : joined + ", set with " + gem;
    }

    private static String capital(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
