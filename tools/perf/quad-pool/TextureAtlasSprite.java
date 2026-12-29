package net.minecraft.client.renderer.texture;

/** Isolated fixture only. One synthetic tile per texture name, no graphics context. */
public final class TextureAtlasSprite {
    private final int id;
    private final SpriteContents contents;
    public SpriteContents contents() { return contents; }
    public TextureAtlasSprite(int id) { this(id, "test:tile"); }
    public TextureAtlasSprite(int id, String name) {
        contents = new SpriteContents(net.minecraft.resources.ResourceLocation.parse(name));
        if (id >= 65536) throw new IllegalArgumentException();
        this.id = id;
    }
    public float getU(float f) { return ((id & 255) + f) / 256; }
    public float getV(float f) { return ((id >>> 8) + f) / 256; }
    public float uvShrinkRatio() { return 1f / 256; }
}
