package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile.rules.implant.LimbState.Kind;
import com.cybersicilian.exile.rules.implant.LimbState.Trait;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;

/** Draw twice without replacement. Reopening the menu cannot change the offer. */
final class GraftTray {
    private GraftTray() {}

    static List<LimbState.Change> roll(long visit, UUID patient, BodyPart part, LimbState body) {
        var random = new SplittableRandom(visit ^ patient.getLeastSignificantBits()
                ^ Long.rotateLeft(patient.getMostSignificantBits(),23) ^ (0x9e3779b97f4a7c15L * (1+part.ordinal())));
        var traits = new ArrayList<>(Arrays.asList(Trait.values()));
        traits.remove(Trait.PLAIN);
        var species = Arrays.stream(Kind.values()).filter(k -> k.graft() && k.fits(part)).toList();
        var tray = new ArrayList<LimbState.Change>();
        while (tray.size()<2 && !species.isEmpty() && !traits.isEmpty()) {
            var trait = traits.remove(random.nextInt(traits.size()));
            var kind = species.get(random.nextInt(species.size()));
            tray.add(body.change(part,kind,trait));
        }
        return List.copyOf(tray);
    }
}
