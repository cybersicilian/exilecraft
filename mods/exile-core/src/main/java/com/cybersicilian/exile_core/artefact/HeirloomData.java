package com.cybersicilian.exile_core.artefact;

import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile.rules.artifact.HeirloomPower;
import java.util.List;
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

    public static Optional<HeirloomPower.Roll> read(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(ID)) return Optional.empty();
        var tag = data.copyTag();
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
