package com.cybersicilian.exile_core.multiblock;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringUtil;

/** Private journal organization. Folder names are labels only, never filesystem paths. */
public record BlueprintLabel(String folder, ResourceLocation icon, boolean starred) {
    public static final int MAX_FOLDER = 32;
    public static final BlueprintLabel DEFAULT = new BlueprintLabel("", ResourceLocation.parse("minecraft:paper"), false);

    public BlueprintLabel {
        folder = StringUtil.truncateStringIfNecessary(StringUtil.filterText(folder).strip(), MAX_FOLDER, false).strip();
    }

    public BlueprintLabel in(String name) { return new BlueprintLabel(name, icon, starred); }
    public BlueprintLabel withIcon(ResourceLocation item) { return new BlueprintLabel(folder, item, starred); }
    public BlueprintLabel toggleStar() { return new BlueprintLabel(folder, icon, !starred); }
}
