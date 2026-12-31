package com.cybersicilian.exile.rules.wiring;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;

import static com.cybersicilian.exile.rules.wiring.SignalValue.*;
import static com.cybersicilian.exile.rules.wiring.SignalValue.Fault.*;

/**
 * One paid instrument evaluates one instruction each sample. Its inputs are decimal
 * constants, @local measurements, or named channels from the previous wire snapshot.
 * Stateful instructions count samples, never wall-clock time spent outside the world.
 */
public record SignalProgram(Op op,String a,String b,String c,String output,Target target) {
    public enum Op {
        READ(1), ADD(2), SUBTRACT(2), MULTIPLY(2), DIVIDE(2), MODULO(2), MIN(2), MAX(2), ABS(1),
        CLAMP(3), SCALE_BY(3), RATIO(2), AVERAGE(2),
        EQUAL(2), UNEQUAL(2), ABOVE(2), BELOW(2), AT_LEAST(2), AT_MOST(2), RANGE(3),
        AND(2), OR(2), NOT(1), XOR(2), SELECT(3),
        RISING(1), FALLING(1), PULSE(2), TIMER(2), DELAY(2), COUNTER(2), MEMORY(2),
        LATCH(2), HYSTERESIS(3), RATE_LIMIT(2), MOVING_AVERAGE(2), PREVIOUS(1), ACCUMULATE(2);
        public final int arity;
        Op(int arity) { this.arity=arity; }
    }
    /** Multiple controls of the same target all have to permit the work. */
    public enum Target { CHANNEL, RUN, INPUT, OUTPUT, FLUID, DRAIN, RECEIVER, GENERATOR, ALARM }
    public static final int PERIOD=5, WINDOW=32;
    private static final Pattern NAME=Pattern.compile("[a-z][a-z0-9_.-]{0,31}");
    private static final Pattern LOCAL=Pattern.compile("@[a-z][a-z0-9_.-]{0,31}(/[a-z0-9_.-]+:[a-z0-9_./-]+)?");
    public static final SignalProgram DEFAULT=new SignalProgram(Op.READ,"@charge","","","charge",Target.CHANNEL);

    public SignalProgram {
        Objects.requireNonNull(op);
        Objects.requireNonNull(target);
        if (!valid(a) || op.arity>=2 && !valid(b) || op.arity>=3 && !valid(c)
                || !NAME.matcher(output).matches()) throw new IllegalArgumentException("Invalid signal program");
        if (op.arity<2) b="";
        if (op.arity<3) c="";
    }

    public static boolean channel(String s) { return NAME.matcher(s).matches(); }
    public static boolean valid(String s) {
        return s.length()<=128 && (channel(s) || LOCAL.matcher(s).matches() || literal(s).ok());
    }

    public record State(SignalValue previous,SignalValue held,long count,List<Long> history) {
        public static final State CLEAR=new State(SignalValue.MISSING,SignalValue.MISSING,0,List.of());
        public State {
            Objects.requireNonNull(previous);
            Objects.requireNonNull(held);
            history=List.copyOf(history);
            if (count<0 || history.size()>WINDOW) throw new IllegalArgumentException("Invalid memory");
        }
    }
    public record Step(State state,SignalValue value) {}

    private static SignalValue read(String ref,Function<String,SignalValue> lookup) {
        return ref.isEmpty()?ZERO:ref.startsWith("@") || channel(ref)
                ? Objects.requireNonNullElse(lookup.apply(ref),SignalValue.MISSING) : literal(ref);
    }

    public Step evaluate(State state,Function<String,SignalValue> lookup) {
        return apply(state,read(a,lookup),read(b,lookup),read(c,lookup));
    }

    /** Preserve accumulated totals and latched memory during a broken connection. Never
     * turn reconnection into an edge, count missing samples or replay a timer's pulse. */
    private Step unavailable(State s,SignalValue reason) {
        long total=op==Op.COUNTER?s.count:0;
        var kept=switch(op) {
            case MEMORY,LATCH,HYSTERESIS,ACCUMULATE -> s.held;
            default -> SignalValue.MISSING;
        };
        return new Step(new State(SignalValue.MISSING,kept,total,List.of()),reason);
    }

    private static boolean ordered(Op op) {
        return switch(op) {
            case ADD,SUBTRACT,MODULO,MIN,MAX,AVERAGE,EQUAL,UNEQUAL,ABOVE,BELOW,AT_LEAST,AT_MOST,
                 CLAMP,RANGE,HYSTERESIS,RATE_LIMIT -> true;
            default -> false;
        };
    }

    /** Production ratios compare counts of different items or volumes of different fluids.
     * Ordinary arithmetic still requires the exact resource. */
    private static boolean ratioUnits(String x,String y) {
        return x.equals(y) || x.startsWith("item:") && y.startsWith("item:")
                || x.startsWith("mB:") && y.startsWith("mB:");
    }
    private Step apply(State s,SignalValue x,SignalValue y,SignalValue z) {
        if (!x.ok()) return unavailable(s,x);
        if (op==Op.SELECT) {
            var chosen=x.active()?y:z;
            return chosen.ok()?new Step(State.CLEAR,chosen):unavailable(s,chosen);
        }
        if (!y.ok()) return unavailable(s,y);
        if (!z.ok()) return unavailable(s,z);
        long i=x.milli(), j=y.milli(), k=z.milli();
        boolean isBand=op==Op.CLAMP || op==Op.RANGE || op==Op.HYSTERESIS;
        if (ordered(op) && (!x.compatible(y) || isBand && (!z.compatible(x) || !z.compatible(y))))
            return unavailable(s,error(WRONG_UNIT));
        if (isBand && (j>k || op==Op.HYSTERESIS && j==k)) return unavailable(s,error(INVALID));
        if (op==Op.DIVIDE && !y.unit().isEmpty() && !x.unit().equals(y.unit())
                || op==Op.MULTIPLY && !y.unit().isEmpty() && !x.unit().isEmpty()
                || op==Op.RATIO && !ratioUnits(x.unit(),y.unit())
                || op==Op.SCALE_BY && !y.unit().equals(z.unit())) return unavailable(s,error(WRONG_UNIT));
        if ((op==Op.DIVIDE || op==Op.MODULO || op==Op.RATIO) && j==0 || op==Op.SCALE_BY && k==0)
            return unavailable(s,error(DIVIDE_BY_ZERO));
        String unit=!x.unit().isEmpty()?x.unit():!y.unit().isEmpty()?y.unit():z.unit();
        if (unit.equals(FLAG) || unit.startsWith("enum:")) unit="";
        try {
            var value=switch(op) {
                case READ -> x;
                case ADD -> fixed(Math.addExact(i,j),unit);
                case SUBTRACT -> fixed(Math.subtractExact(i,j),unit);
                case MULTIPLY -> fixed(scale(i,j,SCALE),unit);
                case DIVIDE -> fixed(scale(i,SCALE,j),y.unit().isEmpty()?unit:"");
                case MODULO -> fixed(i%j,unit);
                case MIN -> fixed(Math.min(i,j),unit);
                case MAX -> fixed(Math.max(i,j),unit);
                case ABS -> fixed(Math.absExact(i),unit);
                case CLAMP -> fixed(Math.clamp(i,j,k),unit);
                case SCALE_BY -> fixed(scale(i,j,k),x.unit().equals(FLAG)?"":x.unit());
                case RATIO -> fixed(scale(i,SCALE,j),"");
                case AVERAGE -> fixed(BigInteger.valueOf(i).add(BigInteger.valueOf(j)).divide(BigInteger.TWO).longValueExact(),unit);
                case EQUAL -> flag(i==j);
                case UNEQUAL -> flag(i!=j);
                case ABOVE -> flag(i>j);
                case BELOW -> flag(i<j);
                case AT_LEAST -> flag(i>=j);
                case AT_MOST -> flag(i<=j);
                case RANGE -> flag(i>=j && i<=k);
                case AND -> flag(i!=0 && j!=0);
                case OR -> flag(i!=0 || j!=0);
                case NOT -> flag(i==0);
                case XOR -> flag((i!=0)!=(j!=0));
                default -> null;
            };
            return value!=null?new Step(State.CLEAR,value):remember(s,x,y,k);
        } catch (ArithmeticException e) {
            return unavailable(s,error(OVERFLOW));
        } catch (IllegalArgumentException invalid) {
            // Malformed persisted history must never become a command or stop the world tick.
            return new Step(State.CLEAR,error(INVALID));
        }
    }

    public static long scale(long a,long b,long divisor) {
        try {
            long product=Math.multiplyExact(a,b);
            if (product==Long.MIN_VALUE && divisor==-1) throw new ArithmeticException();
            return product/divisor;
        } catch (ArithmeticException e) {
            return BigInteger.valueOf(a).multiply(BigInteger.valueOf(b)).divide(BigInteger.valueOf(divisor)).longValueExact();
        }
    }

    private Step remember(State s,SignalValue x,SignalValue y,long k) {
        if (s.previous.ok() && !x.unit().equals(s.previous.unit())) s=State.CLEAR;
        long i=x.milli(),j=y.milli();
        boolean rise=s.previous.ok() && !s.previous.active() && x.active();
        boolean fall=s.previous.ok() && s.previous.active() && !x.active();
        var history=s.history;
        long count=s.count;
        long length=j/SCALE;
        boolean timed=op==Op.TIMER || op==Op.PULSE || op==Op.DELAY || op==Op.MOVING_AVERAGE;
        if (timed && (!y.unit().isEmpty() || j%SCALE!=0 || length<1 || length>1_000_000
                || (op==Op.DELAY || op==Op.MOVING_AVERAGE) && length>WINDOW))
            return unavailable(s,error(INVALID));
        var held=s.held;
        var result=switch(op) {
            case RISING -> flag(rise);
            case FALLING -> flag(fall);
            case PREVIOUS -> s.previous.ok()?s.previous:SignalValue.STARTING;
            case LATCH -> flag(j==0 && (i!=0 || held.active()));
            case HYSTERESIS -> flag(held.active()?i<=k:i<j);
            case MEMORY -> j!=0?x:held;
            case COUNTER -> {
                count=j!=0?0:rise?Math.incrementExact(count):count;
                yield scalar(count);
            }
            case TIMER -> {
                count=i==0?0:Math.min(count+1,length);
                yield flag(count>=length);
            }
            case PULSE -> {
                if (rise) count=length;
                boolean on=count>0;
                if (on) count--;
                yield flag(on);
            }
            case RATE_LIMIT -> {
                if (j<0 || x.unit().equals(FLAG)) yield error(INVALID);
                long last=held.ok()?held.milli():0;
                long low=last<Long.MIN_VALUE+j?Long.MIN_VALUE:last-j;
                long high=last>Long.MAX_VALUE-j?Long.MAX_VALUE:last+j;
                yield fixed(Math.clamp(i,low,high),x.unit());
            }
            case ACCUMULATE -> {
                if (held.ok() && !held.unit().equals(x.unit()) || x.unit().equals(FLAG)) yield error(WRONG_UNIT);
                yield fixed(j!=0?0:Math.addExact(held.milli(),i),x.unit());
            }
            case MOVING_AVERAGE,DELAY -> {
                var window=new ArrayList<>(history);
                window.add(i);
                Long oldest=null;
                while (window.size()>length) oldest=window.removeFirst();
                history=window;
                if (op==Op.DELAY) yield oldest==null?SignalValue.STARTING:fixed(oldest,x.unit());
                BigInteger sum=BigInteger.ZERO;
                for (long n:window) sum=sum.add(BigInteger.valueOf(n));
                yield fixed(sum.divide(BigInteger.valueOf(window.size())).longValueExact(),x.unit().equals(FLAG)?"":x.unit());
            }
            default -> error(INVALID);
        };
        if (!result.ok() && result.fault()!=Fault.STARTING && op!=Op.MEMORY) return unavailable(s,result);
        return new Step(new State(x,result,count,history),result);
    }
}
