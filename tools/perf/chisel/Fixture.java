import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Stream;

interface Frozen { boolean exile$sampleRegistryFrozen(); }
interface Access { Store exile$sampleRegistry(); }
interface Store {
    int size();
    Stream<Block> stream();
}
class RegistryStore implements Store, Frozen {
    boolean frozen=true;
    final List<Block> blocks=new ArrayList<>();
    int lists;
    RegistryStore(int n){
        for(int i=0;i<n;i++)blocks.add(new Block(new State(i)));
    }
    public int size(){return blocks.size();}
    public Stream<Block> stream(){lists++;return blocks.stream();}
    public boolean exile$sampleRegistryFrozen(){return frozen;}
}
class Builtins {static Store BLOCK;}
interface Platform {Collection<Block> getValues();}
class Delegate implements Platform, Access {
    final Store delegate;
    Delegate(Store s){delegate=s;}
    public Store exile$sampleRegistry(){return delegate;}
    // Replaced with the actual Scena method.
    public Collection<Block> getValues(){throw new AssertionError();}
}
interface Manager {
    Platform getBlockRegistry();
    static Manager getInstance(){return ()->Fixture.platform;}
}
record State(int id) {}
record Block(State defaultBlockState) {}
record Info(State state,Optional<Integer> variant) {}
interface Variants {
    Optional<Integer> getStateVariant(State state,Optional<Integer> v);
    static Variants getInstance(){return (s,v)->{
        assert v.isEmpty();
        Fixture.calls.add("variant "+s.id());
        return Optional.of(s.id()^Fixture.attempt);
    };}
}
interface Eligibility {
    boolean canBeChiseled(Info i);
    static Eligibility getInstance(){return i->{
        Fixture.calls.add("eligible "+i);
        if(Fixture.fail)throw new IllegalStateException("fixture failure");
        return ++Fixture.attempt%Fixture.stride==0;
    };}
}
interface Rng {
    int nextInt(int limit);
    static Rng createNewThreadLocalInstance(){
        var random=new Random(721);
        return limit->{
            int index=random.nextInt(limit);
            Fixture.calls.add("draw "+index+"/"+limit);
            return index;
        };
    }
}
class Entry {
    static Entry current(){return new Entry();}
    int getBitsPerBlockSide(){return Fixture.side;}
}
record Output(List<Info> blocks) {}
class Sampler {
    static Info getRandomSupportedInformation(Rng r){throw new AssertionError();}
}
class Factory {
    static Output make(){throw new AssertionError();}
}
class Samples {
    static <T> T duringDefault(Supplier<T> factory){throw new AssertionError();}
    static Collection<?> values(Object d, Operation<Collection<?>> original){throw new AssertionError();}
}
class Fixture {
    static final List<String> calls=new ArrayList<>();
    static Platform platform;
    static int side, stride, attempt;
    static boolean fail;
}
