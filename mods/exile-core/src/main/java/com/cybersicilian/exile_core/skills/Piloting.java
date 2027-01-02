package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Aircraft use their controlling passenger, or seat zero on vehicles with an ordered crew. */
public final class Piloting {
    private static final TagKey<EntityType<?>> AIRCRAFT = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "aircraft"));

    private Piloting() {}

    public static boolean aircraft(Entity vehicle) { return vehicle.getType().is(AIRCRAFT); }

    public static boolean atControls(ServerPlayer player, Entity vehicle) {
        Entity driver = vehicle.getControllingPassenger();
        return player.getVehicle() == vehicle && (driver != null ? driver : vehicle.getFirstPassenger()) == player;
    }

    /** Only the power draw of a flying aircraft is reduced. A positive draw always costs at least one FE. */
    public static int draw(Entity vehicle, int cost, int charge, int capacity) {
        if (cost <= 0 || vehicle.onGround() || !aircraft(vehicle)
                || !(vehicle.getFirstPassenger() instanceof ServerPlayer pilot) || !atControls(pilot, vehicle)) return cost;
        double saving = ExileSkills.bonus(pilot, "piloting.economy");
        double vertical = vehicle.getDeltaMovement().y;
        String mode = vertical > .025 ? "piloting.climb" : vertical < -.025 ? "piloting.descent" : "piloting.trim";
        if (ExileSkills.has(pilot, mode)) saving += .05;
        if (capacity > 0 && charge < capacity / 4 && ExileSkills.has(pilot, "piloting.reserve")) saving += .05;
        if (ExileSkills.has(pilot, "piloting.long_haul")) saving += .05;
        return Math.max(1, (int) Math.ceil(cost * (1 - Mth.clamp(saving, 0, .5))));
    }

    /** Holding a compass opts into the cockpit readout. Passengers never receive it. */
    public static void instruments(ServerPlayer pilot, Entity craft) {
        if (!pilot.isHolding(Items.COMPASS)) return;
        int level = ExileSkills.level(pilot, Skill.named("piloting"));
        if (level < 20) return;
        Vec3 v = craft.getDeltaMovement().scale(20);
        StringBuilder line = new StringBuilder("↕ ").append(Mth.floor(craft.getY())).append(" m");
        if (level >= 45) line.append("   ◇ ").append(Math.floorMod(Math.round(craft.getYRot()) + 180, 360)).append("°");
        if (level >= 70) line.append(String.format(Locale.ROOT, "   → %.1f m/s", v.horizontalDistance()));
        if (level >= 99) line.append(String.format(Locale.ROOT, "   ↕ %+.1f m/s", v.y));
        pilot.displayClientMessage(Component.literal(line.toString()), true);
    }
}
