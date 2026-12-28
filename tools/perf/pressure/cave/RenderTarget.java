package com.mojang.blaze3d.pipeline;

public final class RenderTarget {
    public int width, height, viewWidth, viewHeight, changes;
    public void resize(int w, int h, boolean mac) {
        viewWidth = width = w;
        viewHeight = height = h;
        changes++;
    }
}
