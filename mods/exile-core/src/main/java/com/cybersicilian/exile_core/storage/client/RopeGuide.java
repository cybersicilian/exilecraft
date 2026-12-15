package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.storage.Ropes;
import com.cybersicilian.exile_core.storage.StickPostBlockEntity;
import com.cybersicilian.exile_core.storage.StockpilePayloads;
import com.cybersicilian.exile_core.storage.StockpileRegistry;
import com.cybersicilian.exile_core.storage.StockpileSizeTable;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;

/**
 * What roping off a stockpile shows in the world (Ian, 2026-12-04: "Stockpiles need better visual indicators please
 * to show cordage etc."). Pictures and figures, no words:
 * <ul>
 *   <li>The rope a player holds runs from the post it is tied to into their hand, for them and everyone near.</li>
 *   <li>Holding one and pointing at another post, the span stands there as it would be strung, pale, with a badge over
 *       the post: the cordage and how many it takes. Rope and figure go red when the span won't do (not on one level,
 *       beyond your Construction's reach, already roped, a post with two ropes) or you carry too little cordage.
 *       Over the badge stands the side this span would give against the longest your Construction ropes ("9/8"), in
 *       chalk, or in red once it is past the cap (#2677).</li>
 *   <li>When that span would close a stockpile you may rope, its trodden floor shows inside the posts.</li>
 *   <li>Pointing at a post that still takes a rope, holding none, the badge shows the cordage alone: what ties it.</li>
 * </ul>
 * The server keeps the rules ({@link Ropes}); this reads the posts' synced ropes and the size table the client shares.
 */
public final class RopeGuide {
    private record Held(BlockPos post, int maxSide) {}

    /** Who holds a rope, by entity id. */
    private static final Map<Integer, Held> HELD = new HashMap<>();
    private static final ResourceLocation PLANT_CORDAGE = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "cordage");
    private static final int PLAIN = 0xFFFFFF, WRONG = 0xFF6050, CHALK = 0xFFE6E2D6, RED_INK = 0xFFFF6A5A;
    private static final int SPAN_ALPHA = 170, FLOOR_ALPHA = 110;

    private RopeGuide() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(RopeGuide::render);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> HELD.clear());
    }

    public static void held(StockpilePayloads.HeldRope msg) {
        if (msg.post() == null) HELD.remove(msg.holder());
        else HELD.put(msg.holder(), new Held(msg.post(), msg.maxSide()));
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null) return;
        StickPostBlockEntity aimed = aimed(mc, level);
        if (HELD.isEmpty() && aimed == null) return;
        Camera cam = e.getCamera();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean marks = !mc.options.hideGui;

        for (Map.Entry<Integer, Held> en : HELD.entrySet()) {
            if (!(level.getEntity(en.getKey()) instanceof Player holder) || holder.isRemoved()) continue;
            Held h = en.getValue();
            if (!(level.getBlockEntity(h.post()) instanceof StickPostBlockEntity from)) continue;
            if (holder == me && aimed != null && aimed != from) {
                preview(mc, cam, pose, buffers, level, me, h, from, aimed, marks);
            } else {
                Vec3 hand = hand(holder, holder == me && !cam.isDetached() ? cam : null, pt);
                span(pose, buffers, level, cam.getPosition(), top(h.post()), hand, PLAIN, 255, false);
            }
        }
        if (marks && aimed != null && !HELD.containsKey(me.getId()) && aimed.ropes().size() < StickPostBlockEntity.MAX_ROPES) {
            badge(mc, cam, pose, buffers, aimed.getBlockPos(), cordage(me), 0, false);
        }
        buffers.endBatch();
    }

    /** The span the held rope would make to the post pointed at, what it costs, and the stockpile it would close. */
    private static void preview(Minecraft mc, Camera cam, PoseStack pose, MultiBufferSource.BufferSource buffers, ClientLevel level,
                                LocalPlayer me, Held h, StickPostBlockEntity from, StickPostBlockEntity to, boolean marks) {
        BlockPos a = h.post(), b = to.getBlockPos();
        int dx = Math.abs(a.getX() - b.getX()), dz = Math.abs(a.getZ() - b.getZ()), reach = h.maxSide() + 1;
        boolean fits = a.getY() == b.getY() && dx <= reach && dz <= reach && from.ropeTo(b) == null
                && from.ropes().size() < StickPostBlockEntity.MAX_ROPES && to.ropes().size() < StickPostBlockEntity.MAX_ROPES;
        int cost = StockpileSizeTable.INSTANCE.cordageFor(Math.sqrt((double) dx * dx + (double) dz * dz));
        boolean ok = fits && (me.getAbilities().instabuild || Ropes.cordageIn(me.getInventory()) >= cost);
        Vec3 c = cam.getPosition();
        span(pose, buffers, level, c, top(a), top(b), ok ? PLAIN : WRONG, SPAN_ALPHA, true);
        if (!marks) return;
        if (fits) {
            List<BlockPos> loop = Ropes.loop(level, a, b);
            Ropes.Corners box = loop == null ? null : Ropes.rectangle(loop);
            if (box != null && box.fits(h.maxSide())) {
                CordonMesh.floor(buffers.getBuffer(RenderType.entityTranslucent(CordonMesh.FLOOR)), pose.last(), level,
                        c.x, c.y, c.z, box.x0() + 1, box.z0() + 1, box.x1(), box.z1(), box.y(), FLOOR_ALPHA);
            }
        }
        badge(mc, cam, pose, buffers, b, cordage(me), cost, !ok);
        int side = Math.max(dx, dz) - 1;
        if (a.getY() == b.getY() && side > 0) cap(mc, cam, pose, buffers, b, side, h.maxSide());
    }

    /**
     * Over the badge: the ground this span would rope between its posts against the longest side the holder's
     * Construction allows, so the cap is read while roping and not only as a refusal (#2677).
     */
    private static void cap(Minecraft mc, Camera cam, PoseStack pose, MultiBufferSource buffers, BlockPos post, int side, int most) {
        Vec3 c = cam.getPosition();
        Font font = mc.font;
        String figure = side + "/" + most;
        pose.pushPose();
        pose.translate(post.getX() + 0.5 - c.x, post.getY() + 1.64 - c.y, post.getZ() + 0.5 - c.z);
        pose.mulPose(cam.rotation());
        pose.translate(0f, Mth.sin(System.currentTimeMillis() / 260f) * 0.03f, 0.01f);
        pose.scale(0.02f, -0.02f, 0.02f);
        font.drawInBatch(figure, -font.width(figure) / 2f, 0, side > most ? RED_INK : CHALK, true, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void span(PoseStack pose, MultiBufferSource buffers, ClientLevel level, Vec3 c, Vec3 a, Vec3 b, int rgb,
                             int alpha, boolean ghost) {
        RenderType type = ghost ? RenderType.entityTranslucent(CordonMesh.ROPE) : RenderType.entityCutoutNoCull(CordonMesh.ROPE);
        CordonMesh.span(buffers.getBuffer(type), pose.last(), level, c.x, c.y, c.z, (float) (a.x - c.x), (float) (a.y - c.y),
                (float) (a.z - c.z), (float) (b.x - c.x), (float) (b.y - c.y), (float) (b.z - c.z), rgb, alpha);
    }

    /**
     * Over a post, facing you, gently bobbing like the cue ghosts: a cordage and, when {@code figure} is above zero, how
     * many, in chalk or in red.
     */
    private static void badge(Minecraft mc, Camera cam, PoseStack pose, MultiBufferSource buffers, BlockPos post, ItemStack icon,
                              int figure, boolean wrong) {
        if (icon.isEmpty()) return;
        Vec3 c = cam.getPosition();
        pose.pushPose();
        pose.translate(post.getX() + 0.5 - c.x, post.getY() + 1.25 - c.y, post.getZ() + 0.5 - c.z);
        pose.mulPose(cam.rotation());
        pose.translate(figure > 0 ? -0.12f : 0f, Mth.sin(System.currentTimeMillis() / 260f) * 0.03f, 0f);
        pose.pushPose();
        pose.scale(0.38f, 0.38f, 0.38f);
        mc.getItemRenderer().renderStatic(icon, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                pose, buffers, mc.level, 0);
        pose.popPose();
        if (figure > 0) {
            Font font = mc.font;
            pose.translate(0.13f, 0f, 0.01f);
            pose.scale(0.026f, -0.026f, 0.026f);
            font.drawInBatch("\u00d7" + figure, 0, -font.lineHeight / 2f, wrong ? RED_INK : CHALK, true, pose.last().pose(), buffers,
                    Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    /** The stick post under the crosshair, if any. */
    @Nullable
    private static StickPostBlockEntity aimed(Minecraft mc, ClientLevel level) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        return level.getBlockEntity(hit.getBlockPos()) instanceof StickPostBlockEntity p ? p : null;
    }

    /** Where a rope is tied on a post. */
    private static Vec3 top(BlockPos post) {
        return new Vec3(post.getX() + 0.5, post.getY() + CordonMesh.ROPE_Y, post.getZ() + 0.5);
    }

    /**
     * Where a holder's rope ends: low in your own view on your main-hand side in first person ({@code firstPerson} is
     * the camera then), else at their main hand.
     */
    private static Vec3 hand(Player p, @Nullable Camera firstPerson, float pt) {
        float side = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        if (firstPerson != null) {
            Vector3f look = firstPerson.getLookVector(), up = firstPerson.getUpVector(), left = firstPerson.getLeftVector();
            return firstPerson.getPosition().add(look.x() * 0.6 - left.x() * side * 0.35 - up.x() * 0.3,
                    look.y() * 0.6 - left.y() * side * 0.35 - up.y() * 0.3, look.z() * 0.6 - left.z() * side * 0.35 - up.z() * 0.3);
        }
        float yaw = Mth.lerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);
        return p.getPosition(pt).add(rx * 0.36 * side + fx * 0.2, p.getBbHeight() * 0.45, rz * 0.36 * side + fz * 0.2);
    }

    /** The cordage to picture: what you hold, else what you carry, else plant cordage, else any that would do. */
    private static ItemStack cordage(Player me) {
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack s = me.getItemInHand(h);
            if (s.is(StockpileRegistry.CORDAGE)) return s.copyWithCount(1);
        }
        for (ItemStack s : me.getInventory().items) if (s.is(StockpileRegistry.CORDAGE)) return s.copyWithCount(1);
        ItemStack plant = new ItemStack(BuiltInRegistries.ITEM.get(PLANT_CORDAGE));
        if (!plant.isEmpty()) return plant;
        ItemStack[] any = Cue.of(StockpileRegistry.CORDAGE);
        return any.length > 0 ? any[0] : ItemStack.EMPTY;
    }
}
