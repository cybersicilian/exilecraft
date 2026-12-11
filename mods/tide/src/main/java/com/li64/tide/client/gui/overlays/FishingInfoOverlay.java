package com.li64.tide.client.gui.overlays;

import com.li64.tide.Tide;
import com.li64.tide.config.TideClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.util.Map;

public class FishingInfoOverlay {
    public static Map<ResourceLocation, Component> CLIENT_INFO_DATA = Map.of();

    private static final int PADDING = 5;
    private static final int LINE_SPACING = 2;
    // Exilecraft fork (FORK.md, change 18): another mod draws these readings itself, so their plain reading gets no text
    // line here; a reading with more to say (the depth meter's hazard band, a translated line) still shows.
    private static final TagKey<Item> GAUGED = TagKey.create(Registries.ITEM, Tide.resource("gauged"));

    @SuppressWarnings("deprecation")
    public static void render(GuiGraphics graphics, float dt) {
        Font font = Minecraft.getInstance().font;
        TideClientConfig.General.InfoPlacement placement = Tide.CLIENT_CONFIG.general.infoPlacement;
        if (placement == null) return;
        int offsetX = Tide.CLIENT_CONFIG.general.infoOffsetX;
        int offsetY = Tide.CLIENT_CONFIG.general.infoOffsetY;

        int i = 0;
        for (Map.Entry<ResourceLocation, Component> entry : CLIENT_INFO_DATA.entrySet()) {
            boolean hazardBand = entry.getValue().getContents() instanceof TranslatableContents tc
                    && "item.tide.depth_meter.band".equals(tc.getKey());
            if (!hazardBand && BuiltInRegistries.ITEM.get(entry.getKey()).builtInRegistryHolder().is(GAUGED)) continue;
            graphics.blit(
                    Tide.resource("textures/gui/info_icons/" + entry.getKey().getPath() + ".png"),
                    placement.isLeft()
                            ? PADDING + offsetX
                            : graphics.guiWidth() - PADDING - 9 + offsetX,
                    placement.isTop()
                            ? PADDING + (font.lineHeight + LINE_SPACING) * i + offsetY
                            : graphics.guiHeight() - PADDING - (font.lineHeight + LINE_SPACING) * i - 9 - offsetY,
                    0f, 0f, 9, 9, 9, 9
            );
            Component text = entry.getValue();
            graphics.drawString(
                    font, text,
                    placement.isLeft()
                            ? PADDING + 12 + offsetX
                            : graphics.guiWidth() - PADDING - 12 - font.width(text) - offsetX,
                    placement.isTop()
                            ? PADDING + (font.lineHeight + LINE_SPACING) * i + 1 + offsetY
                            : graphics.guiHeight() - PADDING - (font.lineHeight + LINE_SPACING) * i - font.lineHeight + 1 - offsetY,
                    0xffffff
            );
            i++;
        }
    }
}
