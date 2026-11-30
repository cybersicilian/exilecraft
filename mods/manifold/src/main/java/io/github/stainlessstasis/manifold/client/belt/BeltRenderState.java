package io.github.stainlessstasis.manifold.client.belt;

import io.github.stainlessstasis.manifold.factory_component.belt.BeltShape;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** 1.21.1 port: a plain holder; 26.1 extends BlockEntityRenderState (lightCoords comes from there). */
public class BeltRenderState {
    public int lightCoords;
    public BeltShape shape;
    public boolean reversed;
    public int cornerSegments;
    public float scrollOffset;
    public @Nullable BeltShape neighborBeforeShape;
    public @Nullable BeltShape neighborAfterShape;
    public final List<BeltItemRenderData> items = new ArrayList<>();

    public static class BeltItemRenderData {
        public long id;
        public double localT;
        public ResourceLocation itemId;
        public ItemStack itemStack = ItemStack.EMPTY;
    }
}