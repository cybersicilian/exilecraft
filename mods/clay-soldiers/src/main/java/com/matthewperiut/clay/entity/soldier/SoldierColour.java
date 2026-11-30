package com.matthewperiut.clay.entity.soldier;

import com.matthewperiut.clay.ClayMod;
import net.minecraft.resources.ResourceLocation;

/**
 * A soldier's colour: its entity type {@code clay:soldier/<id>}, its doll item of the same id, its texture and its team.
 * Soldiers of different colours fight. Upstream kept this in sixteen variant classes and a team registry; the team id
 * is the ordinal, in upstream's order.
 */
public enum SoldierColour {
    CLAY("clay", "lightgray", 0xFFAFB5C6),
    RED("red", "red", 0xFFF54E42),
    YELLOW("yellow", "yellow", 0xFFF3CA2F),
    GREEN("green", "green", 0xFF536D1B),
    BLUE("blue", "blue", 0xFF353A9F),
    ORANGE("orange", "orange", 0xFFE66E10),
    MAGENTA("magenta", "magenta", 0xFFBF4CBB),
    LIGHTBLUE("lightblue", "lightblue", 0xFF3FB2DB),
    LIME("lime", "lime", 0xFF73BA1A),
    PINK("pink", "pink", 0xFFE791B0),
    CYAN("cyan", "cyan", 0xFF148C93),
    PURPLE("purple", "purple", 0xFF792AAB),
    BROWN("brown", "brown", 0xFF744A2B),
    BLACK("black", "black", 0xFF18181D),
    GRAY("gray", "gray", 0xFF51585D),
    WHITE("white", "white", 0xFFE2E6EA);

    private final String id;
    private final ResourceLocation texture;
    private final int itemTint;

    SoldierColour(String id, String texture, int itemTint) {
        this.id = id;
        this.texture = ClayMod.id("textures/entity/soldier/" + texture + ".png");
        this.itemTint = itemTint;
    }

    /** Registry path of the entity type and of the doll item, e.g. {@code soldier/red}. */
    public String registryPath() {
        return "soldier/" + id;
    }

    public ResourceLocation texture() {
        return texture;
    }

    /** ARGB tint over the shared doll item texture. */
    public int itemTint() {
        return itemTint;
    }
}
