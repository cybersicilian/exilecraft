import com.cybersicilian.exile.rules.matter.WorldWeights;
import com.cybersicilian.exile.rules.matter.WorldWeights.*;
import java.util.*;
import java.util.function.Function;

class Measure {
    static volatile int sink;
    static long run(List<Input> keys, Function<Input, Response> method) {
        int n=0;
        long t=System.nanoTime();
        for (int i=0;i<10000;i++) n+=method.apply(keys.get(i%keys.size())).ordinal();
        sink=n;
        return (System.nanoTime()-t)/10000;
    }
    public static void main(String[] args) throws Exception {
        for (int size:new int[]{1,128,1024}) {
            var refs=new LinkedHashMap<Input,Response>();
            var model=new WorldWeights();
            for (int i=0;i<size;i++) {
                var k=new Input("v1/CONTACT/fixture"+i+"/crystal/aligned/100",20,1<<(i%3));
                var y=List.of(Response.SCATTER,Response.COUPLE,Response.INERT).get(i%3);
                model=model.with(List.of(k),y);
                refs.put(k,y);
            }
            var restored=WorldWeights.load(model.save());
            var keys=new ArrayList<Input>();
            for (var key:refs.keySet()) {
                var copy=new Input(new String(key.context()),20,key.features());
                if(restored.forward(copy)!=refs.get(copy) || restored.forward(copy.at(21))!=Response.UNRESOLVED)
                    throw new AssertionError();
                keys.add(copy);
            }
            Collections.shuffle(keys,new Random(11));
            run(keys,refs::get);run(keys,restored::forward);
            long[] a=new long[5], b=new long[5];
            for(int i=0;i<5;i++){
                a[i]=run(keys,refs::get);
                int baseline=sink;
                b[i]=run(keys,restored::forward);
                if(sink!=baseline)throw new AssertionError();
            }
            Arrays.sort(a); Arrays.sort(b);
            System.out.printf("%d units %d bytes. median direct %d ns model %d ns. %d hit and %d holdout checks passed.%n",size,model.save().length,a[2],b[2],size,size);
        }
    }
}
