package com.cybersicilian.exile_core.combat.client;

import com.cybersicilian.exile_core.combat.RangedGear;
import com.cybersicilian.exile.rules.AimSpread;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.combat.AimSync;
import com.cybersicilian.exile_core.event.CombatEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The crosshair shows how far a shot may stray (#2473, after Abiotic Factor): while a ranged weapon is readied (a bow
 * drawn, a crossbow loaded, a trident raised, a gun in hand), four ticks stand round the crosshair at the width of
 * {@link AimSpread#degrees} for the local player's level in its skill ({@link AimSync}), and drift on a slow wobble.
 * The ring closes as the skill rises and is gone from {@link AimSpread#STEADY}. It is drawn over the vanilla
 * crosshair, which stays where it is: the ring is the room the shot has, not a moved aim.
 */
public final class AimSway {
    /** The ticks' length and thickness, in GUI pixels, and their colour (white, mostly opaque). */
    static final int TICK = 3, THICK = 1, COLOUR = 0xD8FFFFFF;
    /** The wobble: its share of the ring's width, and its speeds (radians a tick) on the two axes. */
    static final double WOBBLE = 0.35, SPEED_X = 0.11, SPEED_Y = 0.07;
    /** The least ring worth drawing, in GUI pixels. */
    static final double LEAST = 1.5;

    private AimSway() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Post e) -> {
            if (e.getName().equals(VanillaGuiLayers.CROSSHAIR)) render(e.getGuiGraphics(), e.getPartialTick());
        });
    }

    /** The skill of the weapon the player has readied, or null when none is. */
    static Skill readied(LocalPlayer p) {
        ItemStack main = p.getMainHandItem();
        if (CombatEvents.isGun(main) || CombatEvents.isGun(p.getOffhandItem())) return Skill.GUNNERY;
        ItemStack using = p.isUsingItem() ? p.getUseItem() : ItemStack.EMPTY;
        if (RangedGear.throwTicks(using) > 0) return Skill.THROWING;
        if (using.getItem() instanceof ProjectileWeaponItem) return Skill.ARCHERY;
        if (RangedGear.loaded(main) || RangedGear.loaded(p.getOffhandItem())) return Skill.ARCHERY;
        return null;
    }

    static double spread(LocalPlayer p, Skill skill) {
        if (skill == null || com.cybersicilian.exile_core.skills.FightSync.clientHas(
                com.cybersicilian.exile_core.skills.GlidePerks.STRAFE) || com.cybersicilian.exile_core.skills.FightSync.clientHas(
                com.cybersicilian.exile_core.skills.StillnessPerks.STEADY)) return 0;
        if (skill == Skill.GUNNERY && com.cybersicilian.exile_core.skills.FightSync.clientHas(
                com.cybersicilian.exile_core.skills.GunneryRest.REST)
                && com.cybersicilian.exile_core.skills.GunneryRest.rested(p)) return 0;
        if (skill == Skill.ARCHERY && AimSync.clientHoldsBreath() && p.isUsingItem()
                && RangedGear.draw(p.getUseItem(), p, p.getTicksUsingItem()).full()) return 0;
        return AimSpread.degrees(AimSync.clientLevel(skill));
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        double degrees = spread(p, readied(p));
        if (degrees <= 0) return;
        double halfFov = Math.toRadians(mc.options.fov().get() / 2.0);
        double radius = Math.tan(Math.toRadians(degrees)) / Math.tan(halfFov) * (g.guiHeight() / 2.0);
        if (radius < LEAST) return;
        double t = p.tickCount + delta.getGameTimeDeltaPartialTick(false);
        int cx = g.guiWidth() / 2 + (int) Math.round(Math.sin(t * SPEED_X) * radius * WOBBLE);
        int cy = g.guiHeight() / 2 + (int) Math.round(Math.cos(t * SPEED_Y) * radius * WOBBLE);
        int r = (int) Math.round(radius);
        g.fill(cx - r - TICK, cy, cx - r, cy + THICK, COLOUR);
        g.fill(cx + r + 1, cy, cx + r + 1 + TICK, cy + THICK, COLOUR);
        g.fill(cx, cy - r - TICK, cx + THICK, cy - r, COLOUR);
        g.fill(cx, cy + r + 1, cx + THICK, cy + r + 1 + TICK, COLOUR);
    }
}
