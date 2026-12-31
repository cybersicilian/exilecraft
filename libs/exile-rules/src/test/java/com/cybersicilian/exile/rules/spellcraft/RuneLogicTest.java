package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import java.util.function.IntSupplier;
import static com.cybersicilian.exile.rules.spellcraft.RuneLogic.Result.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneLogic.When.*;

class RuneLogicTest {
    static int tests, casts;
    static void check(Object value,Object want) {
        if(!Objects.equals(value,want)) throw new AssertionError("Check "+(tests+1)+" got "+value+" wanted "+want);
        tests++;
    }
    static IntSupplier fire=()->{casts++;return 45;};
    static IntSupplier never=()->{throw new AssertionError("unexpected cast");};
    @org.junit.jupiter.api.Test void workshopEdgesSurviveReaimAndReload() {
        for (var when : List.of(TURNING, POWERED, RESONANT, RIPE)) {
            var rune = new RuneLogic();
            var none = List.<UUID>of();
            rune.configure(when, 0, 0, true);
            check(rune.sample(4,4,true,none,30,never), IDLE);
            check(rune.sample(8,8,false,none,30,never), IDLE);
            check(rune.sample(12,12,true,none,30,never), DORMANT);
            rune.fill(60);
            check(rune.sample(16,16,true,none,30,never), IDLE);
            rune.reorient(false);
            check(rune.sample(20,20,true,none,30,()->30), FIRED);
            var saved = new RuneLogic(rune.save());
            check(saved.sample(100,100,true,none,30,never), IDLE);
            check(saved.sample(104,104,false,none,30,never), IDLE);
            saved.reorient(true);
            check(saved.sample(108,108,true,none,30,never), IDLE);
            check(saved.sample(112,112,false,none,30,never), IDLE);
            check(saved.sample(116,116,true,none,30,()->30), FIRED);
            check(saved.power(), 0);
        }
    }

    @org.junit.jupiter.api.Test void triggersPowerAndReload() {
        casts=0; tests=0;
        var l=new RuneLogic();
        var a=UUID.randomUUID();
        var b=UUID.randomUUID();
        List<UUID> empty=List.of(), near=List.of(a), group=List.of(b,a);
        check(l.sample(0,0,false,near,45,never),DORMANT);
        check(l.fill(270),270);
        check(l.sample(4,4,false,near,45,never),IDLE);
        check(l.sample(8,8,false,group,45,fire),FIRED);
        check(l.target(),b);
        check(l.power(),225);
        l=new RuneLogic(l.save());
        check(l.sample(12,12,false,group,45,never),IDLE);
        check(l.sample(16,16,false,empty,45,never),IDLE);
        check(l.sample(20,20,false,near,45,never),COOLING);
        check(l.sample(64,64,false,empty,45,never),IDLE);
        check(l.sample(68,68,false,near,45,()->0),FAILED);
        check(l.power(),225);
        l.configure(CONTACT,80,80,false);
        check(l.sample(80,80,false,near,45,fire),FIRED);
        check(l.power(),180);
        l.configure(PULSE,200,200,true);
        check(l.sample(200,200,true,empty,45,never),IDLE);
        check(l.sample(204,204,false,empty,45,never),IDLE);
        check(l.sample(208,208,true,empty,45,fire),FIRED);
        l=new RuneLogic(l.save());
        check(l.sample(408,408,true,empty,45,never),IDLE);
        l.configure(TIMER,410,410,false);
        check(l.sample(609,609,false,empty,45,never),IDLE);
        check(l.sample(610,610,false,empty,45,fire),FIRED);
        check(l.sample(2000,2000,false,empty,45,fire),FIRED);
        check(l.sample(2001,2001,false,empty,45,never),IDLE);
        l.configure(DUSK,11999,11999,false);
        check(l.sample(12000,12000,false,empty,45,fire),FIRED);
        check(l.power(),0);
        check(l.sample(12004,12004,false,empty,45,never),IDLE);
        l.configure(DAWN,23999,23999,false);
        check(l.sample(24000,24000,false,empty,45,never),DORMANT);
        check(l.fill(-1),0);
        check(l.fill(1000),450);
        check(l.sample(24001,24001,false,empty,45,never),IDLE);
        check(l.sample(48000,48000,false,empty,45,fire),FIRED);
        check(casts,7);
        check(l.sample(73000,73000,false,empty,45,never),IDLE);
        check(l.save(),new RuneLogic(l.save()).save());
        var p=new RuneLogic();
        p.fill(44);
        check(p.sample(0,0,false,near,45,never),DORMANT);
        check(p.power(),44);
        p.fill(1);
        check(p.sample(4,4,false,empty,45,never),IDLE);
        check(p.sample(8,8,false,near,45,()->{
            check(p.sample(8,8,false,group,45,never),COOLING);
            check(p.fill(20),0);
            return 45;
        }),FIRED);
        check(p.power(),0);
        check(p.request(45),45);
        p.fill(16);
        check(p.request(45),29);
        p.fill(p.request(45));
        check(p.request(45),0);
        check(p.request(-1),0);
        check(p.request(451),0);
        check(p.power(),45);
        check(p.request(25),0);
        System.out.println(tests+" checks passed for the six original triggers");
    }

    @org.junit.jupiter.api.Test void linkedAndLocalCastsShareBudgetAndCooldown() {
        var rune = new RuneLogic();
        var id = UUID.randomUUID();
        check(rune.receive(0, 45, never), DORMANT);
        rune.fill(100);
        check(rune.sample(4, 4, false, List.of(id), 45, () -> 0), FAILED);
        check(rune.target(), id);
        check(rune.receive(5, 45, () -> {
            check(rune.target(), null);
            check(rune.receive(5, 45, never), COOLING);
            return 45;
        }), FIRED);
        var loaded = new RuneLogic(rune.save());
        check(loaded.power(), 55);
        loaded.configure(PULSE, 6, 6, false);
        check(loaded.sample(7, 7, true, List.of(), 45, never), COOLING);
        check(loaded.receive(64, 45, never), COOLING);
        check(loaded.receive(65, 45, () -> 45), FIRED);
        check(loaded.power(), 10);
    }
}
