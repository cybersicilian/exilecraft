package io.github.stainlessstasis.manifold.kind;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What a kind of component costs to run, from {@code data/<ns>/manifold/machine_kind/<id>.json}; the id is the
 * component's type (a machine's {@code machineType}, a generator's type, a producer block's id). A mod joins the engine
 * with a file, not code (docs/simulation-engine.md, "Components from data").
 *
 * @param powerW             watts the component reserves on its power network while placed and linked
 * @param pollutionPerMinute air units per minute of running, into the pack's air model (Exile Core), negative scrubs
 */
public record MachineKind(double powerW, double pollutionPerMinute) {
    /** A type with no file: free to run and clean. */
    public static final MachineKind NONE = new MachineKind(0, 0);

    public static final Codec<MachineKind> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.doubleRange(0, Double.MAX_VALUE).optionalFieldOf("power_w", 0d).forGetter(MachineKind::powerW),
            Codec.DOUBLE.optionalFieldOf("pollution_per_minute", 0d).forGetter(MachineKind::pollutionPerMinute)
    ).apply(i, MachineKind::new));
}
