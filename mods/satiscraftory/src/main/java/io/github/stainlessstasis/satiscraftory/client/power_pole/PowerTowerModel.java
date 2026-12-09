package io.github.stainlessstasis.satiscraftory.client.power_pole;

import io.github.stainlessstasis.manifold.client.model.HorizontallyCenteredModel;
import io.github.stainlessstasis.manifold.client.multiblock.MultiblockRenderState;
import io.github.stainlessstasis.manifold.port.client.StatefulModel;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;

/**
 * Exilecraft (#1351): the steel transmission tower, eight blocks tall. It reuses the power pole's texture and UV
 * regions (each box keeps the size of the pole box whose texture it borrows), stacking the pole's shafts and collars
 * twice as high under a crossarm with two hanging insulators; the cable meets the head.
 */
public class PowerTowerModel extends StatefulModel<MultiblockRenderState> implements HorizontallyCenteredModel {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(Satiscraftory.id("power_tower"), "main");

	public PowerTowerModel(ModelPart root) {
		super(root, RenderType::entitySolid);
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();
		CubeDeformation none = new CubeDeformation(0.0F);

		partdefinition.addOrReplaceChild("root", CubeListBuilder.create()
				// footing, collar and the lower steel shaft
				.texOffs(0, 0).addBox(-3.0F, -4.0F, -3.0F, 6.0F, 9.0F, 6.0F, none)
				.texOffs(36, 29).addBox(-2.5F, -6.0F, -2.5F, 5.0F, 2.0F, 5.0F, none)
				.texOffs(20, 23).addBox(-2.0F, -19.0F, -2.0F, 4.0F, 13.0F, 4.0F, none)
				.texOffs(40, 5).addBox(2.0F, -17.0F, -1.5F, 2.0F, 7.0F, 3.0F, none)
				.texOffs(0, 36).addBox(-2.5F, -22.0F, -2.5F, 5.0F, 3.0F, 5.0F, none)
				.texOffs(20, 23).addBox(-2.0F, -35.0F, -2.0F, 4.0F, 13.0F, 4.0F, none)
				.texOffs(36, 17).addBox(-2.0F, -43.0F, -2.0F, 4.0F, 8.0F, 4.0F, none)
				.texOffs(0, 36).addBox(-2.5F, -46.0F, -2.5F, 5.0F, 3.0F, 5.0F, none)
				// the slim upper mast
				.texOffs(28, 0).addBox(-1.5F, -60.0F, -1.5F, 3.0F, 14.0F, 3.0F, none)
				.texOffs(28, 0).addBox(-1.5F, -74.0F, -1.5F, 3.0F, 14.0F, 3.0F, none)
				.texOffs(36, 36).addBox(-2.0F, -79.0F, -2.0F, 4.0F, 5.0F, 4.0F, none)
				.texOffs(28, 0).addBox(-1.5F, -93.0F, -1.5F, 3.0F, 14.0F, 3.0F, none)
				.texOffs(28, 0).addBox(-1.5F, -107.0F, -1.5F, 3.0F, 14.0F, 3.0F, none)
				// crossarm and its two hanging insulators
				.texOffs(20, 27).addBox(-11.5F, -104.0F, -1.0F, 10.0F, 2.0F, 2.0F, none)
				.texOffs(20, 27).addBox(1.5F, -104.0F, -1.0F, 10.0F, 2.0F, 2.0F, none)
				.texOffs(36, 17).addBox(-11.5F, -102.0F, -1.0F, 2.0F, 4.0F, 2.0F, none)
				.texOffs(36, 17).addBox(9.5F, -102.0F, -1.0F, 2.0F, 4.0F, 2.0F, none)
				// head, where the cable meets the tower
				.texOffs(0, 23).addBox(-2.5F, -115.0F, -2.5F, 5.0F, 8.0F, 5.0F, none)
				.texOffs(0, 15).addBox(-3.5F, -116.0F, -3.5F, 7.0F, 1.0F, 7.0F, none)
				.texOffs(40, 0).addBox(-2.0F, -117.0F, -2.0F, 4.0F, 1.0F, 4.0F, none),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 64, 64);
	}
}
