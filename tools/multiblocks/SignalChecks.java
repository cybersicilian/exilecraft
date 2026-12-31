import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.SignalProgram.*;
import com.cybersicilian.exile.rules.wiring.SignalValue;
import java.util.EnumSet;
import java.util.Map;
import java.util.Random;
import static com.cybersicilian.exile.rules.wiring.SignalValue.*;
import static com.cybersicilian.exile.rules.wiring.SignalValue.Fault.*;
import static com.cybersicilian.exile.rules.wiring.SignalProgram.Op.*;

/** Standalone fixed-point, unit, safety, event timing and bounded-work regression checks. */
public final class SignalChecks {
    static final EnumSet<Op> covered=EnumSet.noneOf(Op.class);
    static int assertions;
    static void eq(Object actual,Object expected) {
        assertions++;
        if (!actual.equals(expected)) throw new AssertionError(actual+" expected "+expected);
    }
    static SignalProgram program(Op op,String a,String b,String c) {
        covered.add(op);
        return new SignalProgram(op,a,b,c,"test",Target.CHANNEL);
    }
    static SignalValue eval(Op op,String a,String b,String c) {
        return program(op,a,b,c).evaluate(State.CLEAR,ref->null).value();
    }
    static void sequence(Op op,String b,String c,String inputs,String results) {
        var state=State.CLEAR;
        var p=program(op,"x",b,c);
        String[] out=results.split(" ");
        int n=0;
        for(String in:inputs.split(" ")) {
            var pair=in.split(",");
            var step=p.evaluate(state,ref->{
                var s=ref.equals("x")?pair[0]:pair[1];
                return s.equals("x")?null:literal(s);
            });
            state=step.state();
            var v=step.value();
            String got=v.ok()?v.display():v.fault().name();
            if (!out[n].equals(got)) throw new AssertionError(op+" @"+n+" "+got+" expected "+out[n]);
            eq(got,out[n++]);
        }
        eq(n,out.length);
    }

    public static void main(String[] args) {
        eq(literal("-9223372036854775.808").milli(),Long.MIN_VALUE);
        eq(literal("9223372036854775.807").milli(),Long.MAX_VALUE);
        eq(literal("9223372036854775.808").fault(),OVERFLOW);
        eq(literal("1.00001").fault(),INVALID);
        eq(literal("1e4").fault(),INVALID);
        eq(SignalProgram.valid("@stock/minecraft:iron_ingot"),true);
        eq(SignalProgram.valid("@stock/M:foo"),false);
        eq(SignalProgram.valid("a".repeat(33)),false);
        eq(SignalProgram.valid("stock.a"),true);
        eq(TRUE.merge(FALSE).fault(),CONFLICT);
        eq(TRUE.merge(TRUE),TRUE);
        eq(of(1,"iron").merge(of(1,"copper")).fault(),WRONG_UNIT);
        eq(of(1,"iron").merge(of(9,"iron")),of(10,"iron"));
        eq(eval(READ,"missing","",""),SignalValue.MISSING);
        eq(eval(READ,"0","",""),ZERO);
        eq(eval(ADD,"-1.025","0.025",""),scalar(-1));
        eq(eval(SUBTRACT,"-6","5",""),scalar(-11));
        eq(eval(MULTIPLY,"5220000000000","0.562",""),scalar(2933640000000L));
        eq(eval(MULTIPLY,"9223372036854775","2","").fault(),OVERFLOW);
        eq(eval(DIVIDE,"9223372036854775","1",""),literal("9223372036854775"));
        eq(eval(DIVIDE,"6","0","").fault(),DIVIDE_BY_ZERO);
        eq(eval(MODULO,"-11","4",""),scalar(-3));
        eq(eval(MAX,"-2","-5",""),scalar(-2));
        eq(eval(MIN,"-2","-5",""),scalar(-5));
        eq(eval(ABS,"-9223372036854775.808","","").fault(),OVERFLOW);
        eq(eval(CLAMP,"6","3","4"),scalar(4));
        eq(eval(CLAMP,"6","5","4").fault(),INVALID);
        eq(eval(SCALE_BY,"-65.455","-4","3"),literal("87.273"));
        eq(eval(RATIO,"200","300",""),literal("0.666"));
        eq(eval(AVERAGE,"9223372036854775","9223372036854775",""),literal("9223372036854775"));
        eq(eval(EQUAL,"-2","-2",""),TRUE);
        eq(eval(UNEQUAL,"-2","-2",""),FALSE);
        eq(eval(ABOVE,"-2","-2",""),FALSE);
        eq(eval(BELOW,"-2","-1",""),TRUE);
        eq(eval(AT_LEAST,"-2","-2",""),TRUE);
        eq(eval(AT_MOST,"-2","-2",""),TRUE);
        eq(eval(RANGE,"8","1","8"),TRUE);
        eq(eval(AND,"-1","3",""),TRUE);
        eq(eval(OR,"0","3",""),TRUE);
        eq(eval(XOR,"0","0",""),FALSE);
        eq(eval(NOT,"0","",""),TRUE);
        eq(eval(SELECT,"1","-12","missing"),scalar(-12));
        eq(eval(SELECT,"0","-12","missing"),SignalValue.MISSING);
        eq(eval(DELAY,"2","33","").fault(),INVALID);
        eq(eval(TIMER,"1","1.25","").fault(),INVALID);
        var units=Map.of("stock",of(250,"item:iron"),"supply",of(500,"item:copper"),"load",of(50,"W"));
        eq(program(RATIO,"stock","supply","").evaluate(State.CLEAR,units::get).value(),literal("0.5"));
        eq(program(RATIO,"stock","load","").evaluate(State.CLEAR,units::get).value().fault(),WRONG_UNIT);
        var broken=new State(TRUE,FALSE,0,java.util.List.of(521L));
        eq(program(DELAY,"on","1","").evaluate(broken,k->TRUE).value().fault(),INVALID);
        eq(SignalProgram.scale(Long.MAX_VALUE,100_000,Long.MAX_VALUE),100_000L);
        eq(program(DIVIDE,"stock","supply","").evaluate(State.CLEAR,units::get).value().fault(),WRONG_UNIT);
        eq(program(ABOVE,"stock","load","").evaluate(State.CLEAR,units::get).value().fault(),WRONG_UNIT);
        eq(program(MULTIPLY,"load","5","").evaluate(State.CLEAR,units::get).value(),of(250,"W"));
        eq(program(ADD,"load","5","").evaluate(State.CLEAR,units::get).value(),of(55,"W"));
        sequence(RISING,"","","1 0 1 1 0 x 1","0 0 1 0 0 MISSING 0");
        sequence(FALLING,"","","1 0 1 1 0 x 0","0 1 0 0 1 MISSING 0");
        sequence(PULSE,"3","","0 1 0 0 0","0 1 1 1 0");
        sequence(TIMER,"3","","1 1 x 1 1 1 0","0 0 MISSING 0 0 1 0");
        sequence(DELAY,"2","","4 1 0 9 7","STARTING STARTING 4 1 0");
        sequence(COUNTER,"reset","","0,0 1,0 1,0 0,0 1,0 1,1","0 1 1 1 2 0");
        sequence(MEMORY,"write","","3,0 4,1 1,0 5,0","MISSING 4 4 4");
        sequence(LATCH,"reset","","0,0 1,0 0,0 1,1 0,0","0 1 1 0 0");
        sequence(HYSTERESIS,"500","1000","500 499 500 1000 1001 501 0 x 600","0 1 1 1 0 0 1 MISSING 1");
        sequence(HYSTERESIS,"20","90","19 45 90 91 20 19","1 1 1 0 0 1");
        sequence(RATE_LIMIT,"5","","40 40 9 -22","5 10 9 4");
        sequence(MOVING_AVERAGE,"3","","1 3 8 10","1 2 4 7");
        sequence(PREVIOUS,"","","3 2 1 6","STARTING 3 2 1");
        sequence(ACCUMULATE,"reset","","-2,0 -5,0 0,1 5,0","-2 -7 0 5");
        eq(covered,EnumSet.allOf(Op.class));
        var random=new Random(3845);
        var operands=new SignalValue[]{SignalValue.MISSING,TRUE,FALSE,ZERO,of(-42,"W"),
                of(1,"item:a:b"),fixed(Long.MAX_VALUE,""),fixed(Long.MIN_VALUE,""),scalar(3)};
        for (var op:covered) {
            var p=program(op,"a","b","c");
            var s=State.CLEAR;
            for(int i=0;i<500;i++) {
                var next=p.evaluate(s,ref->operands[random.nextInt(operands.length)]);
                s=next.state();
                eq(s.history().size()<=SignalProgram.WINDOW,true);
                if(!next.value().ok()) eq(next.value().active(),false);
            }
        }
        System.out.println(covered.size()+" instructions, "+assertions+" signal checks");
    }
}
