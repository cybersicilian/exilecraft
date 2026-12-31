package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import java.util.function.IntSupplier;

/** One server-thread controller per loaded rune. No world or player references survive a sample. */
public final class RuneLogic {
    public static final int CAPACITY = 450, COOLDOWN = 60, PERIOD = 200;
    public enum When {
        HOSTILE, CONTACT, PULSE, TIMER, DAWN, DUSK,
        TURNING(Weave.Ward.TURNING), RESONANT(Weave.Ward.RESONANT),
        POWERED(Weave.Ward.POWERED), RIPE(Weave.Ward.RIPE);

        private final Weave.Ward ward;
        When() { this(null); }
        When(Weave.Ward ward) { this.ward = ward; }
        public Optional<Weave.Ward> ward() { return Optional.ofNullable(ward); }
    }
    public enum Result { IDLE, COOLING, DORMANT, FAILED, FIRED }
    public record Saved(int power, When when, long ready, long next, long day, boolean high,
                        Set<UUID> inside) {
        public Saved {
            power = Math.clamp(power, 0, CAPACITY);
            Objects.requireNonNull(when);
            inside = Set.copyOf(inside);
        }
    }
    private int power;
    private When when;
    private long ready, next, day;
    private boolean high, casting;
    private Set<UUID> inside;
    private UUID target;
    public RuneLogic() { this(new Saved(0, When.HOSTILE, 0, 0, Long.MIN_VALUE, false, Set.of())); }
    public RuneLogic(Saved s) {
        power=s.power(); when=s.when(); ready=s.ready(); next=s.next();
        day=s.day(); high=s.high(); inside=s.inside();
    }
    public Saved save() { return new Saved(power,when,ready,next,day,high,inside); }
    public When mode() { return when; }
    public int power() { return power; }
    public UUID target() { return target; }
    public int fill(int amount) {
        if (casting) return 0;
        int accepted=Math.clamp(amount,0,CAPACITY-power);
        power+=accepted;
        return accepted;
    }
    /** Draw enough for one activation. Leave the rest in shared storage. */
    public int request(int cost) {
        return cost>CAPACITY || cost<=power || casting ? 0 : cost-power;
    }
    private long phase(long time) { return Math.floorDiv(time-(when==When.DUSK ? 12000L : 0L),24000L); }
    public void configure(When mode,long now,long time,boolean signal) {
        when=Objects.requireNonNull(mode);
        next=now+PERIOD; high=signal; day=phase(time); inside=Set.of(); target=null;
    }
    /** Re-aiming a sensor must not fabricate a rising edge. */
    public void reorient(boolean signal) {
        if (when.ward().isPresent()) high = signal;
    }

    /** Candidate order is nearest first. Unpowered events expire, including across unloads. */
    public Result sample(long now,long time,boolean signal,List<UUID> candidates,int cost,IntSupplier cast) {
        if (casting) return Result.COOLING;
        target=null;
        boolean event=switch(when) {
            case HOSTILE, CONTACT -> {
                for(UUID id:candidates) if(!inside.contains(id)) {target=id; break;}
                inside=Set.copyOf(candidates);
                yield target!=null;
            }
            case PULSE, TURNING, RESONANT, POWERED, RIPE -> {boolean rise=signal&&!high; high=signal; yield rise;}
            case TIMER -> {
                boolean due=now>=next;
                if(due) next=now+PERIOD;
                yield due;
            }
            case DAWN,DUSK -> {
                long current=phase(time);
                boolean crossed=day!=Long.MIN_VALUE && current>day && current==day+1 &&
                    Math.floorMod(time-(when==When.DUSK?12000L:0L),24000L)<20;
                day=current; yield crossed;
            }
        };
        if(!event) return Result.IDLE;
        return spend(now,cost,cast);
    }
    public Result receive(long now,int cost,IntSupplier cast) {
        if(casting)return Result.COOLING;
        target=null;
        return spend(now,cost,cast);
    }
    private Result spend(long now,int cost,IntSupplier cast) {
        if(now<ready) return Result.COOLING;
        if(cost<=0 || power<cost) return Result.DORMANT;
        casting=true;
        try {
            int spent=cast.getAsInt();
            if(spent<=0) return Result.FAILED;
            if(spent>power) throw new IllegalStateException("Rune exceeded its supplied energy");
            power-=spent;
            ready=now+COOLDOWN;
            return Result.FIRED;
        } finally { casting=false; }
    }
}
