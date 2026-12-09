package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 4 Artefacts' verbs (the Foundry Keeper, #2586): heat, slag and water against fire. */
final class Act4Verbs {
    /** Quenchblade: hits a wetting holds, and the extra a wet hit does to a fire-born foe. */
    static final int WET_HITS = 3;
    static final float DOUSE_DAMAGE = 6.0F;
    /** Crucible Mace: how far a kill's slag spills, and how long it burns. */
    static final double SPILL_RANGE = 3.0;
    static final int SPILL_SECONDS = 4;
    /** Keeper's Moulded Knives: how long a foothold stays. */
    static final int FOOTHOLD_TICKS = 600;
    /** Slagshot Sling: the pool's reach, how long it lasts, and what it does each second. */
    static final double POOL_RANGE = 2.0;
    static final int POOL_TICKS = 100;
    static final float POOL_DAMAGE = 2.0F;
    /** Bellows Crossbow: the gust's reach and cone (cosine of its half-angle), and how hard it blows. */
    static final double GUST_RANGE = 6.0, GUST_CONE = 0.7, GUST_PUSH = 1.2;
    /** Pyrometer Wand: how long a weak spot shows, and what the next melee hit there does, times the usual. */
    static final int WEAK_TICKS = 100;
    static final float WEAK_HIT = 1.5F;
    /** Sluice Staff: how far round you it puts out fire and stills lava. */
    static final int SLUICE_RANGE = 6;
    /** Imp-Tamer's Lash: how far it reaches your summons, and the fire each bursts with. */
    static final double IMP_RANGE = 24.0;
    static final float IMP_DAMAGE = 4.0F;
    /** Foundry Whistle: how long your summons stay stoked, and how long their hits burn. */
    static final int STOKE_TICKS = 300, STOKE_BURN = 3;
    /** Anvil Lute: how far from you a summon is fireproof. */
    static final double ANVIL_RANGE = 24.0;
    static final String WET = "exile_tinkers:quench_wet";

    static final ModifierId QUENCH = ArtefactVerbs.marker("quench");
    static final ModifierId SPILL = ArtefactVerbs.verb("spill", Spill::new);
    static final ModifierId POUR_OFF = ArtefactVerbs.verb("pour_off", PourOff::new);
    static final ModifierId FOOTHOLD = ArtefactVerbs.marker("foothold");
    static final ModifierId SLAG_POOL = ArtefactVerbs.marker("slag_pool");
    static final ModifierId BELLOWS = ArtefactVerbs.marker("bellows");
    static final ModifierId DISARM = ArtefactVerbs.marker("disarm");
    static final ModifierId PYROMETRY = ArtefactVerbs.marker("pyrometry");
    static final ModifierId SLUICE = ArtefactVerbs.marker("sluice");
    static final ModifierId IMP_BURST = ArtefactVerbs.verb("imp_burst", ImpBurst::new);
    static final ModifierId STOKE = ArtefactVerbs.marker("stoke");
    static final ModifierId ANVIL_SONG = ArtefactVerbs.marker("anvil_song");

    private static final List<Pool> POOLS = new ArrayList<>();
    private static final Map<LivingEntity, Weak> WEAK = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> GUSTED = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> STOKED = new WeakHashMap<>();

    private record Pool(ServerLevel level, Vec3 at, long until) {}

    private record Weak(Player by, long until) {}

    private Act4Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act4Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act4Verbs::onIncoming);
        NeoForge.EVENT_BUS.addListener(Act4Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act4Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act4Verbs::onJoin);
        NeoForge.EVENT_BUS.addListener(Act4Verbs::onStopUsing);
        NeoForge.EVENT_BUS.addListener(Act4Verbs::onLevelTick);
    }

    /** Crucible Mace: a foe it kills spills slag that lights the foes round it. */
    static final class Spill extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.isDeadOrDying()) spill(target, attacker);
        }
    }

    /** Sets alight every foe of {@code by}'s within {@link #SPILL_RANGE} of {@code dead}; how many. */
    static int spill(LivingEntity dead, LivingEntity by) {
        int n = 0;
        for (LivingEntity l : dead.level().getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(SPILL_RANGE),
                l -> l != dead && ArtefactVerbs.foe(l, by))) {
            l.igniteForSeconds(SPILL_SECONDS);
            n++;
        }
        if (dead.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.LAVA, dead.getX(), dead.getY(0.5), dead.getZ(), 12, 0.6, 0.3, 0.6, 0.1);
            level.playSound(null, dead.getX(), dead.getY(), dead.getZ(), SoundEvents.LAVA_POP, SoundSource.PLAYERS, 1.0F, 0.8F);
        }
        return n;
    }

    /** Pourer's Cleaver: a hit on a burning foe puts it out and deals the burning it had left at once. */
    static final class PourOff extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.isAlive()) pourOff(target);
        }
    }

    /** Puts {@code foe}'s fire out and deals its burning left at once, 1 a second; what it dealt. */
    static float pourOff(LivingEntity foe) {
        int ticks = foe.getRemainingFireTicks();
        if (ticks <= 0) return 0;
        float left = (float) Math.ceil(ticks / 20.0);
        foe.clearFire();
        foe.invulnerableTime = 0;
        foe.hurt(foe.damageSources().onFire(), left);
        foe.level().playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 1.0F);
        return left;
    }

    /** Imp-Tamer's Lash: your fireproof summons burst on the foe and re-form beside you. */
    static final class ImpBurst extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!(target.level() instanceof ServerLevel level)) return;
            int n = 0;
            for (Mob m : ArtefactVerbs.summons(attacker, IMP_RANGE)) {
                if (!m.fireImmune()) continue;
                level.sendParticles(ParticleTypes.FLAME, m.getX(), m.getY(0.5), m.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
                double a = attacker.getRandom().nextDouble() * Math.PI * 2;
                m.teleportTo(attacker.getX() + Math.cos(a) * 1.5, attacker.getY(), attacker.getZ() + Math.sin(a) * 1.5);
                n++;
            }
            if (n == 0 || !target.isAlive()) return;
            level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(0.5), target.getZ(), 10 * n, 0.4, 0.5, 0.4, 0.08);
            target.invulnerableTime = 0;
            target.hurt(attacker.damageSources().onFire(), IMP_DAMAGE * n);
            target.igniteForSeconds(3);
        }
    }

    /** Quenchblade wets in water; Foundry Whistle stokes your summons. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItemStack();
        boolean done = false;
        if (ArtefactVerbs.has(stack, QUENCH) && p.isInWaterOrRain()) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(WET, WET_HITS));
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.8F, 1.3F);
            done = true;
        } else if (ArtefactVerbs.has(stack, STOKE) && !p.getCooldowns().isOnCooldown(stack.getItem())) {
            STOKED.put(p, p.level().getGameTime() + STOKE_TICKS);
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8F, 0.6F);
        }
        if (done) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Whether {@code owner}'s summons are stoked now. */
    static boolean stoked(LivingEntity owner) {
        Long until = STOKED.get(owner);
        return until != null && until > owner.level().getGameTime();
    }

    /**
     * Quenchblade douses fire-born foes; Pyrometer's weak spots take the next blow; stoked summons' hits burn; Anvil Lute
     * fireproofs summons.
     */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        LivingEntity target = e.getEntity();
        DamageSource src = e.getSource();
        if (target.level().isClientSide) return;
        if (src.getEntity() instanceof Player p && src.getDirectEntity() == p && src.is(DamageTypes.PLAYER_ATTACK)) {
            ItemStack blade = p.getMainHandItem();
            if (target.fireImmune() && ArtefactVerbs.has(blade, QUENCH) && douse(blade)) {
                e.setAmount(e.getAmount() + DOUSE_DAMAGE);
                if (target.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY(0.6), target.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
                }
                target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 0.9F);
            }
            Weak w = WEAK.get(target);
            if (w != null && w.by() == p && w.until() > target.level().getGameTime()) {
                WEAK.remove(target);
                e.setAmount(e.getAmount() * WEAK_HIT);
            }
        }
        if (src.getEntity() instanceof Mob striker && src.getDirectEntity() == striker && ArtefactVerbs.ownerOf(striker) instanceof LivingEntity owner
                && stoked(owner)) {
            target.igniteForSeconds(STOKE_BURN);
        }
        if (target instanceof Mob m && src.is(DamageTypeTags.IS_FIRE) && ArtefactVerbs.ownerOf(m) instanceof Player owner
                && ArtefactVerbs.using(owner, ANVIL_SONG) && owner.distanceToSqr(m) <= ANVIL_RANGE * ANVIL_RANGE) {
            m.clearFire();
            e.setCanceled(true);
        }
    }

    /** Spends one wet hit of {@code blade}; whether it had one. */
    static boolean douse(ItemStack blade) {
        int wet = blade.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(WET);
        if (wet <= 0) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, blade, tag -> {
            if (wet > 1) tag.putInt(WET, wet - 1);
            else tag.remove(WET);
        });
        return true;
    }

    /** Disarming Staff knocks a mob's weapon away; Pyrometer Wand finds a hot foe's weak spot. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0) return;
        LivingEntity target = e.getEntity();
        if (target instanceof Mob m && ArtefactVerbs.spellHit(e.getSource(), p, DISARM)) disarm(m);
        if ((target.isOnFire() || target.fireImmune()) && ArtefactVerbs.spellHit(e.getSource(), p, PYROMETRY)) {
            WEAK.put(target, new Weak(p, target.level().getGameTime() + WEAK_TICKS));
            ((ServerLevel) target.level()).sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(),
                    8, 0.2, 0.3, 0.2, 0.1);
        }
    }

    /** Disarming Staff: what {@code m} holds in its main hand is knocked away and breaks; whether it held anything. */
    static boolean disarm(Mob m) {
        ItemStack held = m.getMainHandItem();
        if (held.isEmpty()) return false;
        if (m.level() instanceof ServerLevel level) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, held), m.getX(), m.getY(0.7), m.getZ(), 10, 0.2, 0.2, 0.2, 0.1);
        }
        m.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        m.level().playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /** Keeper's knives leave a foothold in a wall; Slagshot shot leaves a slag pool. */
    private static void onImpact(ProjectileImpactEvent e) {
        Projectile pr = e.getProjectile();
        if (!(pr.level() instanceof ServerLevel level)) return;
        if (e.getRayTraceResult() instanceof BlockHitResult hit && pr instanceof ThrownTool knife
                && ArtefactVerbs.has(knife.getDisplayTool(), FOOTHOLD) && hit.getDirection().getAxis().isHorizontal()) {
            foothold(level, hit.getBlockPos().relative(hit.getDirection()), hit.getDirection(),
                    knife.getOwner() instanceof Player p ? p : null);
        }
        if (ArtefactVerbs.stamped(pr, SLAG_POOL)) {
            POOLS.add(new Pool(level, e.getRayTraceResult().getLocation(), level.getGameTime() + POOL_TICKS));
            level.playSound(null, pr.getX(), pr.getY(), pr.getZ(), SoundEvents.LAVA_POP, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    /** Keeper's Moulded Knives: a ledge at {@code at}, against the wall it faces out from; whether it went in. */
    static boolean foothold(ServerLevel level, BlockPos at, Direction out, Player by) {
        BlockState ledge = Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.FACING, out);
        if (!TempBlocks.place(level, at, ledge, FOOTHOLD_TICKS, by)) return false;
        level.playSound(null, at, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.8F, 1.2F);
        return true;
    }

    /** Bellows Crossbow: a shot comes with a gust. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof AbstractArrow arrow)
                || !ArtefactVerbs.has(ArtefactVerbs.launcher(arrow), BELLOWS) || !(arrow.getOwner() instanceof LivingEntity shooter)) return;
        long now = e.getLevel().getGameTime();
        if (GUSTED.getOrDefault(shooter, -1L) == now) return;   // one gust for a multishot
        GUSTED.put(shooter, now);
        gust(shooter, arrow);
    }

    /** Blows foes and others' shots in the cone ahead of {@code from} back; how many foes it moved. */
    static int gust(LivingEntity from, Entity own) {
        Vec3 eye = from.getEyePosition(), look = from.getLookAngle();
        int n = 0;
        for (Entity e : from.level().getEntities(from, from.getBoundingBox().inflate(GUST_RANGE), x -> x != own)) {
            Vec3 to = e.position().subtract(eye);
            if (to.length() > GUST_RANGE || to.normalize().dot(look) < GUST_CONE) continue;
            if (e instanceof Projectile pr && pr.getOwner() != from) {
                pr.setDeltaMovement(look.scale(Math.max(0.5, pr.getDeltaMovement().length())));
                pr.hasImpulse = true;
            } else if (ArtefactVerbs.foe(e, from) && e instanceof LivingEntity l) {
                double held = Math.max(0, 1.0 - l.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                l.push(look.x * GUST_PUSH * held, 0.2 * held, look.z * GUST_PUSH * held);
                l.hurtMarked = true;
                n++;
            }
        }
        if (from.level() instanceof ServerLevel level) {
            Vec3 at = eye.add(look.scale(2));
            level.sendParticles(ParticleTypes.GUST, at.x, at.y, at.z, 3, 0.5, 0.3, 0.5, 0);
            level.playSound(null, from.getX(), from.getY(), from.getZ(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 0.9F);
        }
        return n;
    }

    /** Sluice Staff: a cast puts out the fire and stills the lava round you. */
    private static void onStopUsing(LivingEntityUseItemEvent.Stop e) {
        if (e.getEntity() instanceof ServerPlayer p && ArtefactVerbs.has(e.getItem(), SLUICE)) sluice((ServerLevel) p.level(), p);
    }

    /** Puts out fire within {@link #SLUICE_RANGE} of {@code p} and turns lava to stone; how many blocks it changed. */
    static int sluice(ServerLevel level, Player p) {
        int n = 0;
        BlockPos at = p.blockPosition();
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-SLUICE_RANGE, -SLUICE_RANGE, -SLUICE_RANGE),
                at.offset(SLUICE_RANGE, SLUICE_RANGE, SLUICE_RANGE))) {
            BlockState s = level.getBlockState(b);
            boolean fire = s.is(BlockTags.FIRE), lava = s.getFluidState().is(FluidTags.LAVA);
            if (!fire && !lava || !level.mayInteract(p, b)) continue;
            if (fire) level.removeBlock(b, false);
            else level.setBlockAndUpdate(b, s.getFluidState().isSource() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
            n++;
        }
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SLUICE_RANGE),
                l -> l == p || l instanceof Player || ArtefactVerbs.ownerOf(l) == p)) {
            l.clearFire();
        }
        level.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY(), p.getZ(), 40, SLUICE_RANGE / 2.0, 0.5, SLUICE_RANGE / 2.0, 0.2);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 0.7F);
        return n;
    }

    /** Slag pools burn what stands in them, and cool when their time is up. */
    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || POOLS.isEmpty()) return;
        long now = level.getGameTime();
        Iterator<Pool> it = POOLS.iterator();
        while (it.hasNext()) {
            Pool pool = it.next();
            if (pool.level() != level) continue;
            if (pool.until() <= now) {
                it.remove();
                continue;
            }
            Vec3 at = pool.at();
            if (now % 10 == 0) level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 2, POOL_RANGE / 2, 0.05, POOL_RANGE / 2, 0);
            if (now % 20 != 0) continue;
            for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(POOL_RANGE, 1.5, POOL_RANGE),
                    l -> l.isAlive() && !(l instanceof Player) && ArtefactVerbs.ownerOf(l) == null && l.onGround())) {
                l.hurt(level.damageSources().hotFloor(), POOL_DAMAGE);
            }
        }
    }
}
