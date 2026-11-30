package com.matthewperiut.clay.entity.horse;

import com.matthewperiut.clay.ClayMod;
import net.minecraft.resources.ResourceLocation;

/**
 * A doll horse: entity type {@code clay:horse/<id>}, its texture, and the doll item that places it. The kinds differ in
 * looks only; every horse has the same stats. The dirt item places dirt, grass, mycelium or snow horses at random.
 */
public enum HorseKind {
    DIRT("dirt", "dirt1", "dirt", 0xFF593A35),
    GRASS("grass", "dirt2", "dirt", 0),
    MYCELIUM("mycelium", "dirt3", "dirt", 0),
    SNOW("snow", "dirt4", "dirt", 0),
    SAND("sand", "sand", "sand", 0xFFFFFFFF),
    GRAVEL("gravel", "gravel3", "gravel", 0xFFAA9F9E),
    SNOWY("snowy", "snow", "snowy", 0xFFDCEAF2),
    GRASSY("grassy", "grass1", "grassy", 0xFF27B019),
    LAPIS("lapis", "lapis1", "lapis", 0xFF3E2EBC),
    CARROT("carrot", "carrot1", "carrot", 0xFFFD6800),
    CLAY("clay", "clay", "clay", 0xFF969BBA),
    SOUL_SAND("soul_sand", "soulsand1", "soul_sand", 0xFF49372C),
    CAKE("cake", "cake", "cake", 0xFFFFFFFF);

    private final String id;
    private final ResourceLocation texture;
    private final String item;
    private final int itemTint;

    HorseKind(String id, String texture, String item, int itemTint) {
        this.id = id;
        this.texture = ClayMod.id("textures/entity/mount/horse/" + texture + ".png");
        this.item = item;
        this.itemTint = itemTint;
    }

    public String registryPath() {
        return "horse/" + id;
    }

    public ResourceLocation texture() {
        return texture;
    }

    /** Registry path of the doll item that places this kind. */
    public String itemPath() {
        return "horse/" + item;
    }

    /** True when this kind has a doll item of its own (it is the item's first kind). */
    public boolean ownsItem() {
        return item.equals(id);
    }

    /** ARGB tint over the item texture; only meaningful when {@link #ownsItem()}. */
    public int itemTint() {
        return itemTint;
    }
}
