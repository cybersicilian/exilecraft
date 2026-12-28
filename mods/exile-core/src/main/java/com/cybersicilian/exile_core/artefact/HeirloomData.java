package com.cybersicilian.exile_core.artefact;

import com.cybersicilian.exile.rules.artifact.HeirloomStyle;
import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile.rules.artifact.HeirloomPower;
import com.cybersicilian.exile.rules.artifact.ArtifactProfile;
import java.util.HashMap;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.function.ToIntFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Shared stack contract between Legends and Tinkers. No dependency on either application mod. */
public final class HeirloomData {
    public static final String ID = "exile_heirloom";
    public static final String FORM = "exile_heirloom_form";
    public static final String POWER = "exile_heirloom_power";

    public static final String HISTORY = "exile_heirloom_history_lines";

    private HeirloomData() {}

    /** A real find, never a preview. The equipment provider can claim unique pieces at the point of creation. */
    public record Find(MinecraftServer server, int act, ToIntFunction<ResourceLocation> firstAct) {}

    @FunctionalInterface
    public interface Gear {
        ItemStack roll(Find find, ArtifactProfile profile, RandomSource random);
    }

    // A data pack can supply unique items even when no equipment mod is present.
    private static Gear gear = (find, profile, random) -> choose(find, random, List.of(), id -> ItemStack.EMPTY);

    public static void registerGear(Gear provider) {
        gear = provider;
    }

    /** Keep one in three legendary finds in the original shape. Jewelry and regalia keep their own pools. */
    public static ItemStack drop(ItemStack base, ArtifactProfile profile, Find find, int artifact) {
        if (Artefacts.mark(base).isPresent()) return base;
        long seed = find.server().overworld().getSeed() ^ (0x9E3779B97F4A7C15L * artifact);
        RandomSource random = RandomSource.create(seed);
        if (profile.kind() == ArtifactForm.Kind.LEGENDARY && random.nextInt(3) != 0) {
            ItemStack rolled = gear.roll(find, profile, random);
            if (!rolled.isEmpty()) return rolled;
        }
        return Artefacts.adaptArtifact(base, profile, random);
    }

    /** One entry per item, in registry order by id. A unique definition takes precedence over a generated
     * tool of the same type, even before its act or while its sole copy is held elsewhere. */
    public static ItemStack choose(Find find, RandomSource random, List<ResourceLocation> gearIds,
                                   Function<ResourceLocation, ItemStack> build) {
        var unique = new HashMap<ResourceLocation, ArtefactSpecs.Spec>();
        var eligible = new TreeSet<>(gearIds);
        for (var spec : ArtefactSpecs.INSTANCE.all().values()) {
            var id = BuiltInRegistries.ITEM.getKey(spec.item());
            unique.put(id, spec);
            if (spec.act() <= find.act()) eligible.add(id);
            else eligible.remove(id);
        }
        if (eligible.isEmpty()) return ItemStack.EMPTY;
        var types = List.copyOf(eligible);
        int start = random.nextInt(types.size());
        for (int n = 0; n < types.size(); n++) {
            var id = types.get((start + n) % types.size());
            var spec = unique.get(id);
            if (spec == null) {
                ItemStack built = build.apply(id);
                if (!built.isEmpty()) return built;
            } else if (Artefacts.available(find.server(), spec.id())) {
                // Only native item initialization. No artifact material substitution, slot edits or trait injection.
                var stack = Artefacts.finish(spec.item().getDefaultInstance().copyWithCount(1));
                if (stack.is(spec.item()) && Artefacts.claim(find.server(), spec.id(), stack, null)) return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Use only fields copied by inheritance so old and new stacks keep the same design on a new host. */
    public static Optional<HeirloomStyle> style(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(ID) || Artefacts.mark(stack).isPresent()) return Optional.empty();
        var tag = data.copyTag();
        return read(tag).map(roll -> HeirloomStyle.roll(tag.getInt(ID), roll));
    }

    public static Optional<HeirloomPower.Roll> read(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(ID)) return Optional.empty();
        return read(data.copyTag());
    }

    private static Optional<HeirloomPower.Roll> read(net.minecraft.nbt.CompoundTag tag) {
        if (!tag.contains(ID, Tag.TAG_INT)) return Optional.empty();
        try {
            ArtifactForm form = ArtifactForm.valueOf(tag.getString(FORM));
            if (tag.contains(POWER)) return HeirloomPower.decode(tag.getString(POWER)).filter(r -> r.power().form == form);
            // Pre-roll saves have only the realm id, form and rendered prose. Never guess deeds from prose.
            return Optional.of(HeirloomPower.roll(form, Integer.toString(tag.getInt(ID)), List.of()));
        } catch (IllegalArgumentException unknownForm) {
            return Optional.empty();
        }
    }
}
