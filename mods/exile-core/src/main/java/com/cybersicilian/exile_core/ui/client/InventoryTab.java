package com.cybersicilian.exile_core.ui.client;

/** Independent panel choices survive inventory rebuilds and backpack changes in the same session. */
public enum InventoryTab {
    RECIPES, NEARBY;

    private boolean expanded;

    public boolean expanded() { return expanded; }
    public void expand() { expanded = true; }
    public void toggle() { expanded = !expanded; }

    public static void reset() {
        for (var tab : values()) tab.expanded = false;
    }
}
