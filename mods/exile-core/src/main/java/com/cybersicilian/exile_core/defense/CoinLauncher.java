package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The coin turret's launcher (#505): Terraria's Coin Cannon as base defence. It draws any coin in
 * {@code #exile_core:coins/<gem>} from the containers touching it and fires it; the coin is spent, so the turret is a
 * money sink. Core never names Commons' coins or their shot: Exile Commons installs {@link Shot}, and with none
 * installed the turret accepts nothing and holds fire.
 */
public final class CoinLauncher implements Launcher {
    /** Builds one fired coin at the muzzle, unaimed; the launcher aims and adds it. */
    @FunctionalInterface
    public interface Shot {
        @Nullable Projectile make(ServerLevel level, Vec3 muzzle, ItemStack coin);
    }

    /** The four gem beads' tags since money became beads (#1523); the old metal names matched nothing (#2917). */
    private static final List<TagKey<Item>> COINS = Stream.of("garnet", "topaz", "sapphire", "diamond")
            .map(m -> TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "coins/" + m)))
            .toList();
    private static volatile Shot shot;

    /** Exile Commons calls this once: how a coin turret's round becomes a projectile. */
    public static void install(Shot s) { shot = s; }

    @Override
    public Turrets.Profile profile() { return Turrets.COIN; }

    @Override
    public boolean accepts(ItemStack stack) {
        if (shot == null || stack.isEmpty()) return false;
        for (TagKey<Item> t : COINS) if (stack.is(t)) return true;
        return false;
    }

    @Override
    public Vec3 muzzle(ServerLevel level, BlockPos pos) { return Vec3.atCenterOf(pos).add(0, 0.7, 0); }

    @Override
    public boolean fire(ServerLevel level, BlockPos pos, Vec3 muzzle, LivingEntity target, Turrets.Aim aim, ItemStack round) {
        Shot s = shot;
        Projectile p = s == null ? null : s.make(level, muzzle, round.copyWithCount(1));
        if (p == null) return false;
        Vec3 dir = Vec3.directionFromRotation(aim.xRot(), aim.yaw());
        p.shoot(dir.x, dir.y, dir.z, (float) profile().speed(), 0.5f);
        level.addFreshEntity(p);
        level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.9f, 1.4f);
        return true;
    }
}
