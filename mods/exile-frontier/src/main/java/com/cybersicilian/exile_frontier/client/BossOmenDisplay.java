package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlock;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An omen's boss on this client ({@link BossOmenBlockEntity}): a copy of the boss, never added to the level and never
 * ticked, drawn by the boss's own renderer so it looks as the boss does (its model's state, glow and clip effects).
 * Its clock is the copy's {@code tickCount}, which this display alone advances. Asleep, the clock stands on the
 * summon clip's first frame (the Regent knelt, the Ring sunk, as each summon begins); this client's player coming
 * within {@link #WAKE} blocks wakes it, and the summon plays on into the idle. Once that player is out of the omen's
 * sight again ({@link BossOmenRenderer#VIEW}) it starts over asleep, so the next arrival sees it rise; it never resets
 * where it can be seen. Redstone starts it over awake.
 */
public final class BossOmenDisplay implements BossOmenBlockEntity.Display {
    /** Blocks from the omen at which a player wakes it. */
    static final double WAKE = 32.0;

    private final BossOmenBlockEntity omen;
    private @Nullable Entity boss;
    private boolean awake;

    BossOmenDisplay(BossOmenBlockEntity omen) {
        this.omen = omen;
    }

    @Override
    public void tick() {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        double away = player.distanceToSqr(Vec3.atBottomCenterOf(omen.getBlockPos()));
        if (boss == null || awake && away > (double) BossOmenRenderer.VIEW * BossOmenRenderer.VIEW) start(false);
        if (!awake && away < WAKE * WAKE) awake = true;
        if (awake && boss != null) boss.tickCount++;
    }

    @Override
    public void replay() {
        start(true);
    }

    /** A fresh copy of the boss on its summon's first frame, so every summon starts clean. */
    private void start(boolean awake) {
        this.awake = awake;
        Level level = omen.getLevel();
        EntityType<?> type = omen.boss();
        boss = level == null || type == null ? null : type.create(level);
        if (boss == null) return;
        BlockState state = omen.getBlockState();
        float yaw = state.hasProperty(BossOmenBlock.FACING) ? state.getValue(BossOmenBlock.FACING).toYRot() : 0.0F;
        Vec3 at = Vec3.atBottomCenterOf(omen.getBlockPos());
        boss.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        if (boss instanceof LivingEntity living) {
            living.yBodyRot = living.yBodyRotO = yaw;
            living.yHeadRot = living.yHeadRotO = yaw;
        }
        if (boss instanceof FrontierBoss frontier) frontier.playSummon();
    }

    /** Draws the boss on the omen's block; asleep, on the clock's standing frame. */
    void render(float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (boss == null) return;
        Minecraft.getInstance().getEntityRenderDispatcher().render(boss, 0.5, 0.0, 0.5, boss.getYRot(),
                awake ? partial : 0.0F, pose, buffers, light);
    }

    /** What the boss covers: the culling box it would have in the world. */
    AABB bounds() {
        return boss == null ? new AABB(omen.getBlockPos()).inflate(4.0) : boss.getBoundingBoxForCulling();
    }
}
