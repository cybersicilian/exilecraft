package com.cybersicilian.exile_core.combat.client;

import com.cybersicilian.exile_core.combat.RangedGear;
import com.cybersicilian.exile.rules.AimSpread;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.combat.AimSync;
import com.cybersicilian.exile_core.combat.RangedAim;
import com.cybersicilian.exile_core.skills.FightSync;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ViewportEvent;
import com.cybersicilian.exile_core.event.CombatEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/** Four small notches track the direction the server will apply. The fixed crosshair is the resting point. */
public final class AimSway {
    private static final int INK = 0xEDFFFFFF, EDGE = 0xC0101010;
    private static double verticalFov;

    private AimSway() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ViewportEvent.ComputeFov e) -> {
            if (e.usedConfiguredFov()) verticalFov = e.getFOV();
        });
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Post e) -> {
            if (e.getName().equals(VanillaGuiLayers.CROSSHAIR)) render(e.getGuiGraphics());
        });
    }

    /** The skill of the weapon the player has readied, or null when none is. */
    static Skill readied(LocalPlayer p) {
        ItemStack main = p.getMainHandItem();
        ItemStack using = p.isUsingItem() ? p.getUseItem() : ItemStack.EMPTY;
        if (RangedGear.throwTicks(using) > 0) return Skill.THROWING;
        if (CombatEvents.isGun(using)) return Skill.GUNNERY;
        if (using.getItem() instanceof ProjectileWeaponItem || RangedGear.launcher(using)) return Skill.ARCHERY;
        if (CombatEvents.isGun(main) || CombatEvents.isGun(p.getOffhandItem())) return Skill.GUNNERY;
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
        if (skill == Skill.ARCHERY && AimSync.clientHoldsBreath() && (RangedGear.loaded(p.getMainHandItem())
                || RangedGear.loaded(p.getOffhandItem()) || p.isUsingItem()
                && RangedGear.draw(p.getUseItem(), p, p.getTicksUsingItem()).full())) return 0;
        if (skill == Skill.GUNNERY && RangedAim.moving(p)
                && (CombatEvents.isGun(p.getMainHandItem()) ? p.getMainHandItem() : p.getOffhandItem()).is(RangedAim.HEAVY)
                && !FightSync.clientHas("gunnery.mounted")
                && !FightSync.clientHas("gunnery.hip_brace")) return AimSpread.ON_THE_MOVE;
        return AimSpread.degrees(AimSync.clientLevel(skill));
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        double degrees = spread(p, readied(p));
        if (degrees <= 0) return;
        var offset = AimSpread.sight(degrees, p.level().getGameTime(), p.getId());
        double fov = verticalFov > 0 && verticalFov < 180 ? verticalFov : mc.options.fov().get();
        double focal = g.guiHeight() * .5 / Math.tan(Math.toRadians(fov * .5));
        int x = g.guiWidth() / 2 + (int) Math.round(offset.right() * focal);
        int y = g.guiHeight() / 2 - (int) Math.round(offset.up() * focal);
        int gap = offset.equals(AimSpread.Offset.CENTRE) ? 2 : 4;
        for (int pad = 1; pad >= 0; pad--) {
            int color = pad == 0 ? INK : EDGE;
            for (int sign = -1; sign <= 1; sign += 2) {
                int a = sign * (gap + 1);
                g.fill(x + a - 1 - pad, y - pad, x + a + 2 + pad, y + 1 + pad, color);
                g.fill(x - pad, y + a - 1 - pad, x + 1 + pad, y + a + 2 + pad, color);
            }
        }
    }
}
