package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile.rules.boss.TrainSet.Doing;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarEntity;
import com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarView;
import com.cybersicilian.exile_frontier.client.model.HundredcarGeoModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Draws the Hundredcar (docs/bosses/30-hundredcar.md § The path buffer, #3078): the head as any boss
 * ({@link BossGeoRenderer}), pitched as it climbs and dives, and behind it every car of every piece, each the one
 * shared car model ({@code geo/entity/hundredcar_car.geo.json}) set on its place along the piece's path
 * ({@link HundredcarView}). The cars are not entities and play no clips: what a car shows is driven here from what
 * its piece is doing. Its hopper lid tips for a Spoil Cast and stands open on a stalled or burning piece, its lenses
 * light while they charge and fire, its lamp burns amber on the last cars of a train (where a cut burns out), a cut
 * piece's lead car turns its cutter out, and a burning piece's cars sink. A car inside solid ground is not drawn:
 * the ground is its water, and the crest over it is the server's dust.
 *
 * <p>Not compiled, never seen (#3078): the bones' signs (which way a lid tips) want a look in game.
 */
public class HundredcarRenderer extends BossGeoRenderer<HundredcarEntity> {
    private static final ResourceLocation CAR_MODEL = ExileFrontier.id("geo/entity/hundredcar_car.geo.json");
    private static final ResourceLocation CAR_SKIN = ExileFrontier.id("textures/entity/hundredcar_car.png");
    private static final ResourceLocation CAR_GLOW = ExileFrontier.id("textures/entity/hundredcar_car_glowmask.png");
    /** Blocks from the camera's entity past which a car is left out. */
    private static final double FAR = 160.0;
    private static final int WHITE = 0xFFFFFFFF;
    /** Radians: a lid tipped for a cast, and thrown open on a stalled or burning car. */
    private static final float LID_TIP = 1.24F, LID_OPEN = 1.9F;
    private static final int TURN_OUT_TICKS = 30, STALL_TICKS = 24, BURN_TICKS = 40;

    private final BlockRenderDispatcher blocks;

    public HundredcarRenderer(EntityRendererProvider.Context context) {
        super(context, new HundredcarGeoModel(), 0.0F);
        blocks = context.getBlockRenderDispatcher();
    }

    /** The head pitches about its middle: it climbs out of a breach and dives nose first. */
    @Override
    protected void applyRotations(HundredcarEntity head, PoseStack pose, float age, float yaw, float partial, float scale) {
        super.applyRotations(head, pose, age, yaw, partial, scale);
        float pitch = Mth.lerp(partial, head.xRotO, head.getXRot());
        float mid = head.getBbHeight() / 2.0F;
        pose.translate(0.0F, mid, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(-pitch)); // the front is -z: a negative turn about +x tips the nose down
        pose.translate(0.0F, -mid, 0.0F);
    }

    @Override
    public void render(HundredcarEntity head, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(head, yaw, partial, pose, buffers, light);
        BakedGeoModel car = GeckoLibCache.getBakedModels().get(CAR_MODEL);
        if (car == null) return;
        Vec3 origin = new Vec3(Mth.lerp(partial, head.xo, head.getX()), Mth.lerp(partial, head.yo, head.getY()),
                Mth.lerp(partial, head.zo, head.getZ()));
        Vec3 crown = origin.add(0.0, head.getBbHeight() / 2.0, 0.0);
        Vec3 eye = entityRenderDispatcher.camera.getPosition();
        Level level = head.level();
        for (HundredcarView.PieceView piece : HundredcarView.of(head.getId())) {
            if (piece.path.head() == null) continue;
            // the piece the head rides: its first car is the head itself
            Vec3 first = piece.car(0);
            int from = piece.doing == Doing.RUNS && first.distanceToSqr(crown) < 16.0 ? 1 : 0;
            for (int n = from; n < piece.cars(); n++) {
                Vec3 at = piece.car(n);
                if (at.distanceToSqr(eye) > FAR * FAR) continue;
                BlockPos in = BlockPos.containing(at.x, at.y + 0.9, at.z);
                if (!clear(level, in)) continue; // swimming: only its crest shows
                Vec3 facing = piece.facing(n);
                if (facing == null) facing = new Vec3(0.0, 0.0, 1.0);
                drive(car, piece, n, from == 0 && n == 0, partial);
                pose.pushPose();
                pose.translate(at.x - origin.x, at.y - origin.y, at.z - origin.z);
                float turn = (float) (Mth.atan2(-facing.x, facing.z) * Mth.RAD_TO_DEG);
                float climb = (float) (Math.asin(Mth.clamp(facing.y, -1.0, 1.0)) * Mth.RAD_TO_DEG);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F - turn));
                pose.mulPose(Axis.XP.rotationDegrees(climb)); // the front is -z: a positive turn about +x lifts the nose
                pose.translate(0.0F, -1.0F, 0.0F); // the model stands on its floor; a car's place is its middle
                int lit = LevelRenderer.getLightColor(level, in);
                draw(car, head, pose, buffers, RenderType.entityTranslucent(CAR_SKIN), partial, lit);
                glow(car, piece, n);
                draw(car, head, pose, buffers, RenderType.entityTranslucentEmissive(CAR_GLOW), partial, LightTexture.FULL_BRIGHT);
                pose.popPose();
                if (n > 0 && piece.open(n - 1)) {
                    pin(level, pose, buffers, origin, piece.car(n - 1), at, turn, piece.amber(n - 1), piece.lastShortPin(n - 1), piece.wear(n - 1));
                }
            }
        }
        car.getBone("car_lens_l").ifPresent(b -> b.setHidden(false));
        car.getBone("car_lens_r").ifPresent(b -> b.setHidden(false));
        car.getBone("car_lamp").ifPresent(b -> b.setHidden(false));
    }

    private static boolean clear(Level level, BlockPos sample) {
        return !level.isOutsideBuildHeight(sample) && level.hasChunkAt(sample)
                && !level.getBlockState(sample).isSolidRender(level, sample);
    }

    /** A single post at the hit box. A short rear gets a cross head visible from either side or end. */
    private void pin(Level level, PoseStack pose, MultiBufferSource buffers, Vec3 origin, Vec3 a, Vec3 b,
            float turn, boolean shortRear, boolean lastShort, int wear) {
        Vec3 at = a.add(b).scale(0.5);
        BlockPos top = BlockPos.containing(at.add(0, lastShort ? 1.82 : 1.52, 0));
        if (!clear(level, BlockPos.containing(a.add(0, 0.9, 0))) || !clear(level, BlockPos.containing(at))
                || !clear(level, BlockPos.containing(at.add(0, 0.9, 0))) || !clear(level, top)) return;
        int light = LevelRenderer.getLightColor(level, top);
        pose.pushPose();
        pose.translate(at.x - origin.x, at.y - origin.y, at.z - origin.z);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - turn));
        iron(pose, buffers, light, 0.57F, 0.16F, shortRear ? 0.80F : 0.95F, 0.16F);
        // Count low collars without mistaking them for the wide cross-head of a short tail.
        for (int i = 0; i < wear; i++) iron(pose, buffers, light, 0.72F + i * 0.30F, 0.37F, 0.12F, 0.37F);
        if (shortRear) {
            iron(pose, buffers, light, 1.37F, 0.82F, 0.15F, 0.18F);
            iron(pose, buffers, light, 1.38F, 0.18F, 0.13F, 0.82F);
            // A second, higher cross marks exactly eleven cars behind this pin.
            if (lastShort) {
                iron(pose, buffers, light, 1.67F, 0.82F, 0.15F, 0.18F);
                iron(pose, buffers, light, 1.68F, 0.18F, 0.13F, 0.82F);
            }
        }
        pose.popPose();
    }

    private void iron(PoseStack pose, MultiBufferSource buffers, int light, float lift, float x, float y, float z) {
        pose.pushPose();
        pose.translate(-x / 2, lift, -z / 2);
        pose.scale(x, y, z);
        blocks.renderSingleBlock(Blocks.IRON_BLOCK.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private void draw(BakedGeoModel car, HundredcarEntity head, PoseStack pose, MultiBufferSource buffers, RenderType type,
            float partial, int light) {
        VertexConsumer buffer = buffers.getBuffer(type);
        for (GeoBone bone : car.topLevelBones()) {
            renderRecursively(pose, head, bone, type, buffers, buffer, true, partial, light, OverlayTexture.NO_OVERLAY, WHITE);
        }
    }

    private static float ease(int age, float partial, int ticks) {
        float t = Mth.clamp((age + partial) / ticks, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** Sets the shared car model's bones for car {@code n} of {@code piece}; {@code lead} is a cut piece's first car. */
    private static void drive(BakedGeoModel car, HundredcarView.PieceView piece, int n, boolean lead, float partial) {
        Doing doing = piece.doing;
        float lid = piece.lids.get(n) ? LID_TIP : 0.0F;
        float sink = 0.0F;
        if (doing == Doing.STALLS || doing == Doing.CRAWLS) lid = LID_OPEN * ease(piece.age, partial, STALL_TICKS);
        if (doing == Doing.BURNS) {
            // the burnout runs down the piece from its head: each car goes a little after the one before it
            float gone = ease(piece.age - n * BURN_TICKS / Math.max(1, piece.cars()), partial, BURN_TICKS / 2);
            lid = LID_OPEN;
            sink = 4.0F * gone;
        }
        float tip = lid, drop = sink;
        car.getBone("car_hopper_lid").ifPresent(b -> b.setRotX(b.getInitialSnapshot().getRotX() + tip));
        car.getBone("car_body").ifPresent(b -> b.setPosY(b.getInitialSnapshot().getOffsetY() - drop));
        // a cut piece's lead car unfolds its cutter into a small crown
        float out = !lead ? 0.0F : doing == Doing.TURNS_OUT ? ease(piece.age, partial, TURN_OUT_TICKS) : doing == Doing.RUNS ? 1.0F : 0.0F;
        car.getBone("car_cutter_folded").ifPresent(b -> {
            b.setRotX(b.getInitialSnapshot().getRotX() - Mth.HALF_PI * out);
            b.setPosY(b.getInitialSnapshot().getOffsetY() + 8.0F * out);
            b.setPosZ(b.getInitialSnapshot().getOffsetZ() - 3.0F * out);
        });
        car.getBone("car_lens_l").ifPresent(b -> b.setHidden(false));
        car.getBone("car_lens_r").ifPresent(b -> b.setHidden(false));
        car.getBone("car_lamp").ifPresent(b -> b.setHidden(false));
    }

    /** For the glow pass: a lens glows only while it charges or fires, a lamp only on a train's amber cars. */
    private static void glow(BakedGeoModel car, HundredcarView.PieceView piece, int n) {
        boolean lens = piece.lens.get(n) && piece.doing == Doing.RUNS;
        boolean lamp = piece.doing != Doing.BURNS && (piece.amber(n) || n == piece.cars() - 1
                || piece.doing == Doing.CRAWLS && piece.age / 5 % 2 == 0); // a crawling piece's lamps flash
        car.getBone("car_lens_l").ifPresent(b -> b.setHidden(!lens));
        car.getBone("car_lens_r").ifPresent(b -> b.setHidden(!lens));
        car.getBone("car_lamp").ifPresent(b -> b.setHidden(!lamp));
    }
}
