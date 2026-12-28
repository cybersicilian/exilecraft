package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Ids.ArtifactId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A made thing with a life: who made it, who holds it, where it was lost (the land, and the site it lies in: the
 * battlefield it fell on, the hall that burnt), and every event that moved it.
 */
public record Artifact(ArtifactId id, Form form, String materialTag, PersonId maker, Optional<HouseId> holder,
                       Optional<LandId> lostAt, Optional<SiteId> lostIn, List<Cause> life) {
    public enum Form { CROWN, BLADE, BANNER, RING, RELIC, AXE, HELM, AMULET, IDOL, BOOK, INSTRUMENT }

    public Artifact {
        life = List.copyOf(life);
    }

    public Artifact moved(Optional<HouseId> to, Optional<LandId> lost, Optional<SiteId> in, Cause why) {
        List<Cause> l = new ArrayList<>(life);
        l.add(why);
        return new Artifact(id, form, materialTag, maker, to, lost, lost.isPresent() ? in : Optional.empty(), l);
    }
}
