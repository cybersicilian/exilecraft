package com.cybersicilian.exile.rules.matter;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.judge.Json;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static com.cybersicilian.exile.rules.matter.WorldWeights.*;
import static com.cybersicilian.exile.rules.matter.WorldWeights.Response.*;

/** One instance per world, owned by the server thread. No deferred world or inventory callbacks. */
public final class Discovery {
    public enum Finding { PROPERTY, INTERACTION, SUBSTANCE, INVENTION, TECHNIQUE, EXTENSION }
    private final Map<Trial,Finding> findings=new HashMap<>();
    public Optional<Finding> finding(Trial t) { return Optional.ofNullable(findings.get(t)); }

    public enum Process {
        LAB(Set.of(STABLE, UNSTABLE, INERT),
                "Repeated bench trial. STABLE accepts just the candidate specimen, UNSTABLE loses cohesion, INERT leaves the inputs separate. "
                +"Ve is a proposed trace in End stock. Q lines are candidate derivatives of Ve and one seed, with spent residue. Rule on this line alone. No new energy, powers, native goods or exclusive jobs."),
        CONTACT(Set.of(INERT, SCATTER, COUPLE),
                "100 pulse units. 60 thermal loss. Remaining 40 dissipate (INERT), scatter as light (SCATTER) or excite aligned crystal (COUPLE). No stored power."),
        BOND(Set.of(STABLE, UNSTABLE),
                "One existing metal head and one ceramic or glass facing cold pressed into a wear surface. STABLE if it can hold, UNSTABLE if it fails. No signature capabilities.");
        final Set<Response> choices;
        final String terms;
        Process(Set<Response> choices,String terms) { this.choices=choices; this.terms=terms; }
    }

    public record Trial(Process process, Input input) {
        public Trial {
            if (!input.context().startsWith("v1/"+process+"/")) throw new IllegalArgumentException("Wrong scope");
        }
    }
    public enum Status { UNKNOWN, PENDING, UNAVAILABLE, REVIEW, APPROVED, FULL, REPEAT }
    public record Reading(Response result, Response hypothesis, Status status) {}
    private static final int VERSION=1, QUEUE=128, MAX_FLIGHT=4;
    private final Map<Trial,Response> evidence = new LinkedHashMap<>();
    private final Map<Trial,Status> pending = new LinkedHashMap<>();
    private final Map<Trial,Object> active = new HashMap<>();

    // The first incidental observation can open a line of research. After that, changing room
    // conditions needs a deliberate trial. Derive this index from evidence, never from predictions.
    private final Set<String> established=new HashSet<>();
    private static String family(Trial t) {
        String key=t.input.context();
        int climate=key.lastIndexOf("/gameHumidityPct=");
        return climate<0?key:key.substring(0,climate);
    }
    private WorldWeights model = new WorldWeights();
    private final Runnable dirty;

    public Discovery(Runnable dirty) { this.dirty=dirty; }

    public Reading read(Trial trial) {
        Response raw=model.forward(trial.input);
        Response proposed=model.suggest(trial.input,trial.process.choices);
        if (raw!=UNRESOLVED && evidence.get(trial)==raw)
            return new Reading(raw,proposed,Status.APPROVED);
        return new Reading(UNRESOLVED,proposed,pending.getOrDefault(trial,Status.UNKNOWN));
    }

    /** Always return the pre-request outcome, including with a synchronous cached answer.
     * A fresh deliberate experiment can retry an outage. Passive events never retry paid requests. */
    public Reading observe(Trial trial, boolean controlled, JudgeService judge, Executor server) {
        Reading before=read(trial);
        if (before.status==Status.APPROVED || before.status==Status.REVIEW || active.containsKey(trial)
                || (!controlled && pending.containsKey(trial))) return before;
        if (!controlled && (established.contains(family(trial))
                || active.keySet().stream().anyMatch(t->family(t).equals(family(trial))))) return before;
        if (model.size()>=LIMIT || (!pending.containsKey(trial) && pending.size()>=QUEUE))
            return new Reading(UNRESOLVED,before.hypothesis,Status.FULL);
        // Require a second controlled exposure at this exact point before requesting a lab ruling.
        if (trial.process==Process.LAB && before.status==Status.UNKNOWN) {
            pending.put(trial,Status.REPEAT);
            dirty.run();
            return read(trial);
        }
        pending.put(trial,Status.UNAVAILABLE);
        dirty.run();
        if (active.size()>=MAX_FLIGHT || judge==null) return read(trial);
        try {
            if (judge.checksRemaining()<=0) return read(trial);
        } catch (RuntimeException unavailable) {
            return read(trial);
        }
        Object token=new Object();
        active.put(trial,token);
        pending.put(trial,Status.PENDING);
        Set<String> choices=new TreeSet<>(Set.of("INSUFFICIENT","CONTRADICTION","UNSUPPORTED"));
        trial.process.choices.forEach(v -> choices.add(v.name()));
        String summary="{\"case\":"+Json.quote(trial.input.context())+",\"celsius\":"+trial.input.degree()
                +",\"constraints\":"+Json.quote(trial.process.terms)+",\"hypothesis\":"
                +Json.quote(before.hypothesis.name())+"}";
        try {
            Map<String,Set<String>> schema=new TreeMap<>();
            schema.put("response",Set.copyOf(choices));
            if (trial.process==Process.LAB) {
                Set<String> kinds=new TreeSet<>(Set.of("INSUFFICIENT","CONTRADICTION"));
                for (var kind:Finding.values()) kinds.add(kind.name());
                schema.put("finding",Set.copyOf(kinds));
            }
            judge.ask("material_interaction_v1",summary,Map.copyOf(schema))
                    .copy().completeOnTimeout(Optional.empty(),60,TimeUnit.SECONDS)
                    .whenCompleteAsync((answer,error) -> finish(trial,token,
                            error==null && answer!=null ? answer.orElse(Map.of()) : Map.of()),server);
        } catch (RuntimeException offline) {
            finish(trial,token,Map.of());
        }
        Status status=pending.getOrDefault(trial,Status.PENDING);
        return new Reading(UNRESOLVED,before.hypothesis,status);
    }

    private void finish(Trial t,Object token,Map<String,String> answer) {
        if (!active.remove(t,token)) return;
        dirty.run();
        pending.put(t,Status.UNAVAILABLE);
        if (answer.size()!=(t.process==Process.LAB?2:1) || answer.get("response")==null) return;
        Finding kind=null;
        if (t.process==Process.LAB) {
            String label=answer.getOrDefault("finding","");
            if ("CONTRADICTION".equals(label)) { pending.put(t,Status.REVIEW); return; }
            if (!"INSUFFICIENT".equals(label)) {
                for (var f:Finding.values()) if (f.name().equals(label)) kind=f;
                if (kind==null) return;
            }
        }
        String value=answer.get("response");
        if (value.equals("UNSUPPORTED") || value.equals("CONTRADICTION")) {
            pending.put(t,Status.REVIEW);
            return;
        }
        if (t.process==Process.LAB && kind==null) return;
        for (Response r:t.process.choices) if (r.name().equals(value)) {
            if (model.size()>=LIMIT) return;
            WorldWeights next=model.with(List.of(t.input),r);
            if (next.forward(t.input)!=r) { pending.put(t,Status.REVIEW); return; }
            evidence.put(t,r);
            if (kind!=null) findings.put(t,kind);
            established.add(family(t));
            model=next;
            pending.remove(t);
            return;
        }
    }

    public int revision() { return evidence.size(); }

    /** Unpublish the most recent observation. Never refund a spent event or apply it again. */
    public boolean rollback() {
        if (evidence.isEmpty()) return false;
        active.clear();
        pending.replaceAll((t,s)->s==Status.PENDING ? Status.UNAVAILABLE : s);
        Trial last=new ArrayList<>(evidence.keySet()).getLast();
        evidence.remove(last);
        findings.remove(last);
        established.clear();
        evidence.keySet().forEach(t->established.add(family(t)));
        model=model.without(model.size()-1);
        if (pending.size()<QUEUE) pending.put(last,Status.UNAVAILABLE);
        dirty.run();
        return true;
    }

    public byte[] weights() { return model.save(); }

    private static void write(DataOutputStream out,Trial t,String value) throws IOException {
        out.writeUTF(t.process.name());
        out.writeUTF(t.input.context());
        out.writeInt(t.input.degree());
        out.writeInt(t.input.features());
        out.writeUTF(value);
    }
    public byte[] journal() {
        try {
            var buffer=new ByteArrayOutputStream();
            var out=new DataOutputStream(buffer);
            out.writeInt(VERSION);
            out.writeInt(evidence.size());
            for (var e:evidence.entrySet()) {
                write(out,e.getKey(),e.getValue().name());
                if (e.getKey().process==Process.LAB) out.writeUTF(findings.get(e.getKey()).name());
            }
            out.writeInt(pending.size());
            for (var e:pending.entrySet()) write(out,e.getKey(),e.getValue().name());
            return buffer.toByteArray();
        } catch (IOException impossible) { throw new UncheckedIOException(impossible); }
    }

    private static Trial trial(DataInputStream in) throws IOException {
        return new Trial(Process.valueOf(in.readUTF()),new Input(in.readUTF(),in.readInt(),in.readInt()));
    }

    public static Discovery restore(byte[] weights,byte[] journal,Runnable dirty) throws IOException {
        Discovery d=new Discovery(dirty);
        d.model=WorldWeights.load(weights);
        var in=new DataInputStream(new ByteArrayInputStream(journal));
        if (in.readInt()!=VERSION || in.readInt()!=d.model.size()) throw new IOException("Wrong revision");
        try {
            WorldWeights verified=new WorldWeights();
            for (int i=0;i<d.model.size();i++) {
                Trial t=trial(in);
                Response r=Response.valueOf(in.readUTF());
                if (t.process==Process.LAB) d.findings.put(t,Finding.valueOf(in.readUTF()));
                if (!t.process.choices.contains(r) || d.evidence.put(t,r)!=null || d.model.forward(t.input)!=r)
                    throw new IOException("Incompatible material evidence");
                d.established.add(family(t));
                verified=verified.with(List.of(t.input),r);
            }
            if (!Arrays.equals(weights,verified.save())) throw new IOException("Detector order or scope changed");
            int count=in.readInt();
            if (count<0 || count>QUEUE) throw new IOException("Invalid backlog");
            for (int i=0;i<count;i++) {
                Trial t=trial(in);
                Status s=Status.valueOf(in.readUTF());
                if (d.evidence.containsKey(t) || d.pending.put(t,s==Status.REVIEW || s==Status.REPEAT?s:Status.UNAVAILABLE)!=null)
                    throw new IOException("Duplicate trial");
            }
            if (in.available()!=0) throw new IOException("Trailing evidence");
            return d;
        } catch (IllegalArgumentException invalid) { throw new IOException(invalid); }
    }
}
