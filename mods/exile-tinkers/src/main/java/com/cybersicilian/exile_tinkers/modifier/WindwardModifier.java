package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Windward, the Iron Harrier's Dissonant-only drop (#3001; docs/bosses/15-iron-harrier.md § Resonance modes), set in a
 * chestplate or wings: climbing in flight or on a glider's updraft is {@value #BONUS_PERCENT}% faster. It asks only
 * whether the wearer is rising through the air, as the Harrier asks only whether its quarry is above its line: wings,
 * a glider on a thermal, a jetpack, a rocket. A jump is over before it counts ({@value #AIRBORNE} ticks off the
 * ground). Movement is the client's, so the wearer's own client adds the climb.
 */
public final class WindwardModifier extends NoLevelsModifier {
    static final int BONUS_PERCENT = 25, AIRBORNE = 10;
    private static final String AIR = "exile_tinkers:windward_air";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(WindwardModifier::onTick);
    }

    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide || !player.isLocalPlayer()) return;
        CompoundTag data = player.getPersistentData();
        if (player.onGround() || player.onClimbable() || player.isInWater() || player.isPassenger()
                || player.getAbilities().flying) {
            data.remove(AIR);
            return;
        }
        int air = data.getInt(AIR) + 1;
        data.putInt(AIR, air);
        double rise = player.getDeltaMovement().y;
        if (!climbs(player.isFallFlying(), air, rise)) return;
        if (!Worn.has(player.getItemBySlot(EquipmentSlot.CHEST), TinkersModifiers.WINDWARD)) return;
        player.move(MoverType.SELF, new Vec3(0, extra(rise), 0));
    }

    /** Whether this tick is a climb through the air: rising, and gliding or long enough off the ground. */
    static boolean climbs(boolean gliding, int airborne, double rise) {
        return rise > 0 && (gliding || airborne > AIRBORNE);
    }

    /** The extra height a tick's climb of {@code rise} earns. */
    static double extra(double rise) {
        return rise * BONUS_PERCENT / 100.0;
    }
}
