package com.cybersicilian.exile_tinkers.artefact;

import com.cybersicilian.exile.rules.artifact.ArtifactProfile;
import com.cybersicilian.exile_core.artefact.ArtefactSpecs;
import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_core.artefact.HeirloomData;
import com.cybersicilian.exile_tinkers.prefab.PrefabPlans;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/** Resolve after registry freeze. Only the item ids are stable across data reloads. */
final class HeirloomDrops {
    private HeirloomDrops() {}

    private static final class Registry {
        static final List<ResourceLocation> TYPES = BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> BuiltInRegistries.ITEM.get(id) instanceof IModifiable).sorted().toList();
    }

    /** Include new tool definitions automatically, even fixed-material gear. Uncatalogued gear opens at Act 10. */
    static List<ResourceLocation> pool(HeirloomData.Find find, Map<Item, ArtefactSpecs.Spec> unique) {
        Map<Item, Integer> plans = new HashMap<>();
        for (var plan : PrefabPlans.INSTANCE.specs()) plans.merge(plan.output().asItem(), plan.act(), Math::min);
        return Registry.TYPES.stream().filter(id -> {
            Item item = BuiltInRegistries.ITEM.get(id);
            var spec = unique.get(item);
            if (spec != null) return spec.act() <= find.act();
            int earliest = find.firstAct().applyAsInt(id);
            return Math.min(earliest, plans.getOrDefault(item, 10)) <= find.act();
        }).toList();
    }

    static ItemStack roll(HeirloomData.Find find, ArtifactProfile profile, RandomSource random) {
        Map<Item, ArtefactSpecs.Spec> unique = new HashMap<>();
        for (var spec : ArtefactSpecs.INSTANCE.all().values()) unique.put(spec.item(), spec);
        var types = pool(find, unique);
        if (types.isEmpty()) return ItemStack.EMPTY;
        int start = random.nextInt(types.size());
        // Only skip a type if its unique copy is already claimed or a data pack left a required slot unfillable.
        for (int n = 0; n < types.size(); n++) {
            var id = types.get((start + n) % types.size());
            var spec = unique.get(BuiltInRegistries.ITEM.get(id));
            if (spec != null && !Artefacts.available(find.server(), spec.id())) continue;
            ItemStack built = ArtifactAdapter.buildGear(id, profile, random);
            if (built.isEmpty()) continue;
            if (spec == null || Artefacts.claim(find.server(), spec.id(), built, null)) return built;
        }
        return ItemStack.EMPTY;
    }
}
