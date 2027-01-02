package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile.rules.FishingRules.Water;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.Fishing;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fly Casting (Fishing 15, Angler, #1150): "cast to a spot you can see and choose which fish to target". Both halves go
 * to Tide's fork over InterModComms ({@code Fishing.sendFishingHooks}; FORK.md, change 9):
 * <ul>
 *   <li>{@link #aim}: a cast lands on the water (or block) the angler looks at, up to {@value #REACH} blocks off,
 *       whatever the charge. Looking at nothing in reach casts as Tide does.</li>
 *   <li>{@link #weight}: a fish of the species held in the other hand (one caught before) bites {@value #TARGET_WEIGHT}
 *       times as often. Tide still checks the habitat.</li>
 * </ul>
 */
public final class FlyCasting {
    public static final String NODE = "fishing.fly_casting";
    /** How far an aimed cast reaches, in blocks. */
    public static final double REACH = 24;
    /** How much likelier the targeted species bites. */
    public static final double TARGET_WEIGHT = 4;

    private FlyCasting() {}

    /** Where {@code p}'s cast lands: the first block or fluid surface along their look in reach; crouch to aim, or use Fly Casting. */
    public static @Nullable Vec3 aim(Player p) {
        if (!(p instanceof ServerPlayer sp) || !(sp.isShiftKeyDown() || ExileSkills.has(sp, NODE))) return null;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(REACH)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    /** The factor on {@code fish}'s bite weight for {@code p}: {@link #TARGET_WEIGHT} for the species in hand. */
    public static double weight(Player p, Item fish) {
        boolean held = p.getMainHandItem().is(fish) || p.getOffhandItem().is(fish);
        if (!(p instanceof ServerPlayer sp)) return 1;
        double bias = held && (sp.isShiftKeyDown() || ExileSkills.has(sp, NODE)) ? TARGET_WEIGHT : 1;
        if (ExileSkills.has(sp, "fishing.abyssal") && Fishing.tagged(fish, Water.VOID)) bias *= 1.5;
        return bias;
    }
}
