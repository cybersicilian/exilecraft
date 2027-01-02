package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.SignalValue;
import com.cybersicilian.exile_core.wiring.SignalCircuit;
import java.util.Arrays;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import static com.cybersicilian.exile.rules.wiring.SignalProgram.*;

/** One physical controller. Volatile commands are never trusted across a reload. */
final class SignalPlate {
    final SignalProgram program;
    private State memory=State.CLEAR;
    private SignalValue current=SignalValue.STARTING;
    private long sampled=Long.MIN_VALUE;
    private boolean invalid;
    private SignalCircuit.Sample currentWire, nextWire;

    SignalPlate(SignalProgram program) { this.program=program; }
    SignalValue value(long tick) {
        if (invalid) return SignalValue.error(SignalValue.Fault.INVALID);
        if (currentWire!=null && currentWire.severed()) return SignalValue.error(SignalValue.Fault.DISCONNECTED);
        return sampled==Long.MIN_VALUE || tick<sampled || tick-sampled>PERIOD?SignalValue.STARTING:current;
    }

    SignalCircuit.Source source(FormedMasterBlockEntity master,FormedPartBlockEntity part,Direction face) {
        // A raw measurement has one physical origin, independent of how many taps expose it.
        boolean direct=program.op()==Op.READ && program.a().startsWith("@");
        String field=direct?program.a():face.getName();
        if (field.startsWith("@stock/")) field="@output/"+field.substring(7);
        return new SignalCircuit.Source(direct?master.controllerPos():part.getBlockPos(),
                field,program.output(),value(master.level().getGameTime()));
    }

    Step evaluate(InstrumentReadings local,ServerLevel level,FormedPartBlockEntity part,Direction face) {
        return step(local==null ? null:local::read,level,part,face);
    }

    Step step(java.util.function.Function<String,SignalValue> local,ServerLevel level,
              FormedPartBlockEntity part,Direction face) {
        nextWire=null;
        if (invalid || local==null) return new Step(memory,SignalValue.MISSING);
        return program.evaluate(memory,ref->{
            if (ref.startsWith("@")) return local.apply(ref);
            if (nextWire==null) nextWire=SignalCircuit.sample(level,part.getBlockPos(),face);
            return nextWire.value(ref);
        });
    }

    boolean commit(long now,Step result,FormedPartBlockEntity part) {
        if (!memory.equals(result.state())) {
            memory=result.state();
            part.setChanged();
        }
        boolean changed=!current.equals(result.value());
        currentWire=nextWire;
        nextWire=null;
        current=result.value();
        sampled=now;
        return changed;
    }

    static CompoundTag configuration(SignalProgram p) {
        var tag=new CompoundTag();
        tag.putString("op",p.op().name());
        tag.putString("a",p.a());
        tag.putString("b",p.b());
        tag.putString("c",p.c());
        tag.putString("out",p.output());
        tag.putString("target",p.target().name());
        return tag;
    }

    static SignalProgram parse(CompoundTag tag) {
        return new SignalProgram(Op.valueOf(tag.getString("op")),tag.getString("a"),tag.getString("b"),
                tag.getString("c"),tag.getString("out"),Target.valueOf(tag.getString("target")));
    }

    private static CompoundTag sample(SignalValue v) {
        var data=new CompoundTag();
        if (v.ok()) {
            data.putLong("value",v.milli());
            data.putString("unit",v.unit());
        }
        return data;
    }

    private static SignalValue sample(CompoundTag tag) {
        return tag.contains("value",net.minecraft.nbt.Tag.TAG_LONG)
                ? SignalValue.fixed(tag.getLong("value"),tag.getString("unit")):SignalValue.MISSING;
    }

    CompoundTag save() {
        var tag=configuration(program);
        if (invalid) tag.putBoolean("invalid",true);
        tag.put("previous",sample(memory.previous()));
        tag.put("held",sample(memory.held()));
        tag.putLong("count",memory.count());
        tag.putLongArray("history",memory.history());
        return tag;
    }

    static SignalPlate restore(CompoundTag tag) {
        try {
            var p=new SignalPlate(parse(tag));
            var history=tag.getLongArray("history");
            long count=tag.getLong("count");
            if (history.length>WINDOW || count>Long.MAX_VALUE/SignalValue.SCALE || tag.getBoolean("invalid"))
                throw new IllegalArgumentException();
            var previous=sample(tag.getCompound("previous"));
            if (SignalValue.FLAG.equals(previous.unit()))
                for (long value:history) if (value!=0 && value!=SignalValue.SCALE) throw new IllegalArgumentException();
            p.memory=new State(previous,sample(tag.getCompound("held")),count,
                    Arrays.stream(history).boxed().toList());
            return p;
        } catch (IllegalArgumentException ex) {
            // Keep the plate removable and visible. An invalid command may not grant permission.
            var p=new SignalPlate(DEFAULT);
            p.invalid=true;
            return p;
        }
    }

    boolean invalid() { return invalid; }
}
