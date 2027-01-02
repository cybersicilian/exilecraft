package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.anim.client.ToolJoint.Leaf;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Vector3f;

/** Grip positions in model pixels, measured from the bottom left. Mirror the whole assembly once. */
record ToolGrip(Kind kind, float phase, boolean left) {
    enum Kind {
        MORTAR, LOAD, PUMP, DRILL, ROLLER, SIFTER, SKETCH, ASSAY, STRIKER,
        PADDLE, FILE, TILL, STRIKE, PULL, NET, POUR, MILK, SEXTANT, THEODOLITE
    }

    PoseStack surface(boolean first) {
        var p = new PoseStack();
        float scale = first ? .60f : .56f;
        float wave = (float) Math.sin(4 * Math.PI * phase);
        float envelope = (float) Math.sin(Math.PI * phase);
        float press = envelope * envelope;
        float sweep = press * (float) Math.sin(2 * Math.PI * phase);
        p.translate(0, first ? -.225f : -.36f, first ? -1.05f : -.59f);
        // Turning a sprite over also reverses depth. Preserve forward travel and pitch.
        float forward = left ? -1 : 1;
        if (left) p.mulPose(Axis.YP.rotationDegrees(180));
        switch (kind) {
            case SIFTER -> {
                scale *= .78f;
                p.translate(.095f * wave, .025f * wave * wave, 0);
                p.mulPose(Axis.XP.rotationDegrees(23));
                p.mulPose(Axis.ZP.rotationDegrees(12 * wave));
            }
            case SEXTANT, THEODOLITE -> {
                if (first) {
                    // Leave a clear line of sight above the instrument.
                    scale = .50f;
                    p.translate(0, -.08f, 0);
                } else p.translate(0, .065f, .055f * forward);
            }
            case PUMP -> p.mulPose(Axis.ZP.rotationDegrees(45));
            case ROLLER -> {
                p.mulPose(Axis.XP.rotationDegrees(-70));
                p.mulPose(Axis.ZP.rotationDegrees(-90));
                p.translate(.03125f * scale, -.3125f * scale, .03125f * scale);
            }
            case SKETCH -> {
                p.mulPose(Axis.XP.rotationDegrees(-20 * forward));
                p.mulPose(Axis.ZP.rotationDegrees(-8));
            }
            case ASSAY, STRIKER -> {
                // The moving piece is painted on the left of these two sprites.
                p.mulPose(Axis.YP.rotationDegrees(180));
                if (kind == Kind.ASSAY) p.mulPose(Axis.XP.rotationDegrees(12 * forward));
            }
            case PADDLE -> {
                p.translate(.09f * sweep, .04f - .025f * press, forward * (.03f * wave * press + (first ? 0 : .02f)));
                p.mulPose(Axis.ZP.rotationDegrees(17 * sweep));
            }
            case FILE, TILL, STRIKE, PULL, NET -> {
                // Handle butt on the dominant side. Guide the shaft with the other hand.
                p.mulPose(Axis.YP.rotationDegrees(180));
                if (kind == Kind.FILE) {
                    p.translate(.13f * wave * press, -.035f * press, 0);
                    p.mulPose(Axis.ZP.rotationDegrees(-39));
                } else if (kind == Kind.NET) {
                    p.translate(.15f * sweep, .06f, first ? 0 : -.045f * forward);
                    p.mulPose(Axis.ZP.rotationDegrees(32 * sweep));
                } else if (kind == Kind.PULL) {
                    p.translate(0, .05f * press, -.13f * press * forward);
                    p.mulPose(Axis.ZP.rotationDegrees(-18 * press));
                } else {
                    // Both authored clips reach the top at 0.30 s and strike at 0.42 s of 0.80 s.
                    float lift = HeldTool.pulse(phase, .375f);
                    float stroke = phase < .375f ? 0 : HeldTool.pulse((phase - .375f) / .625f, .24f);
                    p.translate(0, .15f * lift - .16f * stroke, first ? 0 : -.025f * forward);
                    p.mulPose(Axis.XP.rotationDegrees(40 * stroke * forward));
                    p.mulPose(Axis.ZP.rotationDegrees(18 * lift - 49 * stroke));
                }
            }
            case POUR -> p.mulPose(Axis.ZP.rotationDegrees(40 * HeldTool.pulse(phase, .63f)));
            case MILK -> p.translate(-.09f, -.05f, 0);
            default -> { }
        }
        p.scale(scale, scale, scale);
        p.translate(-.5f, -.5f, -.5f);
        return p;
    }

    Vector3f wrist(boolean working, boolean first) {
        var p = surface(first);
        var at = new Vector3f();
        switch (kind) {
            case MORTAR, LOAD, SKETCH, ASSAY, STRIKER -> {
                ToolMechanism part = switch (kind) {
                    case SKETCH -> ToolMechanism.SKETCH;
                    case ASSAY -> ToolMechanism.ASSAY;
                    case STRIKER -> ToolMechanism.STRIKER;
                    case LOAD -> ToolMechanism.LOAD;
                    default -> ToolMechanism.MORTAR;
                };
                if (working) part.move(p, Leaf.MOVING, phase);
                switch (kind) {
                    case SKETCH -> at.set(working ? 9.5f : 2, working ? 11 : 5, 8);
                    case ASSAY -> at.set(working ? 5 : 14, working ? 10 : 5, 8);
                    case STRIKER -> at.set(working ? 4 : 13, working ? 12 : 4, 8);
                    default -> at.set(working ? 11 : 2, working ? 14 : 5, 8);
                }
            }
            case PUMP -> {
                ToolJoint.BELLOWS.move(p, working ? Leaf.LOWER : Leaf.UPPER, ToolJoint.BELLOWS.angle(WorkBeat.PUMP, phase));
                if (working) at.set(14.5f, 9, 8);
                else at.set(7, 14, 8);
            }
            case DRILL -> at.set(working ? 12 + ToolMechanism.DRILL.travel(phase).dx() : 8, working ? 6 : 13, 8);
            case ROLLER -> at.set(7.5f + ToolMechanism.ROLLER.travel(phase).dx(), working ? 19 : 7, 7.5f);
            case SIFTER -> at.set(working ? 16 : 0, 10, 10);
            case PADDLE -> at.set(working ? 12.5f : 7.5f, working ? 13.5f : 7.5f, 8);
            case FILE -> at.set(working ? 3 : 13, working ? 3 : 13, 8);
            case STRIKE, TILL, NET, PULL -> at.set(working ? 3 : 8, working ? 3 : 8, 8);
            case POUR -> at.set(working ? 13 : 3, working ? 12 : 7, 8);
            case MILK -> {
                if (working) at.set(13, 16 - 3 * (float) Math.pow(Math.sin(2 * Math.PI * phase), 2), 8);
                else at.set(3, 9, 8);
            }
            case SEXTANT -> {
                if (working) ToolMechanism.SEXTANT.move(p, Leaf.MOVING, phase);
                at.set(working ? 8 : 2, working ? 8 : 3, 8);
            }
            case THEODOLITE -> {
                if (working) ToolMechanism.THEODOLITE.move(p, Leaf.MOVING, phase);
                at.set(working ? 12 : 5, working ? 13 : 6, 8);
            }
        }
        return p.last().pose().transformPosition(at.div(16));
    }
}
