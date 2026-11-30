package com.cybersicilian.exile_core.progress.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.progress.ProgressSounds;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/**
 * The pack's toast for an earned advancement (Ian, 2026-11-30: "a bespoke toast top-right and sound thematically
 * appropriate"): a torn parchment slip, the node's icon and title in ink, and a wax seal for the bigger frames.
 * A task is a quill scratch and no seal ("Noted"); a goal is the quill and a red seal pressed ("Milestone"); a
 * challenge is a gold seal and a low bell ("Feat"). Shown as long as vanilla's.
 */
public final class ExileToast implements Toast {
    private static final ResourceLocation PARCHMENT = sprite("toast/parchment");
    private static final ResourceLocation SEAL_GOAL = sprite("toast/seal_goal");
    private static final ResourceLocation SEAL_CHALLENGE = sprite("toast/seal_challenge");
    private static final int INK = 0xFF3A2614, FADED = 0xFF8A6A44, SHOW_MS = 5000;

    private final AdvancementHolder advancement;
    private boolean played;

    public ExileToast(AdvancementHolder advancement) { this.advancement = advancement; }

    @Override
    public Visibility render(GuiGraphics g, ToastComponent toasts, long since) {
        DisplayInfo display = advancement.value().display().orElse(null);
        if (display == null) return Visibility.HIDE;
        AdvancementType type = display.getType();
        g.blitSprite(PARCHMENT, 0, 0, width(), height());
        if (type != AdvancementType.TASK) {
            g.blitSprite(type == AdvancementType.CHALLENGE ? SEAL_CHALLENGE : SEAL_GOAL, width() - 19, 9, 14, 14);
        }
        Font font = toasts.getMinecraft().font;
        List<FormattedCharSequence> title = font.split(display.getTitle(), 112);
        g.drawString(font, Component.translatable("exile_core.toast." + type.getSerializedName()), 30, 6, FADED, false);
        if (!title.isEmpty()) g.drawString(font, title.get(0), 30, 17, INK, false);
        g.renderFakeItem(display.getIcon(), 8, 8);
        if (!played && since > 0) {
            played = true;
            play(toasts.getMinecraft().getSoundManager(), type);
        }
        return since >= SHOW_MS * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
    }

    private static void play(SoundManager sounds, AdvancementType type) {
        switch (type) {
            case TASK -> sounds.play(SimpleSoundInstance.forUI(ProgressSounds.QUILL.get(), 1.0F, 0.9F));
            case GOAL -> {
                sounds.play(SimpleSoundInstance.forUI(ProgressSounds.QUILL.get(), 1.0F, 0.9F));
                sounds.play(SimpleSoundInstance.forUI(ProgressSounds.SEAL.get(), 1.0F, 0.8F));
            }
            case CHALLENGE -> sounds.play(SimpleSoundInstance.forUI(ProgressSounds.BELL.get(), 1.0F, 0.7F));
        }
    }

    private static ResourceLocation sprite(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }
}
