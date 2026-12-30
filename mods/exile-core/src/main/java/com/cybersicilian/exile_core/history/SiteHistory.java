package com.cybersicilian.exile_core.history;

import com.cybersicilian.exile.rules.annals.Event;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** A construction date belongs to the selected structure piece. A nearby event is evidence of local history only. */
public final class SiteHistory {
    public interface Recorded {
        Optional<SiteAccount> siteAccount();
    }

    private SiteHistory() {}

    public static Optional<String> inspect(ServerPlayer p, BlockPos at) {
        var level = p.serverLevel();
        if (!level.hasChunkAt(at)) return Optional.empty();
        var structure = level.structureManager().getStructureWithPieceAt(at,h -> true);
        if (structure.isValid()) {
            for (var piece : structure.getPieces()) {
                if (!(piece instanceof Recorded record) || !piece.getBoundingBox().isInside(at)) continue;
                var site = record.siteAccount().orElse(null);
                if (site != null && site.built().isPresent()) {
                    for (var placed : ExileServices.realmSites().sites()) {
                        if (placed.account().filter(site::equals).isEmpty()) continue;
                        long event = placed.site().made().eventId();
                        if (event >= 0) History.read(p,Event.realmId(event));
                        break;
                    }
                    return Optional.of(site.name() + " · Built " + site.built().get());
                }
            }
        }
        String dimension = level.dimension().location().toString();
        var oldest = ExileServices.chronicle().events(p.server).stream()
                .filter(e -> e.within(dimension,at.getX(),at.getZ(),24))
                .min(Comparator.comparingLong(Event::dated).thenComparingLong(Event::id));
        if (oldest.isEmpty()) return Optional.empty();
        var event = oldest.get();
        History.learn(p,event);
        return Optional.of("Oldest local record · " + WorldCalendar.reckoning().format(event.dated())
                + " · " + ExileServices.chronicle().line(p.server,event));
    }
}
