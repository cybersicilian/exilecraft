import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;

class CheckSamples extends Fixture {
    static final ThreadMXBean stats=ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    static boolean enabled;
    static void check(int count,int bits,int retries,String mode){
        side=bits;stride=retries;attempt=0;
        var store=new RegistryStore(count);
        Builtins.BLOCK=mode.equals("other")?new RegistryStore(10):store;
        store.frozen=!mode.equals("mutable");
        platform=mode.equals("subclass")?new Delegate(store){}:new Delegate(store);
        calls.add(mode);
        int start=calls.size();
        long bytes=stats.getCurrentThreadAllocatedBytes();
        Output result=Factory.make();
        bytes=stats.getCurrentThreadAllocatedBytes()-bytes;
        int draws=(bits/4)*(bits/4)*(bits/4);
        assert attempt==draws*retries;
        assert result.blocks().size()==draws;
        assert calls.size()-start==3*attempt;
        assert store.lists==(enabled&&mode.equals("frozen")?1:2*attempt):store.lists;
        calls.add("returned "+result.blocks());
        if(count>50000)System.out.println("draws="+attempt+" registry="+count+" copies="+store.lists+" bytes="+bytes);
        int before=store.lists;
        Sampler.getRandomSupportedInformation(Rng.createNewThreadLocalInstance());
        assert store.lists-before==retries*2;
    }
    static void failure(){
        var store=new RegistryStore(17);
        Builtins.BLOCK=store;platform=new Delegate(store);attempt=0;stride=1;fail=true;
        try{Factory.make();throw new AssertionError();}catch(IllegalStateException expected){
            assert expected.getMessage().equals("fixture failure");
        }finally{fail=false;}
        int n=store.lists;
        Sampler.getRandomSupportedInformation(Rng.createNewThreadLocalInstance());
        assert store.lists-n==2;
    }
    static void lifetime()throws Exception{
        var store=new RegistryStore(8);
        Builtins.BLOCK=store;
        var delegate=new Delegate(store);
        var read=(java.util.function.Supplier<Collection<?>>)()->Samples.values(delegate,ignored->delegate.getValues());
        Samples.duringDefault(()->{
            var first=read.get();
            assert first==read.get();
            var inner=Samples.duringDefault(read);
            assert inner!=first && first==read.get();
            assert java.util.concurrent.CompletableFuture.supplyAsync(read).join()!=first;
            store.frozen=false;
            var replacement=new Block(new State(37));
            store.blocks.set(0,replacement);
            var changed=read.get();
            assert first!=changed && changed.iterator().next()==replacement;
            store.frozen=true;
            var after=read.get();
            assert first!=after && after.iterator().next()==replacement;
            store.blocks.add(new Block(new State(9)));
            assert read.get().size()==9;
            return first;
        });
        assert read.get()!=read.get();
        var other=new Delegate(store);
        Samples.duringDefault(()->{
            var a=read.get();
            var b=Samples.values(other,x->other.getValues());
            assert a!=b && b!=read.get();
            try {
                Samples.duringDefault(()->{throw new IllegalArgumentException("nested");});
                throw new AssertionError();
            } catch (IllegalArgumentException expected) {
                assert expected.getMessage().equals("nested");
            }
            assert read.get()==read.get();
            return null;
        });
        Samples.duringDefault(()->{
            var a=Samples.values(delegate,x->new ArrayList<>(store.blocks));
            var b=Samples.values(delegate,x->new ArrayList<>(store.blocks));
            assert a!=b;
            return null;
        });
    }
    public static void main(String... args)throws Exception{
        enabled=args[0].equals("on");
        for(String mode:List.of("frozen","mutable","other","subclass"))for(int r:new int[]{1,3,7})check(31,8,r,mode);
        check(1,4,1,"frozen");
        check(97,16,2,"mutable");
        failure();
        if(enabled)lifetime();
        System.clearProperty("exilecraft.traceChiselSamples");
        check(200,16,2,"frozen");
        check(51697,16,1,"frozen");
        check(51697,16,3,"frozen");
        Files.write(Path.of(args[0]+".trace"),calls);
        System.out.println("PASS lookup counts, guards and factory cleanup "+args[0]);
    }
}
