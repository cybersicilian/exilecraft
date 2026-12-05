package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlock;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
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
 * ticked, drawn by the boss's own renderer so it looks as the boss does (its model's state, glow and clip effects),
 * where the omen says it stands. Its clock is the copy's {@code tickCount}, which this display alone advances. Asleep,
 * the clock stands on the summon clip's first frame (the Regent knelt, the Ring sunk, as each summon begins); this
 * client's player coming within {@link #WAKE} blocks wakes it, and the summon plays on into the idle. Once that player
 * is out of the omen's sight again ({@link BossOmenRenderer#VIEW}) it starts over asleep, so the next arrival sees it
 * rise; it never resets where it can be seen. Redstone starts it over awake. While a real boss of its kind is within
 * {@link #REAL} blocks it steps aside, so the two never stand together; back, it stays asleep until the player has
 * been out of sight, so it doesn't rise again over the real one's death.
 */
public final class BossOmenDisplay implements BossOmenBlockEntity.Display {
    /** Blocks from the omen's boss at which a player wakes it. */
    static final double WAKE = 32.0;
    /** Blocks from the omen's boss within which a real one of its kind hides it. */
    static final double REAL = 64.0;
    /** Ticks between looks for a real one. */
    private static final int LOOK = 10;

    private final BossOmenBlockEntity omen;
    private @Nullable Entity boss;
    private boolean awake;
    private boolean shown = true;
    /** Back after a real one left: asleep until this client's player has been out of sight. */
    private boolean held;
    private int look;

    BossOmenDisplay(BossOmenBlockEntity omen) {
        this.omen = omen;
    }

    @Override
    public void tick() {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        if (--look <= 0) {
            look = LOOK;
            if (realNear()) {
                shown = false;
            } else if (!shown) {
                shown = true;
                held = true;
                start(false);
            }
        }
        if (!shown) return;
        double away = player.distanceToSqr(stand());
        boolean gone = away > (double) BossOmenRenderer.VIEW * BossOmenRenderer.VIEW;
        if (gone) held = false;
        if (boss == null || awake && gone) start(false);
        if (!awake && !held && away < WAKE * WAKE) awake = true;
        if (awake && boss != null) boss.tickCount++;
    }

    @Override
    public void replay() {
        held = false;
        start(true);
    }

    /** Whether a live boss of the omen's kind is loaded on this client within {@link #REAL} blocks of its stand. */
    private boolean realNear() {
        Level level = omen.getLevel();
        EntityType<?> type = omen.boss();
        if (level == null || type == null) return false;
        double side = REAL * 2.0;
        return !level.getEntities(type, AABB.ofSize(stand(), side, side, side), Entity::isAlive).isEmpty();
    }

    /** Where the boss stands: the omen block's bottom centre, moved by the omen's {@code stand}. */
    private Vec3 stand() {
        Vec3i s = omen.stand();
        return Vec3.atBottomCenterOf(omen.getBlockPos()).add(s.getX(), s.getY(), s.getZ());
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
        Vec3 at = stand();
        boss.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        if (boss instanceof LivingEntity living) {
            living.yBodyRot = living.yBodyRotO = yaw;
            living.yHeadRot = living.yHeadRotO = yaw;
        }
        if (boss instanceof FrontierBoss frontier) frontier.playSummon();
    }

    /**
     * Draws the boss where it stands; asleep, on the clock's standing frame. It is lit by the brighter of its block and
     * its own middle, so a boss standing off its block (high over a rod) is lit where it is.
     */
    void render(float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (boss == null || !shown) return;
        int middle = LevelRenderer.getLightColor(boss.level(), BlockPos.containing(boss.getBoundingBox().getCenter()));
        int lit = LightTexture.pack(Math.max(LightTexture.block(light), LightTexture.block(middle)),
                Math.max(LightTexture.sky(light), LightTexture.sky(middle)));
        Vec3i s = omen.stand();
        Minecraft.getInstance().getEntityRenderDispatcher().render(boss, 0.5 + s.getX(), s.getY(), 0.5 + s.getZ(),
                boss.getYRot(), awake ? partial : 0.0F, pose, buffers, lit);
    }

    /** What the boss covers: the culling box it would have in the world. */
    AABB bounds() {
        return boss == null ? new AABB(omen.getBlockPos()).inflate(4.0) : boss.getBoundingBoxForCulling();
    }
}
