package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.adapter.ForeignLines;
import io.github.stainlessstasis.manifold.rules.ClockSettings;
import net.neoforged.neoforge.common.ModConfigSpec;

public class ManifoldConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue BELTS_DROP_ITEMS = BUILDER
            .comment("Whether belts should drop their items when broken")
            .define("beltsDropItems", true);

    public static final ModConfigSpec.BooleanValue POWER_REQUIRED = BUILDER
            .comment("Whether power-consuming factory components need to be connected to a satisfied power network to operate")
            .define("powerRequired", true);

    // The measured clock (docs/simulation-engine.md, "Performance"; #1143).
    public static final ModConfigSpec.IntValue MEASURED_STEP_TICKS = BUILDER
            .comment("Ticks a factory component in an unloaded chunk covers per step")
            .defineInRange("measuredStepTicks", ClockSettings.DEFAULT.stepTicks(), 1, 200);

    public static final ModConfigSpec.DoubleValue MEASURED_BUDGET_MS = BUILDER
            .comment("Milliseconds of each server tick the measured clock may spend; the rest of its steps wait a tick")
            .defineInRange("measuredBudgetMs", ClockSettings.DEFAULT.budgetNanos() / 1e6, 0.0, 50.0);

    public static final ModConfigSpec.IntValue MAX_CATCH_UP_STEPS = BUILDER
            .comment("The most steps one late measured step may cover; time owed beyond it is dropped (time dilation)")
            .defineInRange("maxCatchUpSteps", ClockSettings.DEFAULT.maxCatchUpSteps(), 1, 100);

    // Adapters for other mods' machines (#1144).
    public static final ModConfigSpec.IntValue ADAPTER_LINE_RADIUS = BUILDER
            .comment("Blocks (on every axis) within which the engine's edges that other mods' machines use count as one line")
            .defineInRange("adapterLineRadius", ForeignLines.DEFAULT_LINE_RADIUS, 1, 32);

    static final ModConfigSpec SPEC = BUILDER.build();

    public static int adapterLineRadius() {
        return SPEC.isLoaded() ? ADAPTER_LINE_RADIUS.get() : ForeignLines.DEFAULT_LINE_RADIUS;
    }

    /** The measured clock's settings, or the defaults before the config has loaded (JUnit, early ticks). */
    public static ClockSettings clockSettings() {
        if (!SPEC.isLoaded()) return ClockSettings.DEFAULT;
        return new ClockSettings(MEASURED_STEP_TICKS.get(), Math.round(MEASURED_BUDGET_MS.get() * 1e6),
                MAX_CATCH_UP_STEPS.get());
    }
}
