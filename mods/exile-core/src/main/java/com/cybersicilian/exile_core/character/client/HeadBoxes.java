package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.look.client.Shapes;
import com.cybersicilian.exile_core.look.client.WornMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * A built look's boxes on the head alone (horns, ears, snouts, hair over the crown), for a head drawn with no body: a
 * grave's skull (#2840; docs/characters.md, Wherever you are shown). The pose is the head's own frame, as a player-head
 * skull model is drawn in it; each box is cut round the firmer ones as on the body ({@link LookKit#around}).
 */
public final class HeadBoxes {
    private HeadBoxes() {}

    /** Draws them; nothing for the own skin or a look with no boxes on the head. Render thread only. */
    public static void draw(PoseStack pose, MultiBufferSource buffer, Appearance look, int light, int overlay) {
        if (look.own()) return;
        List<LookKit.Worn> shapes = SleeperSkins.shapes(look);
        for (LookKit.Worn w : shapes) {
            Shapes.mesh(w.shape(), look.slender(), LookKit.around(w, shapes)).ifPresent(mesh -> mesh.drawBone(pose,
                    buffer.getBuffer(RenderType.entityCutoutNoCull(LookBaker.texture(w.layers(), null))), WornMesh.Bone.HEAD,
                    light, overlay));
        }
    }
}
