package trial;
import static trial.Mechanics.*;
import static trial.Catalog.*;
import java.util.*;
public class Replay {
    public static void main(String[] ignored) {
        assert RECIPES.size()==5 && GUNS.size()==4;
        Loadout.check(GUNS);Flight.check();HitZones.check();
        for(var r:RECIPES) {
            int progress=0,used=0,spent=0;
            for(int i=0;i<r.ticks();i++) {
                int step=progress;
                for(var idle:List.of(advance(r,step,r.fe()-1,r.mb(),true,false),advance(r,step,r.fe(),r.mb()-1,true,false),
                    advance(r,step,r.fe(),r.mb(),false,false),advance(r,step,r.fe(),r.mb(),true,true)))
                    assert idle.equals(new Cycle(step,0,0,false));
                Cycle c=advance(r,step,r.fe(),r.mb(),true,false);
                progress=c.time();used+=c.fluid();spent+=c.energy();assert c.done()==(i==r.ticks()-1);
            }
            assert used==r.mb() && progress==0 && spent==r.fe()*r.ticks();
            System.out.println("PASS "+r.item()+" -> "+r.result()+" at "+used+" mB, "+spent+" FE");
        }
        for(int energy:new int[]{0,99,100,200})for(int water:new int[]{0,1,100})for(int foam:new int[]{0,1,100})
            for(boolean stop:new boolean[]{true,false})
                assert washes(stop,energy,water,foam)==(!stop&&energy>=100&&water>0&&foam>0);

        for(String dim:FIRE.disabled()) assert !FIRE.allowed(dim,false,1,false,false);
        assert !FIRE.allowed("minecraft:overworld",true,32,false,false);
        assert !FIRE.allowed("minecraft:overworld",false,97,false,false);
        assert FIRE.allowed("minecraft:overworld",false,96,false,false);
        for(boolean ground:List.of(true,false)) {
            var p=Phase.SMOLDER;
            for(int i=0;i<3;i++) p=next(p,ground,false,90,FIRE.collapse());
            assert p==(ground?Phase.GREEN:Phase.CHAR);
        }
        assert next(Phase.SMOLDER,false,false,9,FIRE.collapse())==Phase.COLLAPSE;
        assert next(Phase.SMOLDER,false,true,0,FIRE.collapse())==Phase.CHAR;
        System.out.println("PASS scrubber interlocks and fire stages, exclusions, boundary, rain and collapse");
        for(var g:GUNS.values()) {
            assert g.load(g.capacity()-1,100)==1;
            for(var r:g.rounds()) {
                assert g.fire(r.name(),g.cost(),false,false)==r;
                assert g.fire(r.name(),g.cost()-1,false,false)==null;
                assert g.fire(r.name(),g.cost(),true,false)==null;
                assert g.fire(r.name(),g.cost(),false,true)==null;
            }
            assert g.fire("minecraft:dirt",g.capacity(),false,false)==null;
            for(String a:g.seats().keySet()) {
                assert g.accepts(List.of(),a);
                for(String b:g.seats().keySet()) assert g.accepts(List.of(a),b)!=g.seats().get(a).equals(g.seats().get(b));
            }
            System.out.println("PASS "+g.id()+", "+g.rounds().size()+" payloads, "+g.seats().size()+" fittings");
        }
    }
}
