package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.storage.Ropes;
import com.cybersicilian.exile_core.storage.RopeSpan;
import com.cybersicilian.exile_core.storage.StickPostBlockEntity;
import com.cybersicilian.exile_core.storage.StockpileMirror;
import com.cybersicilian.exile_core.storage.StockpilePayloads;
import com.cybersicilian.exile_core.storage.StockpileRegistry;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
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
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/** Nearby players see the loose rope. Only its holder sees the next span, cost, limits and release control. */
public final class RopeGuide {
    private record Held(BlockPos post, int maxSide) {}

    /** Who holds a rope, by entity id. */
    private static final Map<Integer, Held> HELD = new HashMap<>();
    private static final ResourceLocation PLANT_CORDAGE = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "cordage");
    private static final int PLAIN = 0xFFFFFF, WRONG = 0xFF6050, CHALK = 0xFFE6E2D6, RED_INK = 0xFFFF6A5A;
    private static final int SPAN_ALPHA = 170, FLOOR_ALPHA = 110;

    private RopeGuide() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RopeGuide::use);
        NeoForge.EVENT_BUS.addListener(RopeGuide::render);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> HELD.clear());
    }

    private static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null || mc.screen != null || me.isSpectator()) return;
        if (HELD.containsKey(me.getId()) && me.isShiftKeyDown()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            mc.options.keyUse.setDown(false); // holding the button must not use the item after release
            PacketDistributor.sendToServer(new StockpilePayloads.ReleaseRope());
        } else if (me.getMainHandItem().is(StockpileRegistry.CORDAGE) && aimed(mc, mc.level) != null) {
            // A held click would otherwise tie, untie, and tie again every four ticks.
            mc.options.keyUse.setDown(false);
        }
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
        AABB ground = marks && aimed != null ? StockpileMirror.groundAtCorner(level, aimed) : null;

        for (Map.Entry<Integer, Held> en : HELD.entrySet()) {
            if (!(level.getEntity(en.getKey()) instanceof Player holder) || holder.isRemoved()) continue;
            Held h = en.getValue();
            if (holder == me && marks) guide(mc, cam, pose, buffers, h, aimed);
            if (!(level.getBlockEntity(h.post()) instanceof StickPostBlockEntity from)) continue;
            if (holder == me && ground == null && aimed != null && aimed != from) {
                preview(mc, cam, pose, buffers, level, me, h, from, aimed, marks);
            } else {
                Vec3 hand = hand(holder, holder == me && !cam.isDetached() ? cam : null, pt);
                span(pose, buffers, level, cam.getPosition(), top(h.post()), hand, PLAIN, 255, false);
            }
        }
        if (ground != null) {
            BlockPos at = aimed.getBlockPos();
            if (WorldBoards.at(at) == null) {
                Vec3 offset = top(at).subtract(cam.getPosition());
                pose.pushPose();
                pose.translate(offset.x, offset.y + 0.34, offset.z);
                pose.mulPose(cam.rotation());
                float unit = Mth.clamp((float) offset.length() * 0.007f, 0.011f, 0.021f);
                pose.scale(unit, unit, unit);
                PostRenderer.dimensions(mc.font, pose, buffers, ground);
                pose.popPose();
            }
        } else if (marks && aimed != null && !HELD.containsKey(me.getId()) && aimed.ropes().size() < StickPostBlockEntity.MAX_ROPES) {
            badge(mc, cam, pose, buffers, aimed.getBlockPos(), cordage(me), 0, false);
        }
        buffers.endBatch();
    }

    /** Keep the control by the knot, or by the patch of ground being measured for the next post. */
    private static void guide(Minecraft mc, Camera cam, PoseStack pose, MultiBufferSource buffers, Held held,
                              @Nullable StickPostBlockEntity aimed) {
        BlockPos at = aimed == null ? held.post() : aimed.getBlockPos();
        double height = at.equals(held.post()) ? 1.28 : 1.95;
        if (aimed == null && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && hit.getDirection() == Direction.UP && hit.getBlockPos().getY() + 1 == held.post().getY()) {
            at = hit.getBlockPos().above();
            var measure = RopeSpan.Measure.between(held.post(), at, held.maxSide());
            if (measure.width() > 0 || measure.depth() > 0)
                label(mc, cam, pose, buffers, at, 0.44, measure.label(), CHALK);
            height = 0.75;
        }
        Component cancel = Component.translatableWithFallback("exile_core.stockpile.rope.release",
                "%s + %s  ·  Cancel rope", mc.options.keyShift.getTranslatedKeyMessage(), mc.options.keyUse.getTranslatedKeyMessage());
        label(mc, cam, pose, buffers, at, height, cancel, 0xFFFFDE81);
    }

    /** The span the held rope would make to the post pointed at, what it costs, and the stockpile it would close. */
    private static void preview(Minecraft mc, Camera cam, PoseStack pose, MultiBufferSource.BufferSource buffers, ClientLevel level,
                                LocalPlayer me, Held h, StickPostBlockEntity from, StickPostBlockEntity to, boolean marks) {
        BlockPos a = h.post(), b = to.getBlockPos();
        RopeSpan plan = RopeSpan.between(level, from, to, h.maxSide());
        int have = Ropes.cordageIn(me.getInventory());
        for (var entry : NearbyPanel.supplies().entrySet()) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(entry.getKey());
            if (item.getDefaultInstance().is(StockpileRegistry.CORDAGE))
                have += (int) Math.min(Integer.MAX_VALUE - have, entry.getValue());
        }
        boolean enough = me.getAbilities().instabuild || have >= plan.cost();
        boolean straight = (a.getX() == b.getX() || a.getZ() == b.getZ()) && a.distManhattan(b) >= 2;
        boolean rectangle = plan.loop() == null || plan.floor() != null;
        boolean ok = plan.refusal() == null && enough && straight && rectangle;
        Vec3 c = cam.getPosition();
        span(pose, buffers, level, c, top(a), top(b), ok ? PLAIN : WRONG, SPAN_ALPHA, true);
        if (!marks) return;
        Ropes.Corners box = plan.floor();
        if (ok && box != null) {
            CordonMesh.floor(buffers.getBuffer(RenderType.entityTranslucent(CordonMesh.FLOOR)), pose.last(), level,
                    c.x, c.y, c.z, box.x0() + 1, box.z0() + 1, box.x1(), box.z1(), box.y(), FLOOR_ALPHA);
        }
        badge(mc, cam, pose, buffers, b, cordage(me), plan.cost(), !ok);
        Component line = description(plan, have, enough, straight, rectangle);
        label(mc, cam, pose, buffers, b, 1.64, line, ok || !plan.measure().fits() ? CHALK : RED_INK);
    }

    private static Component description(RopeSpan plan, int have, boolean enough, boolean straight, boolean rectangle) {
        if (!plan.measure().fits()) return plan.measure().label();
        if (plan.refusal() == Why.PLACE) return Component.translatable("exile_core.stockpile.rope.not_level");
        if (plan.refusal() == Why.FULL) return Component.translatable("exile_core.stockpile.rope.full");
        if (plan.refusal() == Why.DONE) return Component.translatable("exile_core.stockpile.rope.already");
        if (!enough) return Component.translatableWithFallback("exile_core.stockpile.rope.short", "! Cordage %s/%s", have, plan.cost());
        if (!rectangle) return Component.translatable("exile_core.stockpile.not_rectangle");
        if (!straight) return Component.translatableWithFallback("exile_core.stockpile.rope.align", "Leave a straight gap of at least one block.");
        return plan.measure().label();
    }

    /** Keep the two lines legible against bright sky and dark terrain, including at the edge of reach. */
    private static void label(Minecraft mc, Camera cam, PoseStack pose, MultiBufferSource buffers, BlockPos post,
                              double height, Component text, int color) {
        Vec3 c = cam.getPosition();
        Font font = mc.font;
        int width = font.width(text);
        float scale = Math.min(0.019f, 2.6f / Math.max(1, width));
        pose.pushPose();
        pose.translate(post.getX() + 0.5 - c.x, post.getY() + height - c.y, post.getZ() + 0.5 - c.z);
        pose.mulPose(cam.rotation());
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -width / 2f, 0, color, false, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0xE51B1510, LightTexture.FULL_BRIGHT);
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
