package com.cybersicilian.exile_core.ui.client;

/** Place a bottom-left text column below the title buttons, in scaled GUI coordinates. */
public record TitleFooter(int left, float top, int pitch, float scale) {
    public static TitleFooter fit(int width, int height, int rows, int widest, int lineHeight) {
        // TitleScreen's Options/Quit row ends at height/4 + 32 + 72 + 12 + 20.
        int available = height - (height / 4 + 136) - 4;
        int pitch = lineHeight + 5;
        int block = lineHeight + (rows - 1) * pitch;
        int margin = Math.clamp(available - block, 6, 12);
        float scale = Math.min(1f, Math.min((width - 2f * margin) / Math.max(1, widest),
                Math.max(1, available - margin) / (float) block));
        return new TitleFooter(margin, height - margin - block * scale, pitch, scale);
    }
}
