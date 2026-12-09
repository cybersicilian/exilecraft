package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_tinkers.vessel.VesselItem;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 3 Artefacts' verbs (the Mossback Engine, #2585): stone, moss and gearing. */
final class Act3Verbs {
    /** Pier-Breaker: how deep the pit it opens. */
    static final int PIT_DEPTH = 2;
    /** Verdigris Blade: how long a mossed foe can't heal. */
    static final int MOSS_TICKS = 200;
    /** Burrowing Spear: how far it reaches under the ground, and its rest. */
    static final double UNDERMINE_RANGE = 6.0;
    static final int UNDERMINE_REST = 60;
    /** Gearwheel: how far it seeks a foe, its speed, and how long it rolls. */
    static final double ROLL_RANGE = 16.0, ROLL_SPEED = 0.8;
    static final int ROLL_TICKS = 60;
    /** Mossback Longbow: how far the grapple reaches. */
    static final double GRAPPLE_RANGE = 24.0;
    /** Piston Crossbow: blocks of flight per block of shove, and the most it shoves. */
    static final double PISTON_PER = 3.0, PISTON_MOST = 8.0;
    /** Cogwind Wand: the most turns, and the time between turns. */
    static final int MOST_TURNS = 5, TURN_TICKS = 10;
    /** Rooted Staff: how far its hold reaches. */
    static final double ROOT_RANGE = 4.0;
    /** Drill Wand: the delay before a bored charge bursts, its reach and its damage. */
    static final int BORE_TICKS = 20;
    static final double BORE_RANGE = 3.0;
    static final float BORE_DAMAGE = 6.0F;
    /** Drive-Belt Lash: how far it winds summons, and for how long (Speed V: twice as fast). */
    static final double BELT_RANGE = 24.0;
    static final int BELT_TICKS = 100, BELT_SPEED = 4;
    /** Burrower's Horn: how far it sends summons, and at what. */
    static final double BURROW_RANGE = 32.0;
    /** Wisplight Lute: how far it watches summons' fights, and how long a foe glows after each look. */
    static final double WISP_RANGE = 32.0;
    static final int WISP_TICKS = 40;

    static final ModifierId PITFALL = ArtefactVerbs.verb("pitfall", Pitfall::new);
    static final ModifierId VERDIGRIS = ArtefactVerbs.verb("verdigris", Verdigris::new);
    static final ModifierId UNDERMINE = ArtefactVerbs.marker("undermine");
    static final ModifierId ROLLING = ArtefactVerbs.marker("rolling");
    static final ModifierId GRAPPLE = ArtefactVerbs.marker("grapple");
    static final ModifierId PISTON_SHOT = ArtefactVerbs.marker("piston_shot");
    static final ModifierId WIND_UP = ArtefactVerbs.marker("wind_up");
    static final ModifierId ROOTED = ArtefactVerbs.marker("rooted");
    static final ModifierId BORE_CHARGE = ArtefactVerbs.marker("bore_charge");
    static final ModifierId DRIVE_BELT = ArtefactVerbs.verb("drive_belt", DriveBelt::new);
    static final ModifierId BURROW_CALL = ArtefactVerbs.marker("burrow_call");
    static final ModifierId WISPLIGHT = ArtefactVerbs.marker("wisplight");

    private static final Map<LivingEntity, Long> MOSSED = new WeakHashMap<>();
    private static final Map<ThrownTool, Roll> ROLLERS = new WeakHashMap<>();
    private static final Map<Player, AbstractArrow> ANCHORS = new WeakHashMap<>();
    private static final Map<Player, int[]> TURNS = new WeakHashMap<>();
    private static final List<Charge> CHARGES = new ArrayList<>();

    private record Roll(LivingEntity target, long until) {}

    private record Charge(ServerLevel level, Vec3 at, LivingEntity owner, long due) {}

    private Act3Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act3Verbs::onHeal);
        NeoForge.EVENT_BUS.addListener(Act3Verbs::onUseOnBlock);
        NeoForge.EVENT_BUS.addListener(Act3Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act3Verbs::onJoin);
        NeoForge.EVENT_BUS.addListener(Act3Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act3Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act3Verbs::onKnockBack);
        NeoForge.EVENT_BUS.addListener(Act3Verbs::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Act3Verbs::onPlayerTick);
    }

    /** Pier-Breaker: a charged blow on a foe standing on stone opens the stone under it. */
    static final class Pitfall extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!context.isFullyCharged() || !target.onGround()) return;
            Player p = context.getPlayerAttacker();
            if (p != null && !p.mayBuild()) return;
            pit(target.level(), target.blockPosition().below(), p);
        }
    }

    /** Breaks up to {@link #PIT_DEPTH} stone blocks down from {@code top}, stopping at the first that isn't stone; how many. */
    static int pit(Level level, BlockPos top, Player by) {
        int n = 0;
        for (int i = 0; i < PIT_DEPTH; i++) {
            BlockPos at = top.below(i);
            if (!level.getBlockState(at).is(BlockTags.BASE_STONE_OVERWORLD) || by != null && !level.mayInteract(by, at)) break;
            level.destroyBlock(at, true, by);
            n++;
        }
        return n;
    }

    /** Verdigris Blade: the struck foe is mossed and can't heal. */
    static final class Verdigris extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            moss(target);
            if (target.level() instanceof ServerLevel level) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState()),
                        target.getX(), target.getY(0.5), target.getZ(), 10, 0.25, 0.4, 0.25, 0.05);
            }
        }
    }

    static void moss(LivingEntity foe) {
        MOSSED.put(foe, foe.level().getGameTime() + MOSS_TICKS);
    }

    static boolean mossed(LivingEntity foe) {
        Long until = MOSSED.get(foe);
        return until != null && until > foe.level().getGameTime();
    }

    private static void onHeal(LivingHealEvent e) {
        if (!e.getEntity().level().isClientSide && mossed(e.getEntity())) e.setCanceled(true);
    }

    /** Drive-Belt Lash: a crack winds your summons. */
    static final class DriveBelt extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            for (Mob m : ArtefactVerbs.summons(attacker, BELT_RANGE)) {
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, BELT_TICKS, BELT_SPEED), attacker);
            }
        }
    }

    /** Burrowing Spear: used on the ground, it comes up under the foe you face. */
    private static void onUseOnBlock(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        ItemStack spear = e.getItemStack();
        if (p.level().isClientSide || e.getFace() != Direction.UP || !ArtefactVerbs.has(spear, UNDERMINE)
                || p.getCooldowns().isOnCooldown(spear.getItem())) return;
        LivingEntity foe = ArtefactVerbs.faced(p, UNDERMINE_RANGE);
        if (foe == null) return;
        ToolStack tool = ToolStack.from(spear);
        foe.hurt(p.damageSources().playerAttack(p), tool.getStats().get(ToolStats.ATTACK_DAMAGE));
        if (p.level() instanceof ServerLevel level) {
            BlockState ground = level.getBlockState(foe.blockPosition().below());
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), foe.getX(), foe.getY(), foe.getZ(),
                    16, 0.3, 0.1, 0.3, 0.1);
            level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
        }
        ToolDamageUtil.damageAnimated(tool, 1, p, e.getHand());
        p.getCooldowns().addCooldown(spear.getItem(), UNDERMINE_REST);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Mossback Longbow grapples; Cogwind Wand winds and lets go; Burrower's Horn sends summons under. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItemStack();
        boolean done = false;
        if (p.isShiftKeyDown() && ArtefactVerbs.has(stack, GRAPPLE)) done = grapple(p);
        else if (ArtefactVerbs.has(stack, WIND_UP) && stack.getItem() instanceof VesselItem vessel) done = wind(p, stack, vessel);
        else if (ArtefactVerbs.has(stack, BURROW_CALL) && !p.getCooldowns().isOnCooldown(stack.getItem())) burrow(p);
        if (done) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Mossback Longbow: pulls {@code p} to their last arrow stuck in a block; whether it did. */
    static boolean grapple(Player p) {
        AbstractArrow anchor = ANCHORS.remove(p);
        if (anchor == null || anchor.isRemoved() || anchor.level() != p.level()) return false;
        Vec3 to = anchor.position().subtract(p.position());
        if (to.length() > GRAPPLE_RANGE) return false;
        p.setDeltaMovement(to.normalize().scale(Math.min(2.0, 0.5 + to.length() * 0.12)).add(0, 0.3, 0));
        p.hurtMarked = true;
        p.fallDistance = 0;
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /** Cogwind Wand: sneak-use winds a turn; a plain use with turns wound fires that many casts more. */
    static boolean wind(ServerPlayer p, ItemStack stack, VesselItem vessel) {
        int[] t = TURNS.computeIfAbsent(p, k -> new int[]{0, 0});
        int now = p.tickCount;
        if (p.isShiftKeyDown()) {
            if (now - t[1] >= TURN_TICKS && t[0] < MOST_TURNS) {
                t[0]++;
                t[1] = now;
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CROSSBOW_LOADING_MIDDLE.value(),
                        SoundSource.PLAYERS, 0.8F, 0.8F + 0.15F * t[0]);
            }
            return true;
        }
        if (t[0] == 0 || p.getCooldowns().isOnCooldown(stack.getItem())) return false;
        Vessel.Stats stats = vessel.stats(stack);
        boolean recharge = false;
        for (int i = 0; i <= t[0] && !recharge; i++) {
            DeckRuntime.Played r = DeckRuntime.play(p, stack, stats);
            if (r.outcome() != DeckRuntime.Outcome.CAST) break;
            recharge = r.recharge();
        }
        t[0] = 0;
        p.getCooldowns().addCooldown(stack.getItem(), recharge ? stats.binding().recharge() : stats.shaft().castDelay());
        return true;
    }

    /** Burrower's Horn: your summons come up beside the foe you face; how many. */
    static int burrow(Player p) {
        LivingEntity foe = ArtefactVerbs.faced(p, BURROW_RANGE);
        if (foe == null || !(p.level() instanceof ServerLevel level)) return 0;
        int n = 0;
        for (Mob m : ArtefactVerbs.summons(p, BURROW_RANGE)) {
            BlockState from = level.getBlockState(m.blockPosition().below());
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, from), m.getX(), m.getY(), m.getZ(), 12, 0.3, 0.1, 0.3, 0.1);
            double a = p.getRandom().nextDouble() * Math.PI * 2;
            if (m.randomTeleport(foe.getX() + Math.cos(a) * 1.5, foe.getY(), foe.getZ() + Math.sin(a) * 1.5, true)) {
                m.setTarget(foe);
                n++;
            }
        }
        return n;
    }

    /** Gearwheel: a throw seeks the foe you face. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof ThrownTool wheel)
                || !ArtefactVerbs.has(wheel.getDisplayTool(), ROLLING) || !(wheel.getOwner() instanceof Player p)) return;
        LivingEntity foe = ArtefactVerbs.faced(p, ROLL_RANGE);
        if (foe == null) return;
        wheel.setNoGravity(true);
        ROLLERS.put(wheel, new Roll(foe, e.getLevel().getGameTime() + ROLL_TICKS));
    }

    /** Mossback Longbow's arrows anchor; Drill Wand's bolts bore into stone. */
    private static void onImpact(ProjectileImpactEvent e) {
        Projectile pr = e.getProjectile();
        if (!(pr.level() instanceof ServerLevel level) || !(e.getRayTraceResult() instanceof BlockHitResult hit)) return;
        if (pr instanceof AbstractArrow arrow && ArtefactVerbs.stamped(arrow, GRAPPLE) && arrow.getOwner() instanceof Player p) {
            ANCHORS.put(p, arrow);
        }
        if (ArtefactVerbs.stamped(pr, BORE_CHARGE) && pr.getOwner() instanceof LivingEntity owner
                && level.getBlockState(hit.getBlockPos()).is(BlockTags.BASE_STONE_OVERWORLD)) {
            CHARGES.add(new Charge(level, hit.getLocation(), owner, level.getGameTime() + BORE_TICKS));
            level.playSound(null, hit.getBlockPos(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.0F, 1.4F);
        }
    }

    /** Piston Crossbow: the bolt shoves by how far it flew. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        if (!(e.getSource().getDirectEntity() instanceof Projectile bolt) || !ArtefactVerbs.stamped(bolt, PISTON_SHOT)
                || !(bolt.getOwner() instanceof LivingEntity shooter) || e.getEntity().level().isClientSide) return;
        shove(e.getEntity(), shooter);
    }

    /** Shoves {@code foe} away from {@code shooter}: a block for every {@link #PISTON_PER} between them, at most {@link #PISTON_MOST}. */
    static double shove(LivingEntity foe, LivingEntity shooter) {
        Vec3 away = foe.position().subtract(shooter.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1.0E-4) return 0;
        double blocks = Math.min(PISTON_MOST, away.length() / PISTON_PER);
        double held = 1.0 - foe.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        double speed = blocks * 0.25 * Math.max(0, held);   // ground friction stops a push of v in about 4v blocks
        foe.push(away.normalize().x * speed, 0.1, away.normalize().z * speed);
        foe.hurtMarked = true;
        foe.level().playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.0F, 1.0F);
        return blocks;
    }

    /** Rooted Staff: while drawn, you and allies near you hold your ground. */
    private static void onKnockBack(LivingKnockBackEvent e) {
        LivingEntity who = e.getEntity();
        if (who.level().isClientSide) return;
        for (Player p : who.level().getEntitiesOfClass(Player.class, who.getBoundingBox().inflate(ROOT_RANGE),
                p -> ArtefactVerbs.using(p, ROOTED))) {
            if (who == p || who instanceof Player || who.isAlliedTo(p) || ArtefactVerbs.ownerOf(who) == p) {
                e.setCanceled(true);
                return;
            }
        }
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        roll(level, now);
        Iterator<Charge> it = CHARGES.iterator();
        while (it.hasNext()) {
            Charge c = it.next();
            if (c.level() != level || c.due() > now) continue;
            it.remove();
            burst(level, c.at(), c.owner());
        }
    }

    /** Drill Wand: a bored charge bursts, hurting the foes round it; how many it hurt. */
    static int burst(ServerLevel level, Vec3 at, LivingEntity owner) {
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.3F);
        int n = 0;
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(BORE_RANGE),
                l -> ArtefactVerbs.foe(l, owner) && l.distanceToSqr(at) <= BORE_RANGE * BORE_RANGE)) {
            l.hurt(level.damageSources().explosion(owner, owner), BORE_DAMAGE);
            n++;
        }
        return n;
    }

    /** Gearwheel: each rolling wheel steers for its foe, and climbs what stands in its way. */
    private static void roll(ServerLevel level, long now) {
        if (ROLLERS.isEmpty()) return;
        Iterator<Map.Entry<ThrownTool, Roll>> it = ROLLERS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ThrownTool, Roll> r = it.next();
            ThrownTool wheel = r.getKey();
            if (wheel.level() != level) continue;
            LivingEntity foe = r.getValue().target();
            if (wheel.isRemoved() || !foe.isAlive() || foe.level() != level || r.getValue().until() <= now) {
                it.remove();
                if (!wheel.isRemoved()) wheel.setNoGravity(false);
                continue;
            }
            Vec3 to = foe.getBoundingBox().getCenter().subtract(wheel.position()).normalize().scale(ROLL_SPEED);
            BlockPos ahead = BlockPos.containing(wheel.position().add(to.multiply(1, 0, 1).normalize()));
            if (!level.getBlockState(ahead).getCollisionShape(level, ahead).isEmpty()) to = new Vec3(to.x * 0.3, 0.6, to.z * 0.3);
            wheel.setDeltaMovement(to);
        }
    }

    /** Wisplight Lute: what your summons fight shows through walls while you play. */
    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !ArtefactVerbs.using(p, WISPLIGHT)) return;
        for (Mob m : ArtefactVerbs.summons(p, WISP_RANGE)) {
            LivingEntity foe = m.getTarget();
            if (foe != null && foe.isAlive()) foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, WISP_TICKS, 0, false, false), p);
        }
    }
}
