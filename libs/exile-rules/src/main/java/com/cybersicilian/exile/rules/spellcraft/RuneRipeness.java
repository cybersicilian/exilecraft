package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import java.util.function.IntFunction;

/**
 * One level-triggered request for each complete plot. Block changes only invalidate a snapshot.
 * Reconcile against the committed cells on the server thread, never from inside a crop write.
 * No timestamp can turn an immature plot into an eligible one.
 */
public final class RuneRipeness {
    public enum Stage { UNLOADED, GROWING, RIPE }
    private final int size;
    private final long mask;
    private long dirty, ready, taken;

    public RuneRipeness(int size,long taken) {
        if(size<0 || size>Long.SIZE)throw new IllegalArgumentException("Plot limit");
        this.size=size;
        mask=size==0?0L:-1L>>>(Long.SIZE-size);
        this.taken=taken&mask;
        dirty=mask;
    }
    private long bit(int index){return 1L<<Objects.checkIndex(index,size);}
    public void changed(int index){dirty|=bit(index);}
    public boolean needsCheck(){return dirty!=0;}
    public boolean pending(){return (ready&~dirty)!=0;}
    public boolean eligible(int index){return (ready&~dirty&bit(index))!=0;}
    public int count(){return Long.bitCount(ready&~dirty);}
    public long taken(){return taken;}
    public void reconcile(IntFunction<Stage> inspect){
        for(long todo=dirty;todo!=0;todo&=todo-1){
            int i=Long.numberOfTrailingZeros(todo);
            long flag=bit(i);
            dirty&=~flag;
            ready&=~flag;
            switch(inspect.apply(i)){
                case UNLOADED -> {} // No observation. Keep a paid harvest latched through a chunk boundary.
                case GROWING -> taken&=~flag;
                case RIPE -> ready|=flag&~taken;
            }
        }
    }
    /** Only an actual paid activation can claim a plot. A failed or interrupted attempt stays eligible.
     * Re-read after the spell even if a mod prevented the replant or suppressed its notification. */
    public void harvested(int index){harvested(index,false);}
    /** Seeing a new plant during the cast is sufficient even if accelerated growth finishes
     * before the next tick. Otherwise keep the paid claim until we actually see new growth. */
    public void harvested(int index,boolean replanted){
        long flag=bit(index);
        ready&=~flag;
        if(replanted)taken&=~flag;
        else taken|=flag;
        dirty|=flag;
    }

    /** Spatial subscriptions scoped to one dimension. The index holds no world or entity references. */
    public static final class Index {
        private record Hit(RuneRipeness survey,int plot){
            void invalidate(){survey.changed(plot);}
        }
        private final Map<Long,Map<Long,Set<Hit>>> chunks=new HashMap<>();
        public void watch(long chunk,long cell,RuneRipeness survey,int index){
            Objects.requireNonNull(survey).bit(index);
            chunks.computeIfAbsent(chunk,key->new HashMap<>()).computeIfAbsent(cell,key->new HashSet<>())
                    .add(new Hit(survey,index));
        }
        public void unwatch(long chunk,long cell,RuneRipeness survey,int index){
            var cells=chunks.get(chunk);
            if(cells==null)return;
            var hits=cells.get(cell);
            if(hits==null)return;
            hits.remove(new Hit(survey,index));
            if(hits.isEmpty())cells.remove(cell);
            if(cells.isEmpty())chunks.remove(chunk);
        }
        public void changed(long chunk,long cell){
            var cells=chunks.get(chunk);
            if(cells==null)return;
            var hits=cells.get(cell);
            if(hits!=null)hits.forEach(Hit::invalidate);
        }
        public void boundary(long chunk){
            var cells=chunks.get(chunk);
            if(cells!=null)cells.values().forEach(hits->hits.forEach(Hit::invalidate));
        }
        public boolean empty(){return chunks.isEmpty();}
    }
}
