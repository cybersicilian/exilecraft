package com.cybersicilian.exile_tinkers.artefact;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.artefact.ArtefactSpecs;
import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.PlanSource;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.prefab.LegendaryLoot;
import com.cybersicilian.exile_tinkers.prefab.PrefabPlans;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Exile Tinkers' side of Artefacts (#2485, Exile Core's {@code artefact} package):
 *
 * <ul>
 *   <li>A crafted Artefact is a prefab plan an Artefact spec names ({@code "source": "craft", "plan": ...}). It sits on
 *       the assembly bench like any prefab and takes the quality system's grade from the fit; the joint locks only
 *       while the Artefact is unmade, and the bench claims it as it comes off. Once made, the plan still shows, but
 *       the bench refuses it.</li>
 *   <li>A found or bought one is built of random materials and graded as a legendary ({@link LegendaryLoot#grade}).</li>
 *   <li>The mark is also kept in the tool's persistent data, which outlives a rebuild at the Tinker Station.</li>
 * </ul>
 */
public final class ArtefactPlans implements PlanSource {
    public static final ArtefactPlans INSTANCE = new ArtefactPlans();
    private static final ResourceLocation KEY = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "artefact");

    private ArtefactPlans() {}

    public static void register() {
        ToolPlans.register(INSTANCE);
        ToolPlans.register(new HeirloomPlans());
        Artefacts.finisher(ArtefactPlans::finishFound);
        Artefacts.store(new PersistentStore());
        ArtifactAdapter.register();
    }

    @Override
    public List<Plan> plans(Level level, List<ItemStack> laid) {
        List<Plan> out = new ArrayList<>();
        for (PrefabPlans.Spec spec : PrefabPlans.INSTANCE.specs()) {
            Optional<ArtefactSpecs.Spec> artefact = ArtefactSpecs.INSTANCE.craftedBy(spec.id());
            if (artefact.isEmpty()) continue;
            PrefabPlans.match(spec, laid).ifPresent(p -> out.add(new ArtefactPlan(artefact.get(), p, level.getServer())));
        }
        return out;
    }

    @Override
    public boolean lays(ItemStack stack) {
        return false;   // the prefab plans already lay their fittings
    }

    /** A crafted Artefact: the prefab, graded by the fit, claimed as the joint locks. */
    record ArtefactPlan(ArtefactSpecs.Spec artefact, PrefabPlans.PrefabPlan inner, @Nullable MinecraftServer server)
            implements Plan {
        @Override public ResourceLocation id() { return inner.id(); }
        @Override public Item output() { return inner.output(); }
        @Override public List<ItemStack> ordered() { return inner.ordered(); }
        @Override public Skill skill() { return inner.skill(); }
        @Override public ItemStack build() { return inner.build(); }

        /** Empty (the bench refuses) if the Artefact already exists; else the graded piece, now the only one. */
        @Override
        public ItemStack finish(ForgeQuality fit) {
            if (server == null || !Artefacts.available(server, artefact.id())) return ItemStack.EMPTY;
            ItemStack piece = inner.finish(fit);
            if (piece.isEmpty() || !Artefacts.claim(server, artefact.id(), piece, null)) return ItemStack.EMPTY;
            return piece;
        }
    }

    /** A bare Tinkers item becomes a random-material tool graded as a legendary; anything else passes through. */
    private static ItemStack finishFound(ItemStack stack) {
        if (!(stack.getItem() instanceof IModifiable modifiable) || ToolStack.isInitialized(stack)) return stack;
        ItemStack built = ToolBuildHandler.buildToolRandomMaterials(modifiable, RandomSource.create()).createStack();
        return LegendaryLoot.grade(built, RandomSource.create());
    }

    /** The mark as {@code "<id>|<token>"} (or {@code "<id>|"} pending) in the tool's persistent data. */
    private static final class PersistentStore implements Artefacts.MarkStore {
        @Override
        public Optional<Artefacts.Mark> read(ItemStack stack) {
            if (!ToolStack.isInitialized(stack)) return Optional.empty();
            String raw = ToolStack.from(stack).getPersistentData().getString(KEY);
            int bar = raw.indexOf('|');
            if (bar < 0) return Optional.empty();
            ResourceLocation id = ResourceLocation.tryParse(raw.substring(0, bar));
            if (id == null) return Optional.empty();
            String token = raw.substring(bar + 1);
            try {
                return Optional.of(new Artefacts.Mark(id, token.isEmpty() ? Optional.empty() : Optional.of(UUID.fromString(token))));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }

        @Override
        public void write(ItemStack stack, @Nullable Artefacts.Mark mark) {
            if (!ToolStack.isInitialized(stack)) return;
            ToolStack tool = ToolStack.from(stack);
            if (mark == null) tool.getPersistentData().remove(KEY);
            else tool.getPersistentData().putString(KEY, mark.id() + "|" + mark.token().map(UUID::toString).orElse(""));
            tool.updateStack(stack);
        }
    }
}
