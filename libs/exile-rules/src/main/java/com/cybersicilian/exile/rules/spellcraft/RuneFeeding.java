package com.cybersicilian.exile.rules.spellcraft;

import java.util.UUID;

/** The flower's events are authoritative. A watchdog can resume work but cannot fabricate a
 * receipt. A paid drop is never minted again, including after a save between offer and pickup. */
public final class RuneFeeding {
    public enum Food { CARROT, POTATO }
    public record Saved(UUID pending,boolean digesting,Food next,long wake,long offers,long accepts,long finishes,
                        long gaps,int promised,long mana,long carrots,long potatoes,long started,long finished){}
    private UUID pending;
    private boolean digesting;
    private Food next=Food.CARROT;
    private long wake,offers,accepts,finishes,gaps;
    private int promised;
    private long mana,carrots,potatoes,started,finished;
    public RuneFeeding(){}
    public RuneFeeding(Saved s){
        pending=s.pending();digesting=s.digesting() && pending==null;next=s.next()==null?Food.CARROT:s.next();
        wake=Math.max(0,s.wake());offers=Math.max(0,s.offers());
        accepts=Math.clamp(s.accepts(),0,offers);finishes=Math.clamp(s.finishes(),0,accepts);
        gaps=Math.max(0,s.gaps());
        promised=digesting?Math.clamp(s.promised(),0,RuneGarden.ceiling(12)):0;
        mana=Math.max(0,s.mana());carrots=Math.max(0,s.carrots());potatoes=Math.max(0,s.potatoes());
        started=Math.max(0,s.started());finished=Math.max(0,s.finished());
    }
    public Saved save(){return new Saved(pending,digesting,next,wake,offers,accepts,finishes,gaps,
            promised,mana,carrots,potatoes,started,finished);}
    public UUID pending(){return pending;}
    public Food next(){return next;}
    public boolean awake(long now){return now>=wake || wake>now+240;}
    public boolean free(){return pending==null && !digesting;}
    public void offer(UUID actual,long now){
        if(actual==null || !free())throw new IllegalStateException("One portion at a time");
        pending=actual;offers++;wake=now+80;
    }
    public boolean accept(UUID actual,Food eaten,long now,int yield){
        if(pending==null || !pending.equals(actual) || eaten!=next)return false;
        if(yield<=0 || yield>RuneGarden.ceiling(12))return false;
        pending=null;digesting=true;accepts++;started=now;promised=yield;
        next=eaten==Food.CARROT?Food.POTATO:Food.CARROT;
        wake=now+160;
        return true;
    }
    public boolean finish(long now,int present){
        if(!digesting || now<=started)return false;
        digesting=false;wake=now+1;finished=now;
        if(promised<=0 || present<promised){gaps++;promised=0;return false;}
        mana+=promised;promised=0;finishes++;
        if(next==Food.POTATO)carrots++;else potatoes++;
        return true;
    }
    /** Recover only against live state. A missing start or finish increments the evidence
     * gap count. Healthy cycles with no gaps have offers = accepts = finishes at rest. */
    public boolean retry(long now,boolean inTransit,boolean busy,Food last){
        if(!awake(now))return false;
        wake=now+20;
        if(inTransit || busy)return false;
        if(pending!=null || digesting){pending=null;digesting=false;promised=0;gaps++;}
        if(last!=null)next=last==Food.CARROT?Food.POTATO:Food.CARROT;
        return true;
    }
}
