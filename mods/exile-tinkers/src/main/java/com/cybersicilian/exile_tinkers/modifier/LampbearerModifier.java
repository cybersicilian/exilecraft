package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Lampbearer, the Keeper of the Meridian's Dissonant-only drop (#3455; docs/bosses/aether-side-bosses.md § Keeper of
 * the Meridian), set in a helmet: an ambrosium torch held in either hand is a light the world counts. Nothing hostile
 * spawns within {@value #REACH} blocks of the bearer, as if the ground round them were lit. She put the light out; this
 * keeps it. The glow the player sees on the ground is the pack's dynamic lights; this is the half that mod cannot do,
 * since its light is drawn and never read by the spawner.
 */
public final class LampbearerModifier extends NoLevelsModifier {
    static final double REACH = 4.0;
    private static final ResourceLocation TORCH = ResourceLocation.fromNamespaceAndPath("aether", "ambrosium_torch");

    public static void register() {
        NeoForge.EVENT_BUS.addListener(LampbearerModifier::onPosition);
    }

    /** Whether {@code player} bears the lamp: the helmet worn and an ambrosium torch in a hand. */
    static boolean bears(Player player) {
        if (!Worn.has(player.getItemBySlot(EquipmentSlot.HEAD), TinkersModifiers.LAMPBEARER)) return false;
        for (InteractionHand hand : InteractionHand.values()) {
            if (TORCH.equals(BuiltInRegistries.ITEM.getKey(player.getItemInHand(hand).getItem()))) return true;
        }
        return false;
    }

    /** Whether a spot {@code distSqr} (squared blocks) from a bearer is inside the lamp's light. */
    static boolean lit(double distSqr) {
        return distSqr <= REACH * REACH;
    }

    static void onPosition(MobSpawnEvent.PositionCheck event) {
        MobSpawnType why = event.getSpawnType();
        if (why != MobSpawnType.NATURAL && why != MobSpawnType.REINFORCEMENT && why != MobSpawnType.PATROL) return;
        if (!(event.getEntity() instanceof Enemy)) return;
        for (Player player : event.getLevel().getLevel().players()) {
            if (player.isSpectator() || !lit(player.distanceToSqr(event.getX(), event.getY(), event.getZ()))) continue;
            if (bears(player)) {
                event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                return;
            }
        }
    }
}
