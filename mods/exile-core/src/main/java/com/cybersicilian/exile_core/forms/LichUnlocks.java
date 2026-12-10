package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.Servants;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;

/**
 * The Lich skill's level unlocks (#1109); its nodes are {@code skills/LichPerks} and {@code LichSouls}, its servants
 * {@link Servants}.
 * <ul>
 *   <li>20 <b>Grave Sight</b>: undead and spirits (vexes, allays) within 24 blocks show through walls, to you alone.</li>
 *   <li>45 <b>Phylactery</b>: crouch and use a gem on a block inside your own home: the gem is spent and your soul is
 *       bound there. Die, and you rise on that block instead of at your bed, while it stands.</li>
 *   <li>70 <b>Command Undead</b>: when you strike a foe or are struck, the wild undead within 16 blocks fight for you
 *       for that battle (a minute), at most once a minute.</li>
 *   <li>99 <b>Archlich</b>: crouch and use an empty hand on your phylactery to raise a guard of four wither skeletons
 *       that stand watch over it for good ({@link Servants#guard}); once a day, filling the guard back up.</li>
 * </ul>
 */
public final class LichUnlocks {
    public static final int GRAVE_SIGHT = 20, PHYLACTERY = 45, COMMAND_UNDEAD = 70, ARCHLICH = 99;
    static final double SIGHT = 24, COMMAND_REACH = 16, GUARD_REACH = 16;
    /** One battle, and the gap between commands. */
    static final long BATTLE = 1200;
    static final long DAY = 24000;
    static final int GUARDS = 4;

    private LichUnlocks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(LichUnlocks::onFight);
        NeoForge.EVENT_BUS.addListener(LichUnlocks::onUseBlock);
        // before the sleeper swap's landing, which wins when a character is swapped rather than killed
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LichUnlocks::onRespawnPosition);
        CharacterVerbs.sight(LichUnlocks::graveSight);
    }

    /** The player's Lich level (0 before the skill is known). */
    public static int level(ServerPlayer p) { return Skill.byId(Lich.FORM).map(s -> ExileSkills.level(p, s)).orElse(0); }

    static boolean lich(ServerPlayer p, int level) { return !(p instanceof FakePlayer) && Forms.has(p, Lich.FORM) && level(p) >= level; }

    // ---- Grave Sight ------------------------------------------------------------------------------------------------

    /** Grave Sight: the undead and spirits this lich sees now; none below 20. */
    public static List<LivingEntity> graveSight(ServerPlayer p) {
        if (!lich(p, GRAVE_SIGHT)) return List.of();
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SIGHT),
                l -> l != p && l.isAlive() && spirit(l) && l.distanceTo(p) <= SIGHT);
    }

    /** Whether Grave Sight shows this creature: an undead, or a spirit. */
    static boolean spirit(LivingEntity l) { return l.getType().is(EntityTypeTags.UNDEAD) || l instanceof Vex || l instanceof Allay; }

    // ---- Phylactery and Archlich ------------------------------------------------------------------------------------

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()) return;
        ItemStack held = p.getMainHandItem();
        boolean done = held.is(Tags.Items.GEMS) ? lich(p, PHYLACTERY) && bind(p, e.getPos(), held)
                : held.isEmpty() && lich(p, ARCHLICH) && phylactery(p).filter(e.getPos()::equals).isPresent() && raiseGuard(p) > 0;
        if (!done) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Phylactery: binds the lich's soul to {@code at}, spending the gem; false outside the lich's own home. */
    static boolean bind(ServerPlayer p, BlockPos at, ItemStack gem) {
        if (!Houses.inHome(p, at) || p.level().getBlockState(at).isAir()) return false;
        FormState s = Forms.state(p);
        s.phylacteryDim = p.level().dimension().location().toString();
        s.phylactery = at.asLong();
        gem.consume(1, p);
        p.serverLevel().sendParticles(ParticleTypes.SOUL, at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5, 16, 0.3, 0.3, 0.3, 0.02);
        p.level().playSound(null, at, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 1F, 0.6F);
        return true;
    }

    /** Where the lich's soul is bound, in the level they stand in; empty when unbound or bound elsewhere. */
    static Optional<BlockPos> phylactery(ServerPlayer p) {
        FormState s = Forms.state(p);
        return s.phylacteryDim.equals(p.level().dimension().location().toString()) ? Optional.of(BlockPos.of(s.phylactery)) : Optional.empty();
    }

    /** Where a dead lich rises: on its phylactery, while the block stands; empty when unbound or the block is gone. */
    static Optional<DimensionTransition> landing(ServerPlayer p) {
        FormState s = Forms.state(p);
        ResourceLocation dim = s.phylacteryDim.isEmpty() ? null : ResourceLocation.tryParse(s.phylacteryDim);
        ServerLevel level = dim == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        BlockPos gem = BlockPos.of(s.phylactery);
        if (level == null || level.getBlockState(gem).isAir()) return Optional.empty();
        return Optional.of(new DimensionTransition(level, Vec3.atBottomCenterOf(gem.above()), Vec3.ZERO, p.getYRot(), 0F,
                DimensionTransition.DO_NOTHING));
    }

    private static void onRespawnPosition(PlayerRespawnPositionEvent e) {
        if (e.isFromEndFight() || !(e.getEntity() instanceof ServerPlayer p) || !lich(p, PHYLACTERY)) return;
        landing(p).ifPresent(at -> {
            e.setDimensionTransition(at);
            e.setCopyOriginalSpawnPosition(true);   // the bed stays the bed
        });
    }

    /** Archlich: wither skeletons rise round the phylactery until it has its guard; how many rose. Once a day. */
    static int raiseGuard(ServerPlayer p) {
        BlockPos gem = phylactery(p).orElse(null);
        if (gem == null) return 0;
        ServerLevel level = p.serverLevel();
        BlockPos post = gem.above();
        int standing = level.getEntitiesOfClass(Mob.class, new AABB(post).inflate(GUARD_REACH),
                m -> m.isAlive() && Servants.servantOf(m, p) && Servants.post(m).isPresent()).size();
        if (standing >= GUARDS || !NicheActs.rationed(p, "archlich_guard", DAY)) return 0;
        int rose = 0;
        for (int i = standing; i < GUARDS; i++) {
            BlockPos at = post.offset(i % 2 == 0 ? 1 : -1, 0, i < 2 ? 1 : -1);
            if (!(EntityType.WITHER_SKELETON.spawn(level, at, MobSpawnType.MOB_SUMMONED) instanceof Mob m)) break;
            if (!Servants.guard(m, p, post)) {
                m.discard();
                break;
            }
            level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY(0.5), m.getZ(), 12, 0.3, 0.6, 0.3, 0.03);
            rose++;
        }
        if (rose > 0) level.playSound(null, post, SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.PLAYERS, 1F, 0.6F);
        return rose;
    }

    // ---- Command Undead ---------------------------------------------------------------------------------------------

    /** Command Undead: a blow struck by or at a lich of 70 starts a battle the wild undead nearby join on its side. */
    private static void onFight(LivingDamageEvent.Post e) {
        Entity by = e.getSource().getEntity();
        LivingEntity hurt = e.getEntity();
        ServerPlayer p;
        LivingEntity foe;
        if (by instanceof ServerPlayer striker && hurt != striker) {
            p = striker;
            foe = hurt;
        } else if (hurt instanceof ServerPlayer struck && by instanceof LivingEntity f && f != struck) {
            p = struck;
            foe = f;
        } else {
            return;
        }
        if (!foe.isAlive() || Servants.servantOf(foe, p) || !lich(p, COMMAND_UNDEAD)) return;
        command(p, foe);
    }

    /** Turns the wild undead near {@code p} (not {@code foe}, no boss, nobody's pet) on {@code foe} for one battle; how many. */
    static int command(ServerPlayer p, LivingEntity foe) {
        List<Mob> wild = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(COMMAND_REACH),
                m -> m.isAlive() && m != foe && m.getType().is(EntityTypeTags.UNDEAD) && !m.getType().is(Tags.EntityTypes.BOSSES)
                        && !Servants.isServant(m) && !(m instanceof TamableAnimal t && t.isTame()));
        if (wild.isEmpty() || !NicheActs.rationed(p, "command_undead", BATTLE)) return 0;
        long until = p.level().getGameTime() + BATTLE;
        int turned = 0;
        for (Mob m : wild) {
            if (!Servants.bind(m, p, Servants.LICH, until)) break;
            p.serverLevel().sendParticles(ParticleTypes.SOUL, m.getX(), m.getY(0.7), m.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
            turned++;
        }
        if (turned > 0) {
            Servants.order(p, foe);
            p.level().playSound(null, p.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 0.8F, 0.6F);
        }
        return turned;
    }
}
