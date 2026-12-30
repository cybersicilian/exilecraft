package trial;
import java.util.*;
import static trial.Mechanics.*;

/** Resolve the fitted weapon once for both loading and firing. No mutable per-player globals. */
record Loadout(Weapon base,int capacity,int reload,int delay,double spread,double recoil,
               boolean engine,boolean split,boolean automatic,boolean ballista,boolean zoom,boolean blade) {
    record Fuel(int air,int water,int heat) {
        Fuel { if(air<0 || water<0 || heat<0)throw new IllegalArgumentException("negative tank"); }
        boolean covers(Fuel cost){return air>=cost.air && water>=cost.water && heat>=cost.heat;}
    }
    record Volley(Round round,int debit,int pellets,int delay,double damage,double spread,Fuel cost) {}
    static Loadout of(Weapon w,Collection<String> parts,boolean air){
        Set<String> slots=new HashSet<>();
        for(var key:parts)if(!w.seats().containsKey(key)||!slots.add(w.seats().get(key)))
            throw new IllegalArgumentException("invalid seat "+key);
        boolean stock=parts.contains("cgs:stock"),split=parts.contains("cgs:nailgun_splitter"),
            engine=parts.contains("cgs:steam_engine"),drum=parts.contains("cgs:gatling_drum"),
            auto=parts.contains("cgs:launcher_auto"),ball=parts.contains("cgs:ballistazooka"),
            steam=engine&&w.id().equals("nailgun");
        return new Loadout(w,drum?300:auto?30:ball?1:w.capacity(),ball?(air?80:140):auto?100:w.reload(),
            ball?15:auto?2:(int)(w.delay()*(steam?2:1)*(split?2.5:1)),
            ball?1:w.spread()*(stock?.25:1)*(split?10:1)*(drum?2:1),w.recoil()*(stock?.1:1)*(steam?2:1),
            engine,split,auto,ball,parts.contains("cgs:scope"),parts.contains("cgs:big_bayonet"));
    }
    Round payload(String name){
        if(base.id().equals("launcher") && !name.equals(ballista?"cgs:spear":automatic?"cgs:rocket_small":"cgs:rocket"))return null;
        return base.rounds().stream().filter(r->r.name().equals(name)).findFirst().orElse(null);
    }
    Volley fire(String ammo,int count,Fuel fuel,boolean multi){
        var r=payload(ammo);
        if(r==null || count<base.cost() || count>capacity)return null;
        int n=split?Math.min(5,count):multi && base.id().equals("launcher") && !automatic && !ballista?Math.min(count,4):1;
        int debit=n*base.cost();
        int delay=looseDelay(ammo);
        double damage=r.damage(),spread=this.spread;
        Fuel cost=new Fuel(0,0,0),steam=new Fuel(0,5,1);
        switch(base.id()){
            case "nailgun" -> {
                cost=engine?steam:new Fuel(5,0,0);
                if(engine)damage*=2;
                if(split)damage*=.8*n;
            }
            case "gatling" -> {
                if(engine && fuel.covers(steam)){
                    cost=steam;delay=Math.max(1,delay/2);spread+=8;
                }
            }
            case "launcher" -> { if(automatic)cost=new Fuel(1,0,0);else if(ballista&&fuel.air()>=5)cost=new Fuel(5,0,0); }
            case "blazegun" -> {
                if(engine)cost=new Fuel(0,5,0);
                if(engine && multi){
                    boolean cake=ammo.equals("cgs:blaze_cake");
                    n=cake?8:6;damage=cake?3:1;spread=cake?10:15;
                    r=new Round(ammo,damage,cake?2.5:1.5,10,0,0,0,false,false,0);
                }
            }
            default -> throw new IllegalArgumentException();
        }
        return fuel.covers(cost)?new Volley(r,debit,n,delay,damage,spread,cost):null;
    }
    private int looseDelay(String ammo){return ammo.equals("cgs:blaze_cake")?Math.max(1,delay/2):delay;}
    static void check(Map<String,Weapon> guns){
        var dry=new Fuel(0,0,0);var wet=new Fuel(5,5,1);
        var nail=guns.get("nailgun");
        var plain=of(nail,List.of(),true);
        assert plain.fire("cgs:nail",40,dry,false)==null;
        assert plain.fire("cgs:nail",40,wet,false).cost.air==5;
        var split=of(nail,List.of("cgs:stock","cgs:nailgun_splitter","cgs:steam_engine"),false);
        for(int i=1;i<=40;i++){
            var v=split.fire("cgs:nail",i,wet,false);
            assert v.debit==Math.min(5,i) && Math.abs(v.damage-8*v.pellets)<1e-8 && v.delay==10 && v.spread==2.5;
            assert split.fire("cgs:nail",i,new Fuel(9,4,1),false)==null;
        }
        var gat=of(guns.get("gatling"),List.of("cgs:steam_engine","cgs:gatling_drum"),false);
        assert gat.capacity==300 && gat.fire("cgs:round_gatling_piercing",300,wet,false).round.pierce()==2;
        assert gat.fire("cgs:round_gatling",300,wet,false).delay==2 && gat.fire("cgs:round_gatling",300,dry,false).delay==5;
        var blaze=of(guns.get("blazegun"),List.of("cgs:steam_engine"),false);
        assert blaze.fire("cgs:blaze_cake",200,wet,false).delay==1 && blaze.fire("cgs:burnable",199,wet,false)==null;
        for(String k:List.of("cgs:blaze_cake","cgs:burnable")){
            var v=blaze.fire(k,200,wet,true);
            assert v.debit==200 && v.pellets==(k.endsWith("cake")?8:6) && v.round.life()==10;
            assert blaze.fire(k,200,dry,true)==null;
        }
        var launcher=guns.get("launcher");
        assert of(launcher,List.of(),false).fire("cgs:rocket",4,dry,true).pellets==4;
        var auto=of(launcher,List.of("cgs:launcher_auto","cgs:scope","cgs:big_bayonet"),true);
        assert auto.zoom && auto.blade && auto.capacity==30 && auto.reload==100 && auto.payload("cgs:rocket")==null;
        assert auto.fire("cgs:rocket_small",30,wet,true).debit==1 && auto.fire("cgs:rocket_small",1,dry,false)==null;
        for(boolean air:List.of(true,false)){
            var ball=of(launcher,List.of("cgs:ballistazooka"),air);
            assert ball.fire("cgs:spear",1,air?wet:dry,false).cost.air()==(air?5:0);
            assert ball.capacity==1 && ball.reload==(air?80:140) && ball.payload("cgs:spear").gravity();
        }
        try{of(launcher,List.of("cgs:ballistazooka","cgs:launcher_auto"),true);throw new AssertionError();}
        catch(IllegalArgumentException expected){}
        System.out.println("PASS eight fitting IDs, slot conflicts, air, steam, partial splitter, drum, launcher and ballista");
    }
}
