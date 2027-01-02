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
import com.cybersicilian.exile_core.lockpick.LockItems;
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

/** Resolve the working hand once per beat. A replacement tool never inherits the old tool's stroke. */
public record HeldTool(Item item, boolean offhand) {
    private static final TagKey<Item> TONGS = tag("exile_tinkers:forging/tongs");
    private static final TagKey<Item> HAMMERS = tag("exile_tinkers:forging/hammers");
    private static final TagKey<Item> STONES = tag("exile_tinkers:hammerstones");
    private static final TagKey<Item> CARVING = tag("exile_tinkers:carving_knives");
    private static final TagKey<Item> MALLETS = tag("exile_core:tools/soft_mallets");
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
            case POUR, TIP_IN -> vessel(stack, id);
            case CRANK -> stack.is(Tags.Items.TOOLS_WRENCH) || stack.is(MachineBoosts.SCREWDRIVERS);
            case CLAMP -> stack.is(Tags.Items.TOOLS_WRENCH) || stack.is(TONGS) || stack.is(CARVING) || stack.is(STONES) || stack.getItem() instanceof CrucibleItem;
            case QUENCH -> stack.is(TONGS);
            case SHEAR -> stack.is(WireCutters.CUTTERS) || stack.is(Tags.Items.TOOLS_SHEAR) || stack.canPerformAction(ItemAbilities.SHEARS_HARVEST);
            case GRIND -> stack.is(MORTARS) || id.endsWith("pestle");
            case KNEAD -> id.endsWith("rolling_pin");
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

    public static void apply(LivingEntity owner, ItemStack stack, ItemDisplayContext view, PoseStack pose) {
        boolean left;
        switch (view) {
            case FIRST_PERSON_LEFT_HAND, THIRD_PERSON_LEFT_HAND -> left = true;
            case FIRST_PERSON_RIGHT_HAND, THIRD_PERSON_RIGHT_HAND -> left = false;
            default -> { return; }
        }
        BeatsClient.Seen beat = BeatsClient.recent(owner);
        if (beat == null || beat.tool() == null) return;
        HeldTool tool = beat.tool();
        if (tool.offhand != (left != (owner.getMainArm() == HumanoidArm.LEFT)) || !stack.is(tool.item)) return;
        ItemStack current = tool.offhand ? owner.getOffhandItem() : owner.getMainHandItem();
        if (!current.is(tool.item)) return;
        Clips.Clip clip = Clips.get(beat.verb().clip());
        if (clip == null || clip.length() <= 0) return;
        float age = owner.tickCount - beat.at() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float t = age / (20 * clip.length());
        if (t > 0 && t < 1) {
            WorkBeat motion = beat.verb();
            if (motion == WorkBeat.CLAMP && !stack.is(TONGS))
                motion = stack.is(Tags.Items.TOOLS_WRENCH) ? WorkBeat.CRANK
                        : stack.getItem() instanceof CrucibleItem ? WorkBeat.POUR : WorkBeat.TAP;
            stroke(pose, motion, t);
        }
    }

    // Model coordinates, after the display transform. The bellows nozzle and tong pivot lie on the +45° axis.
    private static void squeeze(PoseStack pose, float amount) {
        pose.mulPose(Axis.ZP.rotationDegrees(45));
        pose.scale(1, 1 - amount, 1);
        pose.mulPose(Axis.ZP.rotationDegrees(-45));
    }

    private static float ease(float x) {
        return x * x * (3 - 2 * x);
    }

    private static float pulse(float t, float peak) {
        return ease(t < peak ? t / peak : (1 - t) / (1 - peak));
    }

    private static void stroke(PoseStack pose, WorkBeat verb, float t) {
        float press = pulse(t, .5f);
        float sweep = (float) Math.sin(2 * Math.PI * t) * press;
        float scrub = (float) Math.sin(4 * Math.PI * t) * press;
        switch (verb) {
            case CRANK -> pose.mulPose(Axis.ZP.rotationDegrees(-48 * pulse(t, .6f)));
            case PUMP -> {
                // Hands meet at 0.45 s of the 0.80 s pump. Open slightly on the intake.
                float close = t < .25f ? -.08f * ease(4 * t)
                        : t < .5625f ? -.08f + .55f * ease((t - .25f) / .3125f)
                        : .47f * ease((1 - t) / .4375f);
                squeeze(pose, close);
            }
            case CLAMP, SHEAR, QUENCH -> squeeze(pose, .32f * pulse(t, .38f));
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
