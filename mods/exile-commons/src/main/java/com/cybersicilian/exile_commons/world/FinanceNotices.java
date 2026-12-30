package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.finance.Exchange;
import com.cybersicilian.exile_commons.finance.Perils;
import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Private facts received between capture and acknowledgement. No cash, limits or
 * prices here. At replay the authoritative book determines liability and title. */
final class FinanceNotices {
    private static final Gson JSON=new Gson();
    private record Notice(Perils.Cause cause,long day,long lost,UUID deceased,UUID heir,boolean player) {
        Notice {
            if(cause!=null) {
                if(day<0 || lost<0 || deceased!=null || heir!=null || player)
                    throw new IllegalArgumentException("Invalid incident notice");
            } else if(deceased==null || day!=0 || lost!=0 || !player && deceased.equals(heir))
                throw new IllegalArgumentException("Invalid succession notice");
        }
        String beneficiary() { return heir==null?"treasury":(player?"p":"n")+heir; }
    }
    private final List<Notice> events=new ArrayList<>();
    boolean pending() { return !events.isEmpty(); }
    boolean loss(FinanceAccess access,Perils.Cause cause,long day,long lost) {
        if(!access.localEvidence() || cause==null || day<0 || lost<0 ||
            events.stream().anyMatch(n->cause==n.cause && day==n.day)) return false;
        return events.add(new Notice(cause,day,lost,null,null,false));
    }
    boolean death(FinanceAccess access,Exchange book,UUID dead,UUID heir,boolean player) {
        if(!access.localEvidence() || dead==null || events.stream().anyMatch(n->dead.equals(n.deceased))) return false;
        // A beneficiary can die before the first estate has cleared.
        String from="n"+dead;
        if(!book.hasEstate(from) && events.stream().noneMatch(n->n.deceased!=null && from.equals(n.beneficiary()))) return false;
        return events.add(new Notice(null,0,0,dead,heir,player));
    }
    /** Keep all inboxes intact until every affected town has staged successfully. */
    Exchange stage(FinanceAccess access,Exchange book) {
        access.requireSettlement();
        if(!pending()) return book;
        var draft=book.draft();
        for(Notice n:events) {
            if(n.cause!=null) Perils.record(draft,n.cause,n.day,n.lost);
            else if(draft.hasEstate("n"+n.deceased)) draft.inherit("n"+n.deceased,n.beneficiary());
        }
        if(draft.census()!=book.census()) throw new IllegalStateException("Unbalanced finance notices");
        return draft;
    }
    void delivered() { events.clear(); }
    byte[] save() { return JSON.toJson(events).getBytes(StandardCharsets.UTF_8); }
    void restore(byte[] bytes) {
        if(bytes.length==0) return;
        events.addAll(List.of(JSON.fromJson(new String(bytes,StandardCharsets.UTF_8),Notice[].class)));
    }
}
