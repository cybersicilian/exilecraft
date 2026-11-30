package com.matthewperiut.clay.item;

import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import java.util.List;
import javax.annotation.Nullable;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * A doll: used on a block, it places the whole stack as soldiers or horses (as upstream does), stopping at the first
 * one another mod refuses to let join. A soldier placed by a
 * player belongs to that player (the owner layer, see FORK.md); dispensed dolls have no owner.
 */
public class SpawnDollItem extends Item {
    private final Supplier<List<EntityType<?>>> types;

    public SpawnDollItem(Supplier<List<EntityType<?>>> types, Properties properties) {
        super(properties);
        this.types = types;
    }

    /** One of the entity types this doll places, at random when it has several (the dirt horse). */
    public EntityType<?> pickType(RandomSource random) {
        List<EntityType<?>> all = types.get();
        return all.get(random.nextInt(all.size()));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState state = level.getBlockState(clicked);
        BlockPos at = state.getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.relative(face);
        boolean offsetMore = !clicked.equals(at) && face == Direction.UP;
        Player player = context.getPlayer();

        int count = stack.getCount();
        for (int i = 0; i < count; i++) {
            Entity entity = place(pickType(level.random), server, stack, player, at, offsetMore);
            if (entity == null || !entity.isAddedToLevel()) {
                break; // another mod refused it (a warband cap): the rest of the stack stays in hand
            }
            stack.shrink(1);
            level.gameEvent(player, GameEvent.ENTITY_PLACE, clicked);
            level.playSound(null, clicked, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.CONSUME;
    }

    /**
     * Creates the entity with the stack's name and data, its owner and persistence set before it joins the level, so
     * a {@code EntityJoinLevelEvent} listener sees who placed it (Friendsgiving port: Exile Core's warband cap).
     */
    @Nullable
    private static <T extends Entity> T place(EntityType<T> type, ServerLevel server, ItemStack stack,
                                              @Nullable Player player, BlockPos at, boolean offsetMore) {
        Consumer<T> config = EntityType.<T>createDefaultStackConfig(server, stack, player).andThen(entity -> {
            if (entity instanceof Mob mob) {
                mob.setPersistenceRequired(); // placed by hand, it stays (dispensed dolls may despawn, as upstream)
            }
            if (player != null && entity instanceof SoldierDollEntity soldier) {
                soldier.setOwnerUUID(player.getUUID());
            }
        });
        return type.spawn(server, config, at, MobSpawnType.SPAWN_EGG, false, offsetMore);
    }
}
