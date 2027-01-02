package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.ui.client.machine.WorkingParts;
import com.cybersicilian.exile_core.ui.client.machine.ActivityMotion;
import com.cybersicilian.exile_core.ui.client.machine.ProductionMotion;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormLook;
import com.cybersicilian.exile_core.multiblock.form.FormedBody;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.StrokeTrack;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws what a formed machine's body shows (#2547; {@link FormedBody}), from {@link FormedMasterRenderer}:
 * <ul>
 *   <li>Forming: over {@link FormedBody#FORM_TICKS} the frame's blocks draw in and the model drops and settles; at the
 *       end a clank. Unforming plays it back ({@link FormPlayback}).</li>
 *   <li>State: working and hot glow (drawn brighter), working moves the signature part and plays the machine's own
 *       loop ({@link FormLook.Working}), hot smokes, stopped stands still with its why-mark over the machine. What
 *       the definition's {@code "dress"} names is drawn by state and by the machine's data ({@link FormLook.Dress},
 *       #2550): a fire, a level through a slit, what hangs in it.</li>
 *   <li>Upgrades: each one that counts is bolted on with a bracket of the machine's trim, between it and the frame.</li>
 *   <li>Grade: the trim (a plinth band round the frame's lowest cells) is the material of the era its cores lift it
 *       to: the model {@code exile_core:formed/trim_<era>}, and {@code formed/bracket_<era>} for the brackets
 *       (#2614). A plain block stands in only where a model is missing.</li>
 * </ul>
 */
public final class FormedBodyRenderer {
    /** How far the model drops into place as it forms, in blocks. */
    static final float DROP = 0.35f;
    /** The why-mark's half size and how far over the machine's top it hangs. */
    private static final float MARK_HALF = 0.22f, MARK_RISE = 0.7f;
    private static final float BRACKET = 0.22f, BAND = 2 / 16f;
    /**
     * The trim's plain block per era (docs/multiblock-look-and-panels.md § The four eras: timber lashings, brass and
     * copper fittings, steel plate, gilt), the fallback where an era's {@code formed/trim_<era>} or
     * {@code formed/bracket_<era>} model is missing (a resource pack that drops them).
     */
    private static final Map<MachinePanel.Era, BlockState> TRIM = new EnumMap<>(Map.of(
            MachinePanel.Era.HEARTH, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(),
            MachinePanel.Era.MILL, Blocks.CUT_COPPER.defaultBlockState(),
            MachinePanel.Era.FOUNDRY, Blocks.IRON_BLOCK.defaultBlockState(),
            MachinePanel.Era.STAR, Blocks.GOLD_BLOCK.defaultBlockState()));

    private FormedBodyRenderer() {}

    /** How far forming has played, 0 to 1 (1 when it formed long ago, or before this was kept). */
    static float forming(FormedBody body, Level level, float partial) {
        if (body.formedAt() == Long.MIN_VALUE) return 1f;
        return Mth.clamp((level.getGameTime() - body.formedAt() + partial) / FormedBody.FORM_TICKS, 0f, 1f);
    }

    /** The ease of a settle: fast in, slow at the end. */
    static float ease(float p) { return 1 - (1 - p) * (1 - p); }

    /** The light the body is drawn with: working and hot glow. */
    static int light(FormedBody body, int light) {
        boolean glows = body.state() == MachinePanel.Kind.WORKING || body.state() == MachinePanel.Kind.HOT;
        return glows ? LightTexture.pack(Math.max(LightTexture.block(light), 11), LightTexture.sky(light)) : light;
    }

    private static float strokePhase(FormedMasterBlockEntity be, Level level, float partial) {
        if (be.body().state()!=MachinePanel.Kind.WORKING) return 1f;
        int period = Math.max(1, be.data().getInt("stroke_period"));
        long left = be.data().getLong("stroke_ready") - level.getGameTime();
        return Mth.clamp(1f - (left - partial) / period, 0f, 1f);
    }

    /**
     * The signature part, in the pose the formed model is drawn in (turned with the machine): moving about its pin while
     * the machine works, still otherwise.
     */
    static void signature(FormedMasterBlockEntity be, BlockRenderDispatcher blocks, float partial, PoseStack pose,
                          MultiBufferSource buffers, int light) {
        signature(be,blocks,partial,pose,buffers,light,Float.NaN);
    }

    /** The panel supplies its interpolated cycle, including a latched stop. The world uses the native timers. */
    static void signature(FormedMasterBlockEntity be, BlockRenderDispatcher blocks, float partial, PoseStack pose,
                          MultiBufferSource buffers, int light, float phaseOverride) {
        signature(be,blocks,partial,pose,buffers,light,phaseOverride,null);
    }

    static void signature(FormedMasterBlockEntity be, BlockRenderDispatcher blocks, float partial, PoseStack pose,
                          MultiBufferSource buffers, int light, float phaseOverride, @Nullable ProcessDisplay.Contact contact) {
        FormLook.Signature s = be.body().look().signature().orElse(null);
        Level level = be.getLevel();
        if (level == null) return;
        var motion=contact!=null && contact.motion!=null?contact.motion:
                ActivityMotion.draw(be,partial,pose,buffers,light,!Float.isNaN(phaseOverride));
        if (s==null || motion!=null && motion.ownsModel()) return;
        BakedModel model = FormedMasterRenderer.model(s.model());
        if (model == null) return;
        if (BasinRenderer.draw(be,s,model,blocks,partial,pose,buffers,light)) return;
        var coupled = WorkingParts.draw(be,s,partial,pose,buffers,light,!Float.isNaN(phaseOverride),
                contact==null?null:contact.view.job(),contact==null?null:contact.view.bed(),
                contact==null?null:contact.view.stock());
        if (contact!=null && coupled!=null) contact.seat=coupled.seat();
        float angle = 0f;
        if (Float.isNaN(phaseOverride)) {
            var route=ProcessRoutes.get(be.model());
            if (route!=null && route.timed()) phaseOverride=ProcessDisplay.advance(be,level.getGameTime(),partial);
            if (route!=null && route.action()==ProcessRoutes.Action.ASSEMBLE)
                phaseOverride=ProcessDisplay.view(be,route).job().phase(level.getGameTime(),partial);
            if (route!=null && route.action()==ProcessRoutes.Action.CURE) {
                var job=ProcessDisplay.view(be,route).job();
                phaseOverride=job.inputs().isEmpty()?job.phase(level.getGameTime(),partial):1;
            }
        }
        var cutting=SawLine.sample(be,ProcessRoutes.get(be.model()),partial);
        if (motion!=null) {
            angle=motion.stroke();
        } else if (cutting!=null) {
            angle=cutting.angle();
        } else if (coupled != null) {
            angle = coupled.pixels();
        } else if (be.data().getBoolean("hand_process")) {
            // A real stroke starts immediately. Accelerate, coast, settle exactly at the rest pose, even on a long-lived world.
            float t = Float.isNaN(phaseOverride) ? strokePhase(be, level, partial) : phaseOverride;
            if (t > 0 && t < 1) {
                float phase = t * t * (3 - 2 * t);
                var track = be.body().stroke();
                if (track != StrokeTrack.NONE)
                    angle = track.sample(t) * (s.motion() == FormLook.Motion.SPIN ? 360f : s.swing());
                else angle = switch (s.motion()) {
                    case SPIN -> 360f * phase;
                    case LIFT -> s.swing() * Mth.sin(phase * Mth.PI);
                    case ROCK -> s.swing() * Mth.sin(phase * Mth.TWO_PI);
                    case SLIDE -> s.swing() * (0.5f - 0.5f * Mth.cos(phase * Mth.TWO_PI));
                };
            }
        } else if (!Float.isNaN(phaseOverride)) {
            angle = switch (s.motion()) {
                case SPIN -> 360f * phaseOverride;
                case LIFT -> s.swing() * Mth.sin(phaseOverride * Mth.PI);
                case ROCK -> s.swing() * Mth.sin(phaseOverride * Mth.TWO_PI);
                case SLIDE -> s.swing() * (.5f - .5f * Mth.cos(phaseOverride * Mth.TWO_PI));
            };
        } else if (be.body().moving(be, level.getGameTime())) {
            int cycle = s.cycle().isEmpty() ? 0 : be.data().getInt(s.cycle());
            long beat = s.beat().isEmpty() ? 0 : be.data().getLong(s.beat());
            angle = s.angle((double) level.getGameTime() + partial, cycle, beat);
        }
        pose.pushPose();
        if (motion!=null) {
            var delta=motion.offset();
            pose.translate(delta.x/16,delta.y/16,delta.z/16);
        }
        if (coupled != null) pose.translate(0,coupled.rise(),0);
        pose.translate(s.px() / 16f, s.py() / 16f, s.pz() / 16f);
        if (s.motion() == FormLook.Motion.SLIDE) {   // to and fro along the axis, in pixels (#2550)
            float by = angle / 16f;
            pose.translate(s.axis() == Direction.Axis.X ? by : 0, s.axis() == Direction.Axis.Y ? by : 0, s.axis() == Direction.Axis.Z ? by : 0);
        } else pose.mulPose(switch (s.axis()) {
            case X -> Axis.XP.rotationDegrees(angle);
            case Y -> Axis.YP.rotationDegrees(angle);
            case Z -> Axis.ZP.rotationDegrees(angle);
        });
        if (motion!=null && motion.pitch()!=0) pose.mulPose(Axis.XP.rotationDegrees(motion.pitch()));
        if (motion!=null && motion.spin()!=0) pose.mulPose(Axis.ZP.rotationDegrees(motion.spin()));
        if (s.scale() > 0) {   // a model authored about its own centre, set on the pivot and scaled
            float scale = s.scale() * Mth.clamp(be.data().getFloat("signature_scale"), 1f, 2f);
            pose.scale(scale, scale, scale);
            pose.translate(-0.5f, -0.5f, -0.5f);
        } else pose.translate(-s.px() / 16f, -s.py() / 16f, -s.pz() / 16f);
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model,
                1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /**
     * Sets the pose for a model in the body's space: as authored for a machine with no {@link FormLook.Body}, else about
     * the model's own centre, on the body's place and at its scale (#2550). The pose is the one the formed model is
     * drawn in (turned with the machine).
     */
    static void bodySpace(FormedMasterBlockEntity be, PoseStack pose) {
        FormLook.Body b = be.body().look().body().orElse(null);
        if (b == null) return;
        pose.translate(b.px() / 16f, b.py() / 16f, b.pz() / 16f);
        pose.scale(b.scale(), b.scale(), b.scale());
        pose.translate(-0.5f, -0.5f, -0.5f);
    }

    /**
     * The state on the body (look rule 4, #2550): each of the look's dressings that shows now, in the pose the formed
     * model is drawn in. A level is drawn up from its base, a slide moved along its axis, a lit one full bright.
     */
    static void dressings(FormedMasterBlockEntity be, BlockRenderDispatcher blocks, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Level level=be.getLevel();
        if (level!=null) dressings(be,blocks,partial,pose,buffers,light,Float.NaN,be.body().moving(be,level.getGameTime()));
    }

    static void dressings(FormedMasterBlockEntity be, BlockRenderDispatcher blocks, float partial, PoseStack pose,
                          MultiBufferSource buffers, int light, float phaseOverride, boolean moving) {
        Level level = be.getLevel();
        if (level == null || be.body().look().dress().isEmpty()) return;
        long now = level.getGameTime();
        var route=ProcessRoutes.get(be.model());
        for (FormLook.Dress d : be.body().look().dress()) {
            if (ActivityMotion.replaces(be,d.model())) continue;
            if (route!=null && d.model().equals(route.standIn())) continue;
            if (!moving && (d.when().contains("until:stroke_ready")
                    || !Float.isNaN(phaseOverride) && d.when().contains("working"))) continue;
            if (!d.shows(be.body().state(), be.data(), now)) continue;
            float fill = ProductionMotion.level(be,d.model(),d.fill(be.data()));
            if (fill <= 0f) continue;
            BakedModel model = FormedMasterRenderer.model(d.model());
            if (model == null) continue;
            pose.pushPose();
            float by;
            float observed=Float.isNaN(phaseOverride)?partial:
                    net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            var cutting=SawLine.sample(be,route,observed);
            var reading=ActivityMotion.indicator(be,d.model());
            float guided=route!=null && (d.slide().startsWith("$") || d.slide().equals("row"))
                    ?ProductionMotion.slide(be,d.model(),d.step(),now,observed,ProcessDisplay.view(be,route)):Float.NaN;
            if (Float.isFinite(guided) && !d.slide().equals("$turn")) {
                by=guided/16f;
                double height=ProductionMotion.raise(be,d.model(),now,observed,ProcessDisplay.view(be,route));
                if (height!=0) pose.translate(0,height/16,0);
            } else if (Float.isFinite(reading) && d.slide().equals("$cycle")) {
                by=reading*d.step()/16f;
            } else if (cutting!=null && d.slide().equals("$cycle") && d.model().equals(cutting.tool().carriage())
                    && d.axis()==Direction.Axis.X) {
                by=cutting.slide();
            } else if (d.slide().equals("$turn") && be.body().look().signature().isPresent()) {
                var pin = be.body().look().signature().orElseThrow();
                float t = Float.isNaN(phaseOverride) ? strokePhase(be, level, partial) : phaseOverride;
                float degrees = Float.isFinite(guided)?guided:t > 0 && t < 1 ? d.step() * be.body().stroke().sample(t) : 0;
                pose.translate(pin.px()/16f, pin.py()/16f, pin.pz()/16f);
                pose.mulPose(switch (d.axis()) {
                    case X -> Axis.XP.rotationDegrees(degrees);
                    case Y -> Axis.YP.rotationDegrees(degrees);
                    case Z -> Axis.ZP.rotationDegrees(degrees);
                });
                pose.translate(-pin.px()/16f, -pin.py()/16f, -pin.pz()/16f);
                by = 0;
            } else if (d.slide().equals("$cycle")) {
                // The companion mechanism follows the machine's work cycle, including timed jobs.
                var signature = be.body().look().signature().orElse(null);
                int cycle = signature == null || signature.cycle().isEmpty() ? 0 : be.data().getInt(signature.cycle());
                int period = cycle > 0 ? cycle : FormLook.DEFAULT_CYCLE;
                float phase = Float.isNaN(phaseOverride) ? ((now % period) + partial) / period : phaseOverride;
                // A paired batch clock supplies the same parked position as the panel on a stop.
                // Timed material routes own their own feed coordinate instead.
                double clock = com.cybersicilian.exile_core.multiblock.panel.BatchClock.position(be.data(),now,partial);
                boolean clockPose = Float.isNaN(phaseOverride) && (route==null || !route.timed())
                        && Double.isFinite(clock) && (moving
                        || com.cybersicilian.exile_core.multiblock.panel.BatchClock.parkedForDisplay(be.data()));
                if (clockPose) phase=(float)clock;
                if (route!=null && route.timed() && Float.isNaN(phaseOverride)) phase=ProcessDisplay.advance(be,now,partial)*.5f;
                if (route!=null && route.action()==ProcessRoutes.Action.ASSEMBLE && Float.isNaN(phaseOverride)) {
                    // The claw seats the components before the ram descends.
                    float paid=ProcessDisplay.view(be,route).job().phase(now,partial);
                    by=d.step()*Mth.sin(Math.min(1,paid/.32f)*Mth.PI)/16f;
                } else by = !Float.isNaN(phaseOverride) || clockPose || be.body().moving(be, now) || route!=null && route.timed()
                        ? d.step() * (.5f - .5f * Mth.cos(phase * Mth.TWO_PI)) / 16f : 0;
            } else if (d.slide().equals("$stroke") || d.slide().equals("$pulse")) {
                float t = Float.isNaN(phaseOverride) ? strokePhase(be, level, partial) : phaseOverride;
                float amount = 0;
                if (t > 0 && t < 1) {
                    float rise = Mth.sin(t * Mth.PI);
                    amount = d.slide().equals("$pulse") ? rise * rise : be.body().stroke().sample(t);
                }
                by = d.step() * amount / 16f;
            } else by = d.slid(be.data()) / 16f;
            if (by != 0f) pose.translate(d.axis() == Direction.Axis.X ? by : 0, d.axis() == Direction.Axis.Y ? by : 0, d.axis() == Direction.Axis.Z ? by : 0);
            // The gantry traveller shares the carriage's rail position.
            if (d.slide().equals("gantry_head_column"))
                pose.translate(0, 0, -be.data().getInt("gantry_head_row"));
            if (fill < 1f) {
                pose.translate(0, d.base() / 16f, 0);
                pose.scale(1f, fill, 1f);
                pose.translate(0, -d.base() / 16f, 0);
            }
            bodySpace(be, pose);
            blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model,
                    1f, 1f, 1f, d.lit() ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    /** Trim, fitted upgrades, the why-mark and the working loop; the pose at the controller cell's corner, world axes. */
    static void dress(FormedMasterBlockEntity be, BlockRenderDispatcher blocks, float partial, PoseStack pose,
                      MultiBufferSource buffers, int light) {
        Level level = be.getLevel();
        if (level == null) return;
        FormedBody body = be.body();
        MachinePanel.Era era = MachinePanel.Era.ofAct(body.grade());
        BlockState trim = TRIM.get(era);
        BakedModel trimModel = FormedMasterRenderer.model("exile_core:formed/trim_" + era.id());
        BakedModel bracketModel = FormedMasterRenderer.model("exile_core:formed/bracket_" + era.id());
        // Workshop bodies have individual feet, rails or a hearth. Keep the grade on fitted brackets.
        if (!be.data().getBoolean("hand_process")) trim(be, blocks, pose, buffers, light, trim, trimModel);
        for (BlockPos up : body.fitted()) bracket(be, blocks, pose, buffers, light, trim, bracketModel, up);
        if (body.why() != null && forming(body, level, partial) >= 1f) mark(be, pose, buffers, body.why());
        if (forming(body, level, partial) >= 1f) FittingRenderer.draw(be, level, partial, pose, buffers);
        sounds(be, level, partial);
    }

    /** A plinth band round each of the frame's lowest cells, in the grade's trim. */
    private static void trim(FormedMasterBlockEntity be, BlockRenderDispatcher blocks, PoseStack pose, MultiBufferSource buffers,
                             int light, BlockState trim, @Nullable BakedModel model) {
        int low = be.originals().keySet().stream().mapToInt(BlockPos::getY).min().orElse(0);
        for (Map.Entry<BlockPos, BlockState> cell : be.originals().entrySet()) {
            BlockPos o = cell.getKey();
            if (o.getY() != low || cell.getValue().isAir()) continue;
            pose.pushPose();
            pose.translate(o.getX() - 0.01f, o.getY() - 0.01f, o.getZ() - 0.01f);
            if (model != null) {
                blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model,
                        1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY);
            } else {
                pose.scale(1.02f, BAND, 1.02f);
                blocks.renderSingleBlock(trim, pose, buffers, light, OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
        }
    }

    /** A bracket of trim on the face between a counted upgrade and the frame cell it stands against. */
    private static void bracket(FormedMasterBlockEntity be, BlockRenderDispatcher blocks, PoseStack pose, MultiBufferSource buffers,
                                int light, BlockState trim, @Nullable BakedModel model, BlockPos up) {
        for (Direction d : Direction.values()) {
            BlockPos frame = up.relative(d);
            if (!be.originals().containsKey(frame)) continue;
            float x = up.getX() + 0.5f + d.getStepX() * 0.5f, y = up.getY() + 0.5f + d.getStepY() * 0.5f, z = up.getZ() + 0.5f + d.getStepZ() * 0.5f;
            pose.pushPose();
            pose.translate(x - BRACKET / 2, y - BRACKET / 2, z - BRACKET / 2);
            pose.scale(BRACKET, BRACKET, BRACKET);
            if (model != null) {
                blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model,
                        1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY);
            } else {
                blocks.renderSingleBlock(trim, pose, buffers, light, OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
            return;
        }
    }

    /** The why-mark over the machine's top, facing the camera, full bright. */
    private static void mark(FormedMasterBlockEntity be, PoseStack pose, MultiBufferSource buffers, Why why) {
        BlockPos at = be.getBlockPos();
        var box = be.renderBox();
        pose.pushPose();
        pose.translate((box.minX + box.maxX) / 2 - at.getX(), box.maxY - 1 - at.getY() + MARK_RISE, (box.minZ + box.maxZ) / 2 - at.getZ());
        pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());   // as the tells face the camera
        Matrix4f m = pose.last().pose();
        VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(why.sprite()));
        corner(v, m, -MARK_HALF, MARK_HALF, 0, 0);
        corner(v, m, -MARK_HALF, -MARK_HALF, 0, 1);
        corner(v, m, MARK_HALF, -MARK_HALF, 1, 1);
        corner(v, m, MARK_HALF, MARK_HALF, 1, 0);
        pose.popPose();
    }

    private static void corner(VertexConsumer v, Matrix4f m, float x, float y, float u, float t) {
        v.addVertex(m, x, y, 0).setColor(0xFFFFFFFF).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    /** The forming's clank once it settles; the working loop while it works; smoke while it runs hot. */
    private static void sounds(FormedMasterBlockEntity be, Level level, float partial) {
        FormedBody body = be.body();
        long now = level.getGameTime();
        BlockPos pos = be.getBlockPos();
        if (!body.settled() && forming(body, level, partial) >= 1f) {
            body.settle();
            if (now - body.formedAt() < FormedBody.FORM_TICKS + 40)
                level.playLocalSound(pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.5f, 0.7f, false);
        }
        Vector3f at = pin(be);
        if (body.state() == MachinePanel.Kind.HOT && body.loopDue(now, 10))
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + at.x, pos.getY() + at.y + 0.5, pos.getZ() + at.z, 0, 0.04, 0);
        FormLook.Working w = body.look().working().orElse(null);
        if (w == null || !body.moving(be, now) || !body.loopDue(now, w.every())) return;
        ResourceLocation sound = ResourceLocation.tryParse(w.sound());
        // played by its sounds.json name, so a machine's loop needs only its entry and file, no registration
        SoundEvent event = sound == null || w.sound().isEmpty() ? null : SoundEvent.createVariableRangeEvent(sound);
        if (event != null) level.playLocalSound(pos.getX() + at.x, pos.getY() + at.y, pos.getZ() + at.z, event, SoundSource.BLOCKS, 0.6f, 1f, false);
        ResourceLocation particle = ResourceLocation.tryParse(w.particle());
        if (particle != null && BuiltInRegistries.PARTICLE_TYPE.get(particle) instanceof ParticleOptions p)
            for (int i = 0; i < 4; i++) level.addParticle(p, pos.getX() + at.x, pos.getY() + at.y, pos.getZ() + at.z,
                    (level.random.nextFloat() - 0.5f) * 0.1f, 0.05f, (level.random.nextFloat() - 0.5f) * 0.1f);
    }

    /** Where the signature's pin stands, from the controller cell's corner in world axes (the cell's middle without one). */
    static Vector3f pin(FormedMasterBlockEntity be) {
        FormLook.Signature s = be.body().look().signature().orElse(null);
        if (s == null) return new Vector3f(0.5f, 0.5f, 0.5f);
        Vector3f v = new Vector3f(s.px() / 16f - 0.5f, s.py() / 16f, s.pz() / 16f - 0.5f);
        Axis.YP.rotationDegrees(-90f * be.rotation()).transform(v);
        return v.add(0.5f, 0, 0.5f);
    }
}
