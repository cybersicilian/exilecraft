import com.cybersicilian.exile.rules.matter.WorldWeights;
import com.cybersicilian.exile.rules.matter.WorldWeights.*;
import static com.cybersicilian.exile.rules.matter.WorldWeights.Response.*;
import java.util.*;

/** Synthetic negative controls for suggestion routing only. Labels come from a fixture, never Jev. */
class Suggestions {
    static final Set<Response> OPTIONS=Set.of(INERT,COUPLE,SCATTER);
    record Example(Input x,Response y) {}
    static final class Counts {
        int correct,bad,abstain;
        void add(Response out,Response expected) {
            if (out==UNRESOLVED) abstain++;
            else if (out==expected) correct++;
            else bad++;
        }
        public String toString(){return correct+" correct, "+bad+" incorrect, "+abstain+" abstained";}
    }
    static List<Example> family(String name,int count) {
        List<Example> rows=new ArrayList<>();
        for(int i=0;i<count;i++){
            int feature=1<<(i%3);
            // A nuisance feature shared by some examples, independent of their label.
            int mask=feature | ((i%2==0)?8:0);
            rows.add(new Example(new Input(name+"/"+i,15+i,mask),List.of(INERT,COUPLE,SCATTER).get(i%3)));
        }
        return rows;
    }
    static Response nearest(List<Example> training,Input x) {
        int distance=32;
        Response best=UNRESOLVED;
        for(var e:training){
            int d=Integer.bitCount(e.x.features()^x.features());
            if(d<distance){distance=d;best=e.y;}
            else if(d==distance && best!=e.y) best=UNRESOLVED;
        }
        return best;
    }
    public static void main(String[] args){
        var training=family("training",30);
        var held=family("held-out",18);
        var shuffled=new ArrayList<>(training);
        Collections.shuffle(shuffled,new Random(44));
        var blank=new WorldWeights();
        var model=blank;
        var randomized=blank;
        for(int i=0;i<training.size();i++){
            Example e=training.get(i);
            model=model.with(List.of(e.x),e.y);
            randomized=randomized.with(List.of(e.x),shuffled.get(i).y);
        }
        var base=new Counts(); var votes=new Counts(); var control=new Counts(); var near=new Counts(); var direct=new Counts();
        for(var test:held) {
            base.add(blank.suggest(test.x,OPTIONS),test.y);
            votes.add(model.suggest(test.x,OPTIONS),test.y);
            control.add(randomized.suggest(test.x,OPTIONS),test.y);
            near.add(nearest(training,test.x),test.y);
            direct.add(model.forward(test.x),test.y);
            if(model.forward(test.x)!=UNRESOLVED)throw new AssertionError("Unauthorized response");
        }
        if(model.suggest(new Input("different-process",20,16),OPTIONS)!=UNRESOLVED)
            throw new AssertionError("Unrelated hypothesis");
        System.out.println("Blank "+base+"\nUpdated "+votes+"\nShuffled "+control+"\nNearest "+near+"\nExact "+direct);
    }
}
