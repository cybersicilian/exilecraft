package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile.rules.multiblock.plan.StockPalette;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import java.util.Optional;
import java.util.function.ToIntFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * A drawing is a reference to an approved alternative, never another machine ID.
 * The server resolves it again on every order. A removed profile fails closed.
 */
public final class FrameDrawings {
    private FrameDrawings() {}
    private static final String DRAWINGS = "exile_framed";
    public static boolean modular(ResourceLocation ref) { return DRAWINGS.equals(ref.getNamespace()); }

    public static ResourceLocation framed(ResourceLocation id) {
        return ResourceLocation.fromNamespaceAndPath(DRAWINGS, id.getNamespace() + "/" + id.getPath());
    }

    public static ResourceLocation original(ResourceLocation ref) {
        if (!modular(ref)) return ref;
        int slash = ref.getPath().indexOf('/');
        if (slash <= 0 || slash + 1 == ref.getPath().length()) return ref;
        var id = ResourceLocation.tryBuild(ref.getPath().substring(0,slash), ref.getPath().substring(slash+1));
        return id == null || modular(id) ? ref : id;
    }

    /** Preserve the authored progression, upgrades and working blocks, including after a data reload. */
    public static Optional<MultiblockDefinition> resolve(ResourceLocation ref) {
        if (RetrofitPlans.is(ref)) return RetrofitPlans.definition(ref);
        if (!modular(ref)) return MultiblockTable.INSTANCE.get(ref);
        var id = original(ref);
        if (modular(id)) return Optional.empty();
        return MultiblockTable.INSTANCE.get(id).flatMap(FrameDrawings::alternative);
    }

    public static Optional<MultiblockDefinition> alternative(MultiblockDefinition base) {
        if (modular(base.id()) || !FrameBenefits.structural(base.id())) return Optional.empty();
        var spec = FormTable.INSTANCE.get(base.id());
        var body = spec.isPresent() ? FramePlans.alternative(base, spec.get()) : SiteFrames.variant(base.id());
        if (body == null || !body.id().equals(base.id())) return Optional.empty();
        return Optional.of(new MultiblockDefinition(framed(base.id()), body.pattern(), body.recheckTicks(),
                body.properties(), body.upgrades(), body.act()));
    }

    static InterfacePlan profile(ResourceLocation ref) {
        if (RetrofitPlans.is(ref)) return RetrofitPlans.profile(ref);
        if (!modular(ref)) return null;
        var id = original(ref);
        var spec = FormTable.INSTANCE.get(id);
        return spec.isPresent() ? FramePlans.get(id,spec.get()) : SiteFrames.plan(id);
    }

    public static BlockPlan allocate(MultiblockDefinition def, BlockPlan plan, ToIntFunction<String> carried) {
        var drawing = profile(def.id());
        if (drawing == null) return plan;
        char symbol = drawing.frame().charAt(0);
        var options = def.pattern().keys().get(symbol);
        if (options == null || options.isEmpty() || !options.stream().allMatch(FrameDrawings::frame)) return plan;
        return StockPalette.allocate(plan, symbol, options.stream().map(BlockMatcher::value).toList(), carried);
    }

    private static boolean frame(BlockMatcher m) {
        if (m.kind() != BlockMatcher.Kind.EXACT) return false;
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(m.value())) instanceof MachineFrame;
    }
}
