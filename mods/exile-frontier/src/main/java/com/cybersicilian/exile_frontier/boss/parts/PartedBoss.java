package com.cybersicilian.exile_frontier.boss.parts;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartHost;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.network.DamageIndicatorPacket;
import org.jetbrains.annotations.Nullable;

/**
 * A {@link FrontierBoss} whose body is split into Monster Expansion's part hitboxes ({@link BossParts}): it names its
 * model, hitboxes and zones in {@link #partSpec}, and answers a broken zone in {@link #onPartBroken}. Every hit that
 * lands, on a part or on its own box, shows Monster Expansion's damage number to the player who struck it, larger
 * and brighter on a weak spot, the way its large monsters show theirs.
 */
public abstract class PartedBoss extends FrontierBoss implements MonsterPartHost {
    /**
     * Each zone's crack level ({@link BossParts#level}), four bits a zone in the order the spec lists them, sixteen
     * zones a long: {@link BossParts#MAX_ZONES} in all.
     */
    public static final List<EntityDataAccessor<Long>> PART_CRACKS = List.of(
            SynchedEntityData.defineId(PartedBoss.class, EntityDataSerializers.LONG),
            SynchedEntityData.defineId(PartedBoss.class, EntityDataSerializers.LONG));

    private @Nullable BossParts parts;
    private @Nullable Cracks cracks;
    /** While a part's hit runs through {@link #hurt}: its hitzone (else -1) and where it landed. */
    private float partHitzone = -1;
    private Vec3 partAt = Vec3.ZERO;

    protected PartedBoss(EntityType<? extends PartedBoss> type, Level level, BossEvent.BossBarColor color,
            BossEvent.BossBarOverlay overlay, double sealRadius) {
        super(type, level, color, overlay, sealRadius);
    }

    /** The boss's model, hitboxes and zones. Called once, after construction. */
    protected abstract BossParts.Spec partSpec();

    /** A zone just broke at {@code at}: by a blow ({@code source}), or shattered outright (null). Server only. */
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {}

    public BossParts parts() {
        if (parts == null) parts = new BossParts(this, partSpec());
        return parts;
    }

    /** How far its damage cracks have spread, for the renderer (client side; see {@link Cracks}). */
    public Cracks cracks() {
        if (cracks == null) cracks = new Cracks(this);
        return cracks;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        for (EntityDataAccessor<Long> cracks : PART_CRACKS) builder.define(cracks, 0L);
    }

    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        return part instanceof BossPartEntity hitbox && parts().hurt(hitbox, source, amount);
    }

    /** A part's hit, already times its hitzone, through the boss's own {@link #hurt} (armour, draught, phases). */
    boolean hurtFromPart(DamageSource source, float amount, float hitzone, Vec3 at) {
        partHitzone = hitzone;
        partAt = at;
        try {
            return hurt(source, amount);
        } finally {
            partHitzone = -1;
        }
    }

    /**
     * Every blow, once the boss's own rules (its subclass's {@code hurt}) have had it. A blow on the boss's own box whose
     * line runs through one of its hitboxes lands on that part ({@link BossParts#onLine}): a body box can hold a part
     * inside it, which no crosshair or arrow would reach. It lands here, past the subclass, so its rules apply once.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (partHitzone < 0 && parts != null && !level().isClientSide) {
            BossParts.Landing landing = parts.onLine(source);
            if (landing != null) {
                partHitzone = landing.hitzone();
                partAt = landing.at();
                try {
                    boolean hit = struck(source, amount * landing.hitzone());
                    if (hit) parts.wear(landing, amount, source);
                    return hit;
                } finally {
                    partHitzone = -1;
                }
            }
        }
        return struck(source, amount);
    }

    /** The blow on the boss itself, and Monster Expansion's damage number for the player who struck it. */
    private boolean struck(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && source.getEntity() instanceof ServerPlayer player) {
            boolean onPart = partHitzone >= 0;
            Vec3 at = onPart ? partAt : position().add(0, getBbHeight() * 0.6, 0);
            PacketDistributor.sendToPlayer(player, new DamageIndicatorPacket(Math.round(amount * 10) / 10F, 0,
                    DamageTypes.ElementType.NONE, shownHitzone(onPart ? partHitzone : 1F), at));
        }
        return hit;
    }

    /**
     * Our hitzones (0.5 a hard plate, 1 plain, 2 a weak spot) on Monster Expansion's number scale (0.15 hard, about
     * 0.4 plain, 0.85 weak), which sizes and lights the number.
     */
    static float shownHitzone(float hitzone) {
        return 0.15F + 0.7F * Mth.clamp((hitzone - 0.5F) / 1.5F, 0F, 1F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) parts().tick();
        else cracks().tick();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        parts().save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        parts().load(tag);
    }
}
