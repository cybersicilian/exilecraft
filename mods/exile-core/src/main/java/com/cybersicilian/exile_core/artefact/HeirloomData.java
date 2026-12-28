package com.cybersicilian.exile_core.artefact;

import com.cybersicilian.exile.rules.artifact.HeirloomStyle;
import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile.rules.artifact.HeirloomPower;
import com.cybersicilian.exile.rules.artifact.ArtifactProfile;
import java.util.List;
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

    private static Gear gear = (find, profile, random) -> ItemStack.EMPTY;

    public static void registerGear(Gear provider) {
        gear = provider;
    }

    /** Keep one in three legendary finds in the original shape. Jewelry and regalia keep their own pools. */
    public static ItemStack drop(ItemStack base, ArtifactProfile profile, Find find, int artifact) {
        long seed = find.server().overworld().getSeed() ^ (0x9E3779B97F4A7C15L * artifact);
        RandomSource random = RandomSource.create(seed);
        if (profile.kind() == ArtifactForm.Kind.LEGENDARY && random.nextInt(3) != 0) {
            ItemStack rolled = gear.roll(find, profile, random);
            if (!rolled.isEmpty()) return rolled;
        }
        return Artefacts.adaptArtifact(base, profile, random);
    }

    /** Use only fields copied by inheritance so old and new stacks keep the same design on a new host. */
    public static Optional<HeirloomStyle> style(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(ID)) return Optional.empty();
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
