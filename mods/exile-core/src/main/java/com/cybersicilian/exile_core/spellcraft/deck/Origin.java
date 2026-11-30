package com.cybersicilian.exile_core.spellcraft.deck;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where a card goes off from: the caster's eyes along their look, or a point another card's spell reached (a Trigger's
 * hit, a Timer's beat, an Expiry's end), aimed along that spell's path. {@code hit} is what was struck there, for a
 * spell that resolves on a target rather than flying.
 */
public record Origin(Vec3 pos, Vec3 dir, Optional<HitResult> hit, boolean atCaster) {

    /** The caster's own eyes and look. */
    public static Origin caster(ServerPlayer p) {
        return new Origin(p.getEyePosition(), p.getLookAngle(), Optional.empty(), true);
    }

    /** A point a spell reached, flying along {@code dir}, having struck {@code hit} (if anything). */
    public static Origin at(Vec3 pos, Vec3 dir, Optional<HitResult> hit) {
        Vec3 d = dir.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : dir.normalize();
        return new Origin(pos, d, hit, false);
    }

    /** The same place, aimed along {@code dir} (a fanned card's own heading). */
    public Origin aimed(Vec3 dir) {
        return new Origin(pos, dir.normalize(), hit, atCaster);
    }

    /** What a spell that resolves on a target strikes here: the recorded hit, or the block under the point. */
    public HitResult target() {
        return hit.orElseGet(() -> new BlockHitResult(pos, Direction.getNearest(-dir.x, -dir.y, -dir.z),
                BlockPos.containing(pos), false));
    }
}
