package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.world.PlayerDeed;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The loop back into the world (docs/exile-ai.md § Deeds, #1662): the deeds an ending or a reply landed become the
 * next world turn's {@code WorldView.deeds}, which the realm reads as it reads orders. Only what changes the ledger goes
 * across: a slain figure, an heirloom returned, ransomed, kept or laid to rest, a claim backed or proven. The rest
 * (a grudge settled, a peace carried, a betrayer exposed) stays the story's, where {@link Bonds}, {@link Renown} and
 * {@link Echoes} read it.
 */
public final class WorldDeeds {
    private WorldDeeds() {
    }

    /**
     * @param keeper the player house an heirloom the players kept goes to, if they keep one; else it leaves every
     *               house's hands
     */
    public static List<PlayerDeed> of(List<Deed> deeds, StoryWorld w, Optional<HouseId> keeper) {
        List<PlayerDeed> out = new ArrayList<>();
        for (Deed d : deeds) one(d, w, keeper).ifPresent(out::add);
        return out.stream().distinct().sorted(PlayerDeed.ORDER).toList();
    }

    private static Optional<PlayerDeed> one(Deed d, StoryWorld w, Optional<HouseId> keeper) {
        Optional<Ref> o = d.object();
        return switch (d.kind()) {
            case FIGURE_SLAIN -> d.subject() instanceof Ref.PersonRef p
                    ? Optional.of(PlayerDeed.slain(p.id().v())) : Optional.empty();
            case ARTIFACT_RETURNED, ARTIFACT_RANSOMED -> artifact(d).flatMap(a -> o
                    .filter(Ref.HouseRef.class::isInstance)
                    .map(h -> new PlayerDeed(PlayerDeed.Kind.RETURNED, a, h.v())));
            case ARTIFACT_KEPT -> artifact(d).map(a -> new PlayerDeed(PlayerDeed.Kind.KEPT, a,
                    keeper.map(HouseId::v).orElse(PlayerDeed.NONE)));
            case ARTIFACT_LAID -> artifact(d).flatMap(a -> o.flatMap(w::landOf)
                    .map(l -> new PlayerDeed(PlayerDeed.Kind.LAID, a, l.v())));
            case CLAIM_BACKED, CLAIM_PROVEN -> d.subject() instanceof Ref.HouseRef h
                    && o.orElse(null) instanceof Ref.HoldingRef on
                    ? Optional.of(new PlayerDeed(PlayerDeed.Kind.BACKED, h.v(), on.v())) : Optional.empty();
            default -> Optional.empty();
        };
    }

    private static Optional<Integer> artifact(Deed d) {
        return d.subject() instanceof Ref.ArtifactRef a ? Optional.of(a.id().v()) : Optional.empty();
    }
}
