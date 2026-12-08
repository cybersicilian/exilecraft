package com.cybersicilian.exile_core.ui.client.board;

import com.cybersicilian.exile_core.ui.board.BoardPayloads;
import com.cybersicilian.exile_core.ui.board.BoardPayloads.Face;
import com.cybersicilian.exile_core.ui.board.BoardPayloads.State;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * World boards as the players around see them ({@code ui/board/BoardRelay} on the server). Your own board's face goes
 * to the server when it stands or what hangs on it changes, and where you are on it (what you point at, the search on
 * its plate, the slip beside it) whenever that changes, a few times a second at most. Others' boards come back and
 * stand where theirs do, drawn as theirs are, and fold when theirs fold.
 */
public final class BoardMirrors {
    private BoardMirrors() {}

    /** Ticks between two passes of where you are on your board. */
    private static final int EVERY = 3;

    /** Where you are on your board, as last passed on (the slip follows the thing pointed at). */
    private record Sent(int scroll, int entry, String typed, boolean writing, @Nullable List<Integer> kept) {}

    private static final Map<Integer, StoodBoard> SEEN = new HashMap<>();
    @Nullable private static Sent sent;
    private static int wait;

    static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            SEEN.clear();
            sent = null;
        });
    }

    // ---- Yours -------------------------------------------------------------------------------------------------

    static void stood(StoodBoard u) {
        List<BoardPayloads.Entry> entries = new ArrayList<>();
        WorldBoard b = u.board;
        for (int i = 0; i < Math.min(b.size(), BoardPayloads.MOST_ENTRIES); i++) {
            String figure = b.figure(i);
            entries.add(new BoardPayloads.Entry(b.item(i).copy(), b.lit(i),
                    figure.length() > BoardPayloads.MOST_FIGURE ? figure.substring(0, BoardPayloads.MOST_FIGURE) : figure));
        }
        send(new BoardPayloads.Stand(new Face(b.pos(), u.facing, b.look.ordinal(), b.behind(), b.legs(), entries)));
        sent = null;
        wait = 0;
    }

    static void folded() {
        send(new BoardPayloads.Fold());
        sent = null;
    }

    /** Passes on where you are on your board when that changed; lets others' folded boards go. */
    static void tick(@Nullable StoodBoard own) {
        Minecraft mc = Minecraft.getInstance();
        SEEN.values().removeIf(m -> m.level != mc.level
                || m.folding() && Util.getMillis() - m.folded > StoodBoard.POP_MS
                || !m.level.getBlockState(m.board.pos()).is(m.on.getBlock()));
        if (wait > 0) wait--;
        if (own == null) return;
        // others hold the first MOST_ENTRIES things only (stood): what lies past them is not pointed at or kept for them
        int most = BoardPayloads.MOST_ENTRIES;
        int entry = own.entry < most ? own.entry : -1;
        List<Integer> kept = own.kept == null || own.board.size() <= most ? own.kept
                : own.kept.stream().filter(i -> i < most).toList();
        Sent now = new Sent(own.scroll, entry, own.typed, own.writing, kept);
        if (now.equals(sent) || wait > 0) return;
        send(new BoardPayloads.Point(new State(own.scroll, entry, own.typed, own.writing, kept, entry < 0 ? null : own.side)));
        sent = now;
        wait = EVERY;
    }

    private static void send(CustomPacketPayload payload) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(payload);
    }

    // ---- Theirs ------------------------------------------------------------------------------------------------

    /** Others' boards that stand near you. */
    static Collection<StoodBoard> all() { return SEEN.values(); }

    public static void seen(BoardPayloads.Seen m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || m.face().facing().getAxis().isVertical()) return;
        StoodBoard was = SEEN.get(m.owner());
        StoodBoard u = new StoodBoard(new MirrorBoard(m.face()), mc.level, m.face().facing());
        if (was != null && !was.folding() && was.board.pos().equals(u.board.pos()) && was.facing == u.facing) u.born = was.born;
        SEEN.put(m.owner(), u);
        apply(u, m.state());
    }

    public static void moved(BoardPayloads.Moved m) {
        StoodBoard u = SEEN.get(m.owner());
        if (u != null && !u.folding()) apply(u, m.state());
    }

    public static void gone(BoardPayloads.Gone m) {
        StoodBoard u = SEEN.get(m.owner());
        if (u != null && !u.folding()) u.folded = Util.getMillis();
    }

    private static void apply(StoodBoard u, State s) {
        int size = u.board.size();
        if (!s.fits(size)) return;
        u.kept = s.kept();
        u.typed = s.typed();
        u.writing = s.writing();
        u.scroll = WorldBoard.GRID.scrolled(s.scroll(), 0, u.count());
        u.entry = s.entry();
        u.side = s.entry() < 0 ? null : s.side();
    }
}
