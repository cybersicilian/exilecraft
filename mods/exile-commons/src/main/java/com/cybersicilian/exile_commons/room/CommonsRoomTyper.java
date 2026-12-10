package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.RoomTyper;
import com.cybersicilian.exile_commons.world.RoomViewNetwork;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * The pack's one room typer, installed in Exile Core (#27): Commons' rules, and on a close call one cached judge
 * call with pictures of the room. Core's homes, Commons' towns and Frontier all name rooms through it.
 *
 * <p>One budget (#79): the judge is whatever Core holds at call time (Jev with its daily cap, or none), and calls
 * are counted there only; RoomJudge has no cap of its own.
 */
public final class CommonsRoomTyper implements RoomTyper {
    /** Asks Core's live judge at call time; it is installed on server start, after this typer is made. */
    static final JudgeService LIVE = new JudgeService() {
        @Override
        public CompletableFuture<Optional<Map<String, String>>> ask(String q, String s, Map<String, Set<String>> schema) {
            return ExileServices.judge().ask(q, s, schema);
        }

        @Override
        public CompletableFuture<Optional<Map<String, String>>> ask(String q, String s, Map<String, Set<String>> schema,
                                                                   List<View> views) {
            return ExileServices.judge().ask(q, s, schema, views);
        }
    };

    /** How rooms look, by the same judge: the Realtor's eye. With no judge there is nobody to show pictures to. */
    public static final RoomAppraiser APPRAISER = new RoomAppraiser(LIVE, (room, where) -> ExileServices.judge() == JudgeService.NONE
            ? CompletableFuture.completedFuture(List.of()) : RoomViewNetwork.SOURCE.views(room, where));

    private final RoomJudge judge = new RoomJudge(LIVE, RoomViewNetwork.SOURCE, System::currentTimeMillis);

    public static void install() {
        ExileServices.installRoomTyper(new CommonsRoomTyper());
    }

    /** The shared judge, for town rooms. */
    public RoomJudge judge() { return judge; }

    /**
     * A room whose structure's plan names its type (Core's {@code RoomPlans}: a faction capital's, #1686) is that type,
     * source "plan"; any other room by the rules, and on a close call the judge.
     */
    @Override
    public Typed type(RoomSummary room, long lastChangeMs, String dimension, int[] bounds) {
        Optional<RoomType> planned = com.cybersicilian.exile_core.house.RoomPlans.of(dimension, bounds).map(RoomType::byId);
        if (planned.isPresent()) return new Typed(planned.get().id(), "plan");
        RoomJudge.Typed t = judge.type(room, lastChangeMs, place(dimension, bounds));
        return new Typed(t.type().id(), t.source().name().toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean contest(RoomSummary room, String dimension, int[] bounds) {
        return judge.contest(room, place(dimension, bounds));
    }

    @Override
    public List<Progress> progress(RoomSummary room, String type, int limit) {
        RoomType own = RoomType.byId(type);
        return RoomTypeNeeds.progress(room, own == null ? RoomType.UNKNOWN : own, limit);
    }

    private static RoomViews.Place place(String dimension, int[] b) {
        return dimension == null || b == null || b.length < 6 ? null
                : new RoomViews.Place(dimension, b[0], b[1], b[2], b[3], b[4], b[5]);
    }
}
