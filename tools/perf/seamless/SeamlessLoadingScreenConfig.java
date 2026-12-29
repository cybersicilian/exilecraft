package com.minenash.seamless_loading_screen.config;
public class SeamlessLoadingScreenConfig {
    public enum ScreenshotResolution { Native }
    private static final SeamlessLoadingScreenConfig INSTANCE=new SeamlessLoadingScreenConfig();
    public ScreenshotResolution resolution=ScreenshotResolution.Native;
    public boolean updateWorldIcon, archiveScreenshots;
    public int time=80, fade=20;
    public static SeamlessLoadingScreenConfig get() { return INSTANCE; }
}
