package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.bestiary.SketchingKitItem;
import com.cybersicilian.exile_core.body.Grime;
import com.cybersicilian.exile_core.boost.MachineBoosts;
import com.cybersicilian.exile_core.combat.KnifeBandolier;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.dressing.SifterMesh;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.cybersicilian.exile_core.food.client.BowDrillClient;
import com.cybersicilian.exile_core.lockpick.LockItems;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_core.lumber.Sawing;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.paint.Paints;
import com.cybersicilian.exile_core.pottery.CrucibleItem;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.rockhound.AssayKitItem;
import com.cybersicilian.exile_core.skills.HuntingPerks;
import com.cybersicilian.exile_core.stock.MetalStock;
import com.cybersicilian.exile_core.stoneworks.MasonTable;
import com.cybersicilian.exile_core.wiring.WireCutters;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;
import org.joml.Vector3f;

/** Resolve the working hand once per beat. A replacement tool never inherits the old tool's stroke. */
public record HeldTool(Item item, boolean offhand) {
    private static final TagKey<Item> TONGS = tag("exile_tinkers:forging/tongs");
    private static final TagKey<Item> HAMMERS = tag("exile_tinkers:forging/hammers");
    private static final TagKey<Item> STONES = tag("exile_tinkers:hammerstones");
    private static final TagKey<Item> CARVING = tag("exile_tinkers:carving_knives");
    private static final TagKey<Item> MALLETS = tag("exile_core:tools/soft_mallets");
    static final TagKey<Item> ROLLERS = tag("c:tools/rolling_pin");
    private static final ResourceLocation IE_CUTTER = ResourceLocation.parse("immersiveengineering:wirecutter");
    private static final TagKey<Item> MORTARS = tag("exile_core:kitchen_tools/mortar");

    private static TagKey<Item> tag(String id) {
        return TagKey.create(Registries.ITEM, ResourceLocation.parse(id));
    }

    static HeldTool capture(Entity entity, WorkBeat verb) {
        if (!(entity instanceof LivingEntity living)) return null;
        ItemStack main = living.getMainHandItem(), off = living.getOffhandItem();
        if (matches(main, verb)) return new HeldTool(main.getItem(), false);
        if (matches(off, verb)) return new HeldTool(off.getItem(), true);
        return null;
    }

    private static boolean matches(ItemStack stack, WorkBeat verb) {
        if (stack.isEmpty()) return false;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return switch (verb) {
            case PUMP -> stack.is(AlchemyRegistry.BELLOWS.get());
            case STIR -> stack.is(AlchemyRegistry.PADDLE.get()) || id.endsWith("spoon");
            case POUR -> vessel(stack, id);
            case TIP_IN -> stack.is(AlchemyRegistry.MORTAR.get()) || vessel(stack, id);
            case CRANK -> stack.is(Tags.Items.TOOLS_WRENCH) || stack.is(MachineBoosts.SCREWDRIVERS);
            case CLAMP -> stack.is(Tags.Items.TOOLS_WRENCH) || stack.is(TONGS) || stack.is(CARVING) || stack.is(STONES) || stack.getItem() instanceof CrucibleItem;
            case QUENCH -> stack.is(TONGS);
            case SHEAR -> stack.is(WireCutters.CUTTERS) || stack.is(Tags.Items.TOOLS_SHEAR) || stack.canPerformAction(ItemAbilities.SHEARS_HARVEST);
            case GRIND -> stack.is(MORTARS) || id.endsWith("pestle");
            case KNEAD -> stack.is(ROLLERS) || id.endsWith("rolling_pin");
            case CUT -> stack.is(CARVING) || stack.is(HuntingPerks.KNIVES) || stack.is(KnifeBandolier.KNIVES) || id.endsWith("knife");
            case STRIKE, PULL -> stack.is(FormRegistry.FORMING_HAMMERS) || stack.is(HAMMERS) || stack.is(STONES)
                    || stack.is(MALLETS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.PICKAXES) || id.endsWith("hammer");
            case TAP -> stack.is(MasonTable.CHISELS) || stack.is(MALLETS) || LockItems.isPick(stack) || id.contains("chisel");
            case FILE -> stack.is(MetalStock.FILES);
            case SAW -> stack.is(Sawing.SAWS);
            case ROCK -> SifterMesh.held(stack) != null;
            case NET -> stack.is(CritterNet.NETS) || id.equals("scoop");
            case TILL -> stack.is(ItemTags.HOES) || stack.is(ItemTags.SHOVELS);
            case LIGHT -> stack.is(PotteryRegistry.IGNITERS) || stack.is(CampfireRegistry.BOW_DRILL.get());
            case BRUSH -> stack.is(Paints.PAINT.get()) || stack.is(Grime.SOAPS) || id.endsWith("brush");
            case EXAMINE -> stack.getItem() instanceof AssayKitItem;
            case INSCRIBE -> stack.getItem() instanceof SketchingKitItem || stack.is(Items.FEATHER) || id.endsWith("quill");
            case MILK -> stack.is(Items.BUCKET) || stack.is(Livestock.PAILS);
            case BIND -> id.endsWith("needle") || id.endsWith("awl");
            default -> false;
        };
    }

    private static boolean vessel(ItemStack stack, String id) {
        return stack.is(AlchemyRegistry.LADLE.get()) || stack.is(AlchemyRegistry.FLASK_BODY.get())
                || stack.is(Items.POTION) || stack.is(Items.GLASS_BOTTLE) || stack.is(Livestock.PAILS)
                || stack.getItem() instanceof CrucibleItem || id.endsWith("ladle") || id.endsWith("bucket")
                || id.endsWith("tankard") || id.endsWith("vial") || id.endsWith("flask");
    }

    public static ToolParts apply(LivingEntity owner, ItemStack stack, ItemDisplayContext view, PoseStack pose) {
        boolean left;
        switch (view) {
            case FIRST_PERSON_LEFT_HAND, THIRD_PERSON_LEFT_HAND -> left = true;
            case FIRST_PERSON_RIGHT_HAND, THIRD_PERSON_RIGHT_HAND -> left = false;
            default -> { return null; }
        }
        boolean off = left != (owner.getMainArm() == HumanoidArm.LEFT);
        ItemStack current = off ? owner.getOffhandItem() : owner.getMainHandItem();
        if (current.isEmpty() || !stack.is(current.getItem())) return null;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        boolean survey = stack.is(Survey.BRASS_COMPASS.get()) || stack.is(Survey.SEXTANT.get())
                || stack.is(Survey.THEODOLITE.get());
        if (survey && view.firstPerson()) frame(pose, left, 1);
        if (stack.is(CampfireRegistry.BOW_DRILL.get()) && owner.isUsingItem()
                && owner.getUseItem() == current && !CombatPose.busy(owner))
            return new ToolParts(ToolMechanism.DRILL, BowDrillClient.stroke(owner.getTicksUsingItem() + partial));
        // The painted needle points 37 degrees clockwise from the top of the compass face.
        if (stack.is(Survey.BRASS_COMPASS.get()))
            return new ToolParts(ToolMechanism.COMPASS, owner.getViewYRot(partial) + 180 + 37);
        if (stack.is(Survey.SEXTANT.get()))
            return new ToolParts(ToolMechanism.SEXTANT, sextantAngle(owner, partial));
        if (stack.is(Survey.THEODOLITE.get()))
            return new ToolParts(ToolMechanism.THEODOLITE, scopeAngle(owner, partial));
        BeatsClient.Seen beat = BeatsClient.recent(owner);
        if (beat == null || beat.tool() == null) return null;
        HeldTool tool = beat.tool();
        if (tool.offhand != off || !current.is(tool.item)) return null;
        Clips.Clip clip = Clips.get(beat.verb().clip());
        if (clip == null || clip.length() <= 0) return null;
        float age = owner.tickCount - beat.at() + partial;
        float t = age / (20 * clip.length());
        if (t > 0 && t < 1) {
            if (view.firstPerson()) frame(pose, left, ease(Math.min(1, Math.min(t, 1 - t) * 6)));
            WorkBeat motion = beat.verb();
            if (motion == WorkBeat.CLAMP && !stack.is(TONGS))
                motion = stack.is(Tags.Items.TOOLS_WRENCH) ? WorkBeat.CRANK
                        : stack.getItem() instanceof CrucibleItem ? WorkBeat.POUR : WorkBeat.TAP;
            ToolMechanism mechanism = switch (motion) {
                case GRIND -> stack.is(AlchemyRegistry.MORTAR.get()) ? ToolMechanism.MORTAR : null;
                case TIP_IN -> stack.is(AlchemyRegistry.MORTAR.get()) ? ToolMechanism.LOAD : null;
                case LIGHT -> stack.is(Items.FLINT_AND_STEEL) ? ToolMechanism.STRIKER
                        : stack.is(CampfireRegistry.BOW_DRILL.get()) ? ToolMechanism.DRILL : null;
                case KNEAD -> stack.is(ROLLERS) ? ToolMechanism.ROLLER : null;
                case INSCRIBE -> stack.getItem() instanceof SketchingKitItem ? ToolMechanism.SKETCH : null;
                case EXAMINE -> stack.getItem() instanceof AssayKitItem ? ToolMechanism.ASSAY : null;
                case SHEAR -> IE_CUTTER.equals(BuiltInRegistries.ITEM.getKey(tool.item)) ? ToolMechanism.CUTTER : null;
                default -> null;
            };
            if (mechanism == ToolMechanism.DRILL)
                return new ToolParts(mechanism, drillStroke(t));
            if (mechanism != null) return new ToolParts(mechanism, t);
            ToolJoint joint = switch (motion) {
                case PUMP -> ToolJoint.BELLOWS;
                case CLAMP, QUENCH -> ToolJoint.TONGS;
                case SHEAR -> stack.is(WireCutters.CUTTERS) ? ToolJoint.CUTTERS : ToolJoint.SHEARS;
                default -> null;
            };
            if (joint != null) return new ToolParts(joint, joint.angle(motion, t));
            // A paired grip has already moved the entire tool with both wrists.
            if (off || !owner.getOffhandItem().isEmpty() || TwoHandedTool.kind(stack, beat.verb()) == null)
                stroke(pose, motion, t);
        }
        return null;
    }

    // GameRenderer puts camera rotation on the hand stack and cancels it at draw time.
    // Measure the model centre in view space, then rotate only the correction back.
    private static void frame(PoseStack pose, boolean left, float weight) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
        var matrix = pose.last().pose();
        var centre = camera.transformInverse(matrix.getTranslation(new Vector3f()));
        float side = left ? -1 : 1;
        float inward = Math.max(0, side * centre.x - .39f);
        float up = Math.max(0, -.24f - centre.y);
        float back = Math.max(0, 1.08f + centre.z);
        var shift = camera.transform(centre.set(-side * inward, up, -back).mul(weight));
        matrix.translateLocal(shift.x, shift.y, shift.z);
        // Unroll the handheld display tilt before turning the working face toward the player.
        pose.mulPose(Axis.ZP.rotationDegrees(-side * 25));
        pose.mulPose(Axis.YP.rotationDegrees(side * 52 * weight));
        pose.mulPose(Axis.ZP.rotationDegrees(side * 25));
    }

    static boolean longHandle(ItemStack stack) {
        return !stack.is(STONES) && !stack.is(MALLETS) && (stack.is(HAMMERS)
                || stack.is(ItemTags.AXES) || stack.is(ItemTags.PICKAXES));
    }

    static float sextantAngle(LivingEntity owner, float partial) {
        return 50 * owner.level().getTimeOfDay(partial) - 25;
    }

    static float scopeAngle(LivingEntity owner, float partial) {
        return -owner.getViewXRot(partial) * .35f;
    }

    static float drillStroke(float t) {
        return (float) Math.sin(4 * Math.PI * t) * pulse(t, .5f);
    }

    private static float ease(float x) {
        return x * x * (3 - 2 * x);
    }

    static float pulse(float t, float peak) {
        return ease(t < peak ? t / peak : (1 - t) / (1 - peak));
    }

    private static void stroke(PoseStack pose, WorkBeat verb, float t) {
        float press = pulse(t, .5f);
        float sweep = (float) Math.sin(2 * Math.PI * t) * press;
        float scrub = (float) Math.sin(4 * Math.PI * t) * press;
        switch (verb) {
            case CRANK -> pose.mulPose(Axis.ZP.rotationDegrees(-48 * pulse(t, .6f)));
            case STIR, GRIND -> {
                pose.translate(.09f * sweep, -.055f * press, .055f * scrub);
                pose.mulPose(Axis.ZP.rotationDegrees(17 * sweep));
                pose.mulPose(Axis.XP.rotationDegrees(12 * scrub));
            }
            case POUR, TIP_IN, MILK -> pose.mulPose(Axis.ZP.rotationDegrees(-36 * pulse(t, .63f)));
            case FILE, SAW, KNEAD -> {
                pose.translate(.14f * scrub, -.04f * press, 0);
                if (verb == WorkBeat.KNEAD) pose.mulPose(Axis.XP.rotationDegrees(42 * scrub));
            }
            case TAP, INSCRIBE, BRUSH, BIND -> {
                pose.translate(.055f * scrub, -.05f * press, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(13 * scrub));
            }
            case TILL, STRIKE, CUT, LIGHT -> {
                pose.mulPose(Axis.ZP.rotationDegrees(24 * sweep - 15 * pulse(t, .53f)));
                pose.translate(0, -.07f * press, 0);
            }
            case ROCK, NET, EXAMINE, PULL -> {
                pose.translate(.08f * sweep, .055f * press, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(25 * (verb == WorkBeat.ROCK ? scrub : sweep)));
            }
            default -> { }
        }
    }
}
