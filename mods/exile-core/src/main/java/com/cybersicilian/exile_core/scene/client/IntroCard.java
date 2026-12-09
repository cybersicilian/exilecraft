package com.cybersicilian.exile_core.scene.client;

import com.mojang.math.Axis;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * A boss's intro card, drawn on the thick intro letterbox ({@link Letterbox#INTRO}): its name stamps in large from the
 * left, tilted, on a band of ink breaking over the lower bar's edge, with a flash as it lands; its epithet follows in
 * the bar under it, and both slide off at the end. The world freezes as the card comes up ({@link FreezeFrame}) and
 * runs again when it starts to leave, or after three seconds. Names only, as every letterbox caption ({@code
 * docs/score-and-scenes.md}).
 */
public final class IntroCard {
    private static final float NAME_SCALE = 3.0F, EPITHET_SCALE = 1.25F, TILT = -4.0F;
    /** Ticks: the band wipes in, the name slams in, the flash fades, the epithet comes up, everything leaves. */
    private static final double WIPE = 3, SLAM = 5, FLASH_AT = 3, FLASH = 4, EPITHET = 4, LEAVE = 6;
    /** The longest the world stays frozen under a card, in ticks. */
    private static final double HOLD = 60;
    /** Share of the screen's width left of the card, and the widest the name may run. */
    private static final double LEFT = 0.07, MAX_WIDTH = 0.8;
    private static final int NAME = 0xFFD27A, UNDER = 0xE8DCC0, BAND = 0x6E2414, FLASH_RGB = 0xFFF4E0;
    private static final int BAND_ALPHA = 0xE0, FLASH_ALPHA = 0x50, PAD = 6, SLIDE_OFF = 24;

    private IntroCard() {}

    /** Whether the world is frozen {@code age} ticks into a card {@code length} long. */
    public static boolean holds(double age, double length) {
        return age >= 0 && age < Math.min(HOLD, length - LEAVE);
    }

    /**
     * Draws the card {@code age} ticks into its {@code length}, over letterbox bars {@code bar} high. The name is set in
     * capitals; {@code epithet} may be null.
     */
    public static void draw(GuiGraphics g, int bar, double age, double length, Component name, @Nullable Component epithet) {
        if (bar <= 0 || age < 0 || age > length) return;
        Font font = Minecraft.getInstance().font;
        int w = g.guiWidth(), h = g.guiHeight();
        double leave = Mth.clamp((length - age) / LEAVE, 0.0, 1.0);
        int alpha = (int) Math.round(255 * leave);
        if (alpha < 8) return;
        double off = (1 - leave) * SLIDE_OFF;

        double flash = (age - FLASH_AT) / FLASH;
        if (flash >= 0 && flash < 1) g.fill(0, bar, w, h - bar, (int) Math.round(FLASH_ALPHA * (1 - flash)) << 24 | FLASH_RGB);

        String text = name.getString().toUpperCase(Locale.ROOT);
        int raw = font.width(text);
        float scale = raw <= 0 ? NAME_SCALE : Math.min(NAME_SCALE, (float) (w * MAX_WIDTH / raw));
        float nameH = font.lineHeight * scale;
        int x0 = (int) Math.round(w * LEFT);
        // The name stands across the lower bar's edge: a third of it in the bar.
        float top = h - bar - nameH * 0.7F;

        g.pose().pushPose();
        g.pose().translate(x0 + off, top + nameH / 2, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(TILT));
        int bandW = Math.round(raw * scale + PAD * 4);
        int wiped = (int) Math.round(bandW * easeOut(age / WIPE));
        int halfBand = Math.round(nameH * 0.55F);
        g.fill(-PAD * 2, -halfBand, -PAD * 2 + wiped, halfBand, (BAND_ALPHA * alpha / 255) << 24 | BAND);
        double slam = 1 - overshoot(age / SLAM);
        g.pose().translate(-slam * (x0 + raw * scale), -nameH / 2, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, text, 0, 0, alpha << 24 | NAME, true);
        g.pose().popPose();

        if (epithet == null) return;
        double up = Mth.clamp((age - SLAM) / EPITHET, 0.0, 1.0);
        int a = (int) Math.round(alpha * up);
        if (a < 8) return;
        float y = top + nameH + 3;
        g.pose().pushPose();
        g.pose().translate(x0 + PAD * 2 + off + (1 - easeOut(up)) * 12, y, 0);
        g.pose().scale(EPITHET_SCALE, EPITHET_SCALE, 1.0F);
        g.drawString(font, epithet, 0, 0, a << 24 | UNDER, true);
        g.pose().popPose();
    }

    /** 0 to 1, fast then settling. */
    private static double easeOut(double f) {
        double c = 1 - Mth.clamp(f, 0.0, 1.0);
        return 1 - c * c * c;
    }

    /** 0 to 1, past the mark and back: the stamp's landing. */
    private static double overshoot(double f) {
        double x = Mth.clamp(f, 0.0, 1.0) - 1, k = 1.70158;
        return 1 + (k + 1) * x * x * x + k * x * x;
    }
}
