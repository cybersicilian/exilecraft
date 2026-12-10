package io.github.stainlessstasis.satiscraftory.client.power_pole;

import io.github.stainlessstasis.manifold.client.multiblock.MultiblockRenderState;
import io.github.stainlessstasis.manifold.client.multiblock.MultiblockRenderer;
import io.github.stainlessstasis.manifold.multiblock.MultiblockShape;
import io.github.stainlessstasis.manifold.port.client.StatefulModel;
import io.github.stainlessstasis.satiscraftory.factory_component.power_pole.PowerTowerBlock;
import io.github.stainlessstasis.satiscraftory.factory_component.power_pole.PowerTowerBlockEntity;
import io.github.stainlessstasis.satiscraftory.registry.block.SCBlockEntities;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/** Draws the transmission tower (#1351) with the power pole's texture, seen from as far as its longest span. */
public class PowerTowerRenderer extends MultiblockRenderer<PowerTowerBlockEntity, MultiblockRenderState> {
    private final PowerTowerModel model;

    public PowerTowerRenderer(BlockEntityRendererProvider.Context context) {
        super(SCBlockEntities.POWER_TOWER.get());
        this.model = new PowerTowerModel(context.bakeLayer(PowerTowerModel.LAYER_LOCATION));
    }

    @Override
    protected MultiblockShape shape() {
        return PowerTowerBlock.MULTIBLOCK_SHAPE;
    }

    @Override
    public ResourceLocation getTexture() {
        return PowerPoleRenderer.TEXTURE;
    }

    @Override
    public StatefulModel<MultiblockRenderState> getModel() {
        return model;
    }

    @Override
    public @NotNull MultiblockRenderState createRenderState() {
        return new MultiblockRenderState();
    }

    /** A line of towers reads from one to the next, so they stay drawn past the default 64 blocks. */
    @Override
    public int getViewDistance() {
        return (int) (PowerTowerBlockEntity.CABLE_SPAN * 2);
    }

    /** Twice the pole's height, so half its scale in the build gun's preview. */
    @Override
    public float getModelGuiScale() {
        return DEFAULT_MODEL_SCALE / 2;
    }
}
