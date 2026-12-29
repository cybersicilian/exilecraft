package net.minecraft.client.renderer.texture;

/** Texture identity only. No native image allocation in the offline fixture. */
public record SpriteContents(net.minecraft.resources.ResourceLocation name) {}
