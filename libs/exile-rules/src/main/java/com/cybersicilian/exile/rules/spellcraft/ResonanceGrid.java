package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;

/**
 * One-way distributor. A port is either a source or an outlet. Only renewable ports can be force-fed by pumps.
 * Probe calls are read-only. Fluid taken from a provider belongs to its input until accepted downstream.
 * A low reservoir may use stock and emergency supplies. Renewable sources always take precedence.
 */
public final class ResonanceGrid {
    public enum Role {
        FIRST("Renewable"), RESERVE("Reserve"), LAST("Emergency"), OUT("Primary Output"), AUX("Secondary Output"), OFF("Closed");
        public final String label;
        Role(String label){this.label=label;}
        public boolean input(){return this==FIRST || this==RESERVE || this==LAST;}
        public boolean output(){return this==OUT || this==AUX;}
        public Role turn(int delta){return values()[Math.floorMod(ordinal()+delta,values().length)];}
    }
    public static final int PORTS=6, CAPACITY=120, SLICE=20, LOW=12, HIGH=36, REST=80;
    // Down, Up, North, South, West, East. The adapter pins these stable names, not orientation metadata.
    private final Role[] role={Role.OUT,Role.FIRST,Role.FIRST,Role.OFF,Role.RESERVE,Role.LAST};
    private final int[] credit=new int[PORTS];
    private final boolean[] refilling=new boolean[PORTS];
    private final long[] waitUntil={Long.MIN_VALUE,Long.MIN_VALUE};
    private int nextSource,nextTarget;
    public record Movement(int from,int to,int amount,Role priority) {}
    public interface Face {
        int available(int max);
        int take(int amount);
        int stored();
        int room(int max);
        int put(int amount);
    }
    public Role role(int i){return role[i];}
    public boolean set(int i,Role next){
        if(next!=role[i] && credit[i]>0)return false;
        role[i]=Objects.requireNonNull(next);refilling[i]=false;
        return true;
    }
    public int held(int i){return credit[i];}
    public int fill(int i,int amount,boolean execute){
        if(role[i]!=Role.FIRST || amount<=0)return 0;
        int n=Math.min(amount,CAPACITY-credit[i]);
        if(execute)credit[i]+=n;
        return n;
    }
    public record Saved(List<String> modes,List<Integer> held,int needs,List<Long> after,int from,int to){}
    public Saved save(){
        int mask=0;
        for(int i=0;i<PORTS;i++)if(refilling[i])mask|=1<<i;
        return new Saved(Arrays.stream(role).map(Enum::name).toList(),Arrays.stream(credit).boxed().toList(),
                mask,List.of(waitUntil[0],waitUntil[1]),nextSource,nextTarget);
    }
    public static ResonanceGrid read(Saved s){
        var grid=new ResonanceGrid();
        if(s.modes.size()!=PORTS || s.held.size()!=PORTS || s.after.size()!=2)throw new IllegalArgumentException();
        for(int i=0;i<PORTS;i++){
            grid.role[i]=Role.valueOf(s.modes.get(i));
            int n=s.held.get(i);
            if(n<0 || n>CAPACITY || n>0 && !grid.role[i].input())throw new IllegalArgumentException();
            grid.credit[i]=n;
            grid.refilling[i]=(s.needs&(1<<i))!=0;
        }
        grid.nextSource=Math.floorMod(s.from,PORTS);grid.nextTarget=Math.floorMod(s.to,PORTS);
        grid.waitUntil[0]=s.after.get(0);grid.waitUntil[1]=s.after.get(1);
        return grid;
    }
    /** One transaction. Call every five loaded ticks. Higher tiers preempt immediately, gaps have a grace period. */
    public Optional<Movement> route(long now,Face[] faces){
        if(faces.length!=PORTS)throw new IllegalArgumentException();
        int best=3,source=-1,amount=0;
        for(int offset=0;offset<PORTS;offset++){
            int i=(offset+nextSource)%PORTS;
            int rank=role[i].ordinal();
            if(!role[i].input() || rank>=best)continue;
            int n=credit[i]>0?credit[i]:faces[i]==null?0:faces[i].available(SLICE);
            if(n<=0)continue;
            best=rank;source=i;amount=Math.min(SLICE,n);
        }
        boolean waiting=false;
        for(int i=0;i<2;i++){
            if(waitUntil[i]==Long.MIN_VALUE || best<=i)waitUntil[i]=now+REST;
            waiting|=best>i && now<waitUntil[i];
        }
        if(source<0 || waiting)return Optional.empty();
        int target=-1,accept=0;
        for(var outlet:List.of(Role.OUT,Role.AUX)){
            for(int offset=0;offset<PORTS;offset++){
                int i=(offset+nextTarget)%PORTS;
                if(role[i]!=outlet || faces[i]==null || faces[i]==faces[source])continue;
                int stored=faces[i].stored();
                if(stored>=HIGH)refilling[i]=false;
                else if(stored<=LOW)refilling[i]=true;
                if(best>0 && !refilling[i])continue;
                int offer=best==0?amount:Math.min(amount,HIGH-stored);
                int fit=Math.min(offer,faces[i].room(offer));
                if(fit<=0)continue;
                target=i;accept=fit;break;
            }
            if(target>=0)break;
        }
        if(target<0)return Optional.empty();
        if(credit[source]==0){
            int delivered=faces[source].take(accept);
            if(delivered<0 || delivered>accept)throw new IllegalStateException("Invalid source transfer");
            credit[source]=delivered;
        }
        accept=Math.min(accept,credit[source]);
        if(accept==0)return Optional.empty();
        int n=faces[target].put(accept);
        if(n<0 || n>accept)throw new IllegalStateException("Invalid delivery");
        credit[source]-=n;
        if(n==0)return Optional.empty();
        if(faces[target].stored()>=HIGH)refilling[target]=false;
        nextSource=(source+1)%PORTS; nextTarget=(target+1)%PORTS;
        return Optional.of(new Movement(source,target,n,role[source]));
    }
}
