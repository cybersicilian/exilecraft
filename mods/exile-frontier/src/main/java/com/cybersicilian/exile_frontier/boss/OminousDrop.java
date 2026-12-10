package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OminousItemSpawner;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A boss's telegraphed drop through vanilla's ominous item spawner (#1482; docs/progression/design-calls-vanilla-systems.md
 * item 6, "read the drop, then move"): the spawner hangs over a spot showing what will fall, chimes 1.8 s before it
 * lets go, and lets go 3 to 6 s after it appeared, the fair warning docs/bosses/BRIEF.md asks of an arena attack.
 *
 * <p>What falls is the boss's own shot ({@link Shot}), never the item: the shown stack carries a mark naming the boss
 * and the shot, and when the spawner lets go, its item entity is turned into that shot, sent straight down
 * ({@link #onJoin}). Nobody ever picks the copy up. If the boss is gone or dead by then, nothing falls.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class OminousDrop {
    private static final String MARK = "exile_ominous_drop";
    /** How high over the feet below a drop hangs, at most, and the least headroom it hangs in at all. */
    private static final double HIGH = 5.5;
    private static final double LOW = 3.0;
    /** How fast the shot leaves the spawner, straight down. */
    private static final float FALL = 0.9F;

    /** What a drop becomes when it lets go: the boss's own shot (#2065), never a vanilla one. */
    public enum Shot {
        /** The Foundry Keeper's hot cast of what you hold ({@link CastCopyProjectile}). */
        CAST_COPY {
            @Override
            Projectile make(ServerLevel level, LivingEntity owner, ItemStack shown) {
                CastCopyProjectile cast = new CastCopyProjectile(level, owner);
                cast.setItem(shown);
                return cast;
            }
        };

        abstract Projectile make(ServerLevel level, LivingEntity owner, ItemStack shown);
    }

    private OminousDrop() {
    }

    /**
     * Hangs a drop over {@code under}'s head, as high as the room there allows, showing {@code shown} (one of it, never
     * empty); it falls as {@code shot}, thrown by {@code owner}. False if there was no headroom to hang it in, or if
     * {@code shown} is something vanilla's spawner would throw itself (an arrow, a potion, a trident: a
     * {@link ProjectileItem}); show a stand-in for those ({@link #shows}).
     */
    public static boolean hang(ServerLevel level, LivingEntity owner, Entity under, ItemStack shown, Shot shot) {
        Vec3 at = over(level, under.position());
        if (at == null || !shows(shown)) return false;
        ItemStack marked = shown.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA, marked, tag -> {
            CompoundTag mark = new CompoundTag();
            mark.putString("shot", shot.name());
            mark.putUUID("owner", owner.getUUID());
            tag.put(MARK, mark);
        });
        OminousItemSpawner spawner = OminousItemSpawner.create(level, marked);
        spawner.moveTo(at);
        level.addFreshEntity(spawner);
        level.playSound(null, BlockPos.containing(at), SoundEvents.TRIAL_SPAWNER_SPAWN_ITEM_BEGIN, SoundSource.HOSTILE,
                1.0F, 0.8F);
        return true;
    }

    /** Whether a drop can show {@code stack}: not an empty hand, and nothing vanilla's spawner would throw as itself. */
    public static boolean shows(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof ProjectileItem);
    }

    /** Where a drop hangs over {@code feet}: up to {@link #HIGH} above, under the first block in the way. */
    private static @Nullable Vec3 over(ServerLevel level, Vec3 feet) {
        BlockPos base = BlockPos.containing(feet);
        int free = 0;
        while (free <= HIGH) {
            BlockPos p = base.above(free);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) break;
            free++;
        }
        double up = Math.min(HIGH, free - 0.5);
        return up < LOW ? null : new Vec3(feet.x, base.getY() + up, feet.z);
    }

    /** The spawner let go: its item never lands, the boss's shot falls in its place. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ItemEntity item)) return;
        CustomData data = item.getItem().get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(MARK)) return;
        e.setCanceled(true);
        if (e.loadedFromDisk()) return;
        CompoundTag tag = data.copyTag();
        CompoundTag mark = tag.getCompound(MARK);
        tag.remove(MARK);
        ItemStack shown = item.getItem().copy();
        if (tag.isEmpty()) {
            shown.remove(DataComponents.CUSTOM_DATA);
        } else {
            shown.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        Entity owner = mark.hasUUID("owner") ? level.getEntity(mark.getUUID("owner")) : null;
        Shot shot = shot(mark.getString("shot"));
        if (!(owner instanceof LivingEntity boss) || !boss.isAlive() || shot == null) return; // its boss is gone
        Projectile fall = shot.make(level, boss, shown);
        fall.setPos(item.getX(), item.getY(), item.getZ());
        fall.shoot(0.0, -1.0, 0.0, FALL, 0.0F);
        level.addFreshEntity(fall);
    }

    private static @Nullable Shot shot(String name) {
        try {
            return Shot.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }
}
