package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Only live, empty-hand strikes confirmed by the note block's play event contribute to a composition. */
final class HandPlayed {
    private HandPlayed() {}
    private static final Map<ServerPlayer,Take> playing=new WeakHashMap<>();
    static final int PAUSE=30, MAX=24;
    private static final class Take {
        final UUID author;
        final ServerLevel level;
        BlockPos block;
        long strike, last;
        UUID town;
        final List<Integer> score=new ArrayList<>();
        Take(ServerPlayer p) { author=Characters.id(p); level=p.serverLevel(); }
        boolean valid(ServerPlayer p) {
            return p.isAlive() && !p.isSpectator() && p.level()==level && Characters.is(p,author);
        }
    }

    static void strike(ServerPlayer p,BlockPos pos) {
        if (!p.getMainHandItem().isEmpty() || !pos.closerToCenterThan(p.position(),6)
                || !ExileSkills.has(p,OddJobsWaveEightPerks.TOWN_SONG)) return;
        Take t=playing.get(p);
        if (t==null || !t.valid(p)) playing.put(p,t=new Take(p));
        t.block=pos.immutable();
        t.strike=p.level().getGameTime();
    }

    static void sounded(ServerLevel level,BlockPos pos,int note) {
        if (playing.isEmpty() || note<0 || note>24) return;
        long now=level.getGameTime();
        ServerPlayer author=null;
        for (var entry:playing.entrySet()) {
            var t=entry.getValue();
            if (t.level!=level || !pos.equals(t.block) || now<t.strike || now-t.strike>1) continue;
            t.block=null;
            if (!t.valid(entry.getKey())) continue;
            if (author!=null) return; // ambiguous performer
            author=entry.getKey();
        }
        if (author==null) return;
        var t=playing.get(author);
        int gap=t.score.isEmpty()?0:(int)(now-t.last);
        if (gap<0 || gap>PAUSE || t.score.size()>=MAX) { t.score.clear(); gap=0; }
        if (t.score.isEmpty()) t.town=SongPerks.wholeTown(author);
        else if (t.town!=null && !t.town.equals(SongPerks.wholeTown(author))) t.town=null;
        t.score.add(gap*32+note);
        t.last=now;
    }

    static void tick(ServerPlayer p) {
        var t=playing.get(p);
        if (t==null) return;
        if (!t.valid(p)) { playing.remove(p); return; }
        long now=p.level().getGameTime();
        if (now-Math.max(t.strike,t.last)<PAUSE) return;
        playing.remove(p);
        if (t.score.size()>=4 && t.town!=null && t.town.equals(SongPerks.wholeTown(p))
                && ExileSkills.has(p,OddJobsWaveEightPerks.TOWN_SONG))
            SongPerks.perform(p,t.score.stream().mapToInt(Integer::intValue).toArray());
    }
}
