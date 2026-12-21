package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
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

/** The Act 8 Artefacts' verbs (the Ender Dragon, #2587): rifts, gates, the void and the dragon's brood. */
final class Act8Verbs {
    /** Dragon Harpoon: how big a creature must be to ride, how far the throw may be, and how long the ride lasts. */
    static final float RIDE_WIDTH = 1.4F, RIDE_HEIGHT = 2.5F;
    static final double RIDE_RANGE = 16.0;
    static final int RIDE_TICKS = 100;
    /** Chorus Quarterstaff: how far it reaches to swap, and its rest. */
    static final double SWAP_RANGE = 12.0;
    static final int SWAP_REST = 100;
    /** Gateway Crossbow: how long a pair of gates stands, and how near a shot must pass to go through. */
    static final int GATE_TICKS = 600;
    static final double GATE_REACH = 1.0;
    /** Starfall Sling: how far off it aims, and the most sky it falls from. */
    static final double STAR_RANGE = 32.0;
    static final int STAR_HEIGHT = 16;
    /** Wyrmbreath Bow: how long the breath clings, how far it reaches, and what it does each second. */
    static final int BREATH_TICKS = 100;
    static final double BREATH_RANGE = 2.0;
    static final float BREATH_DAMAGE = 2.0F;
    /** Gate Wand: how far it reaches back to its mark, whom it brings along, and its rest. */
    static final double RECALL_RANGE = 128.0, RECALL_ALONG = 4.0;
    static final int RECALL_REST = 600;
    /** Crystal-Keeper's Staff: how long a crystal stands, how near you must be to it, its heal a second, and its guard. */
    static final int CRYSTAL_TICKS = 400;
    static final double CRYSTAL_REACH = 8.0, CRYSTAL_GUARD = 2.0;
    static final float CRYSTAL_HEAL = 1.0F;
    /** Shulker Wand: how long a foe stays shut in its shell. */
    static final int SHELL_TICKS = 80;
    /** Mite Lash: how long the itch lasts. */
    static final int ITCH_TICKS = 200;
    /** Wyrmling Horn: how long the wyrmling stays, how far it breathes, and what its breath does. */
    static final int WYRMLING_TICKS = 400;
    static final double WYRMLING_REACH = 8.0;
    static final float WYRMLING_BREATH = 3.0F;
    /** Void Lute: how far it hears your summons, how long a foe's lost health stays lost, and the most it can lose. */
    static final double VOID_RANGE = 24.0;
    static final int VOID_TICKS = 600;
    static final float VOID_MOST = 0.5F;
    static final ResourceLocation VOID_ID = ExileTinkers.id("artefact/void_song");

    static final ModifierId HARPOON_RIDE = ArtefactVerbs.marker("harpoon_ride");
    static final ModifierId BANISH = ArtefactVerbs.verb("banish", Banish::new);
    static final ModifierId CHORUS_SWAP = ArtefactVerbs.marker("chorus_swap");
    static final ModifierId GATEWAY = ArtefactVerbs.marker("gateway");
    static final ModifierId STARFALL = ArtefactVerbs.marker("starfall");
    static final ModifierId WYRMBREATH = ArtefactVerbs.marker("wyrmbreath");
    static final ModifierId GATE_MARK = ArtefactVerbs.marker("gate_mark");
    static final ModifierId KEEPER_CRYSTAL = ArtefactVerbs.marker("keeper_crystal");
    static final ModifierId SHELL = ArtefactVerbs.marker("shell");
    static final ModifierId ITCH = ArtefactVerbs.verb("itch", Itch::new);
    static final ModifierId WYRMLING = ArtefactVerbs.marker("wyrmling");
    static final ModifierId VOID_SONG = ArtefactVerbs.marker("void_song");

    private static final Map<Player, Long> RIDES = new WeakHashMap<>();
    private static final Map<Player, Gates> GATES = new WeakHashMap<>();
    private static final Map<LivingEntity, Breath> BREATHING = new WeakHashMap<>();
    private static final Map<Player, Mark> MARKS = new WeakHashMap<>();
    private static final Map<Player, Crystal> CRYSTALS = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> SHELLED = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> ITCHING = new WeakHashMap<>();
    private static final Map<Phantom, Player> WYRMLINGS = new WeakHashMap<>();
    private static final Map<LivingEntity, Shred> SHREDDED = new WeakHashMap<>();
    /** Where a shot keeps the game time it last went through a gate. */
    private static final String GATED = "exile_tinkers:gated";

    /** A pair of gates: the first, the second once it is shot, and until when they stand. */
    private static final class Gates {
        final ServerLevel level;
        final Vec3 a;
        Vec3 b;
        long until;

        Gates(ServerLevel level, Vec3 a, long until) {
            this.level = level;
            this.a = a;
            this.until = until;
        }
    }

    private record Breath(LivingEntity owner, long until) {}

    private record Mark(ServerLevel level, Vec3 at) {}

    private record Crystal(ServerLevel level, BlockPos at, long until) {}

    private record Shred(int lost, long until) {}

    private Act8Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act8Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act8Verbs::onJoin);
        NeoForge.EVENT_BUS.addListener(Act8Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act8Verbs::onStopUsing);
        NeoForge.EVENT_BUS.addListener(Act8Verbs::onIncoming);
        NeoForge.EVENT_BUS.addListener(Act8Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act8Verbs::onLevelTick);
    }

    /** Whether {@code e} is a boss, which no Artefact moves, shuts away or banishes. */
    static boolean boss(Entity e) {
        return e.getType().is(Tags.EntityTypes.BOSSES);
    }

    /** Who brought or owns {@code m}: its tamer, or whoever called it in for a while; or null. */
    static LivingEntity master(Mob m) {
        LivingEntity owner = ArtefactVerbs.ownerOf(m);
        return owner != null ? owner : Brought.owner(m);
    }

    /** Whether {@code e} is {@code to} or on their side: another player, or a creature they own or brought in. */
    static boolean ally(Entity e, LivingEntity to) {
        return e == to || e instanceof Player || e instanceof Mob m && master(m) == to;
    }

    /** Rift Axe: a charged blow sends a summoned creature back through a rift. */
    static final class Banish extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (context.isFullyCharged() && ArtefactVerbs.foe(target, attacker)) banish(target, attacker);
        }
    }

    /** Whether {@code e} was summoned by someone other than {@code by}: a vex, a mob's own creature, or another's brought-in mob. */
    static boolean summoned(LivingEntity e, LivingEntity by) {
        if (boss(e) || !(e instanceof Mob m)) return false;
        if (e instanceof Vex) return true;
        if (e instanceof OwnableEntity own && own.getOwner() != null && !(own.getOwner() instanceof Player)) return true;
        LivingEntity brought = Brought.owner(m);
        return brought != null && brought != by;
    }

    /** Sends {@code e} back where it came from, gone at once with nothing left, if it was summoned; whether it did. */
    static boolean banish(LivingEntity e, LivingEntity by) {
        if (!summoned(e, by) || !(e.level() instanceof ServerLevel level)) return false;
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY(0.5), e.getZ(), 30, 0.3, 0.5, 0.3, 0.05);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.5F);
        e.discard();
        return true;
    }

    /** Mite Lash: a crack plants an itching mite in the foe. */
    static final class Itch extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.isAlive()) itch(target);
        }
    }

    /** {@code foe} itches for {@link #ITCH_TICKS}. */
    static void itch(LivingEntity foe) {
        ITCHING.put(foe, foe.level().getGameTime() + ITCH_TICKS);
    }

    /** Whether {@code foe} itches now. */
    static boolean itching(LivingEntity foe) {
        Long until = ITCHING.get(foe);
        return until != null && until > foe.level().getGameTime();
    }

    /** Whether {@code e} is shut in a Shulker Wand's shell now. */
    static boolean shelled(Entity e) {
        Long until = e instanceof LivingEntity l ? SHELLED.get(l) : null;
        return until != null && until > e.level().getGameTime();
    }

    /** Shuts {@code foe} in a shell for {@link #SHELL_TICKS}, unless it is a boss; whether it did. */
    static boolean shell(LivingEntity foe) {
        if (boss(foe)) return false;
        SHELLED.put(foe, foe.level().getGameTime() + SHELL_TICKS);
        if (foe instanceof Mob m) {
            m.setTarget(null);
            m.getNavigation().stop();
        }
        foe.level().playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.SHULKER_CLOSE, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /** Dragon Harpoon hauls you up; Gateway Crossbow's bolts open gates. */
    private static void onImpact(ProjectileImpactEvent e) {
        Projectile pr = e.getProjectile();
        if (!(pr.level() instanceof ServerLevel level)) return;
        HitResult hit = e.getRayTraceResult();
        if (pr instanceof ThrownTool spear && ArtefactVerbs.has(spear.getDisplayTool(), HARPOON_RIDE) && spear.getOwner() instanceof Player p
                && hit instanceof EntityHitResult eh && eh.getEntity() instanceof LivingEntity foe) {
            ride(p, foe);
        }
        if (ArtefactVerbs.stamped(pr, GATEWAY) && hit instanceof BlockHitResult bh && pr.getOwner() instanceof Player p) {
            gate(p, level, bh.getLocation());
        }
    }

    /** Dragon Harpoon: {@code p} is hauled onto {@code foe}'s back if it is big, near and no boss; whether it was. */
    static boolean ride(Player p, LivingEntity foe) {
        if (boss(foe) || !foe.isAlive() || !ArtefactVerbs.foe(foe, p) || p.isPassenger() || foe.isVehicle()
                || foe.getBbWidth() < RIDE_WIDTH && foe.getBbHeight() < RIDE_HEIGHT || p.distanceTo(foe) > RIDE_RANGE) return false;
        if (!p.startRiding(foe, true)) return false;
        RIDES.put(p, p.level().getGameTime() + RIDE_TICKS);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 0.6F);
        return true;
    }

    /** Gateway Crossbow: a bolt in a block opens the first gate of a pair, or the second; whether the pair is open now. */
    static boolean gate(Player p, ServerLevel level, Vec3 at) {
        Gates g = GATES.get(p);
        long now = level.getGameTime();
        if (g == null || g.b != null || g.level != level || g.until <= now) {
            GATES.put(p, new Gates(level, at, now + GATE_TICKS));
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.3F, 2.0F);
            return false;
        }
        g.b = at;
        g.until = now + GATE_TICKS;
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.4F, 1.4F);
        return true;
    }

    /** Starfall Sling: a shot leaves the sky over the foe faced, or over the block aimed at, and falls on it. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof Projectile pr)) return;
        if (pr.getOwner() instanceof LivingEntity owner && shelled(owner)) {
            e.setCanceled(true);
            return;
        }
        if (!(pr.getOwner() instanceof Player p) || !ArtefactVerbs.has(ArtefactVerbs.launcher(pr), STARFALL)) return;
        Vec3 spot = aimed(p);
        if (spot == null) return;
        int sky = 0;
        BlockPos at = BlockPos.containing(spot);
        while (sky < STAR_HEIGHT && level.getBlockState(at.above(sky + 1)).getCollisionShape(level, at.above(sky + 1)).isEmpty()) sky++;
        if (sky < 3) return;
        pr.setPos(spot.x, spot.y + sky, spot.z);
        pr.setDeltaMovement(0, -1.5, 0);
        level.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + sky, spot.z, 6, 0.2, 0.2, 0.2, 0.02);
    }

    /** Where {@code p} aims within {@link #STAR_RANGE}: the feet of the foe they face, or the top of the block they look at. */
    static Vec3 aimed(Player p) {
        LivingEntity foe = ArtefactVerbs.faced(p, STAR_RANGE);
        if (foe != null) return foe.position();
        HitResult hit = p.pick(STAR_RANGE, 1.0F, false);
        return hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK ? Vec3.atBottomCenterOf(bh.getBlockPos().above()) : null;
    }

    /** Chorus Quarterstaff swaps; Gate Wand marks and recalls; Wyrmling Horn calls. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItemStack();
        boolean done = false;
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return;
        if (ArtefactVerbs.has(stack, CHORUS_SWAP)) {
            LivingEntity foe = ArtefactVerbs.faced(p, SWAP_RANGE);
            done = foe != null && swap(p, foe);
            if (done) p.getCooldowns().addCooldown(stack.getItem(), SWAP_REST);
        } else if (p.isShiftKeyDown() && ArtefactVerbs.has(stack, GATE_MARK)) {
            done = true;
            if (recall(p) > 0) p.getCooldowns().addCooldown(stack.getItem(), RECALL_REST);
        } else if (ArtefactVerbs.has(stack, WYRMLING)) {
            wyrmling(p);
        }
        if (done) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Chorus Quarterstaff: {@code p} and {@code foe} change places, unless it is a boss; whether they did. */
    static boolean swap(LivingEntity p, LivingEntity foe) {
        if (boss(foe) || foe.level() != p.level()) return false;
        Vec3 a = p.position(), b = foe.position();
        p.teleportTo(b.x, b.y, b.z);
        foe.teleportTo(a.x, a.y, a.z);
        p.resetFallDistance();
        p.level().playSound(null, a.x, a.y, a.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        p.level().playSound(null, b.x, b.y, b.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /**
     * Gate Wand: with no mark here, marks where {@code p} stands and brings nobody (0); with one, brings {@code p} and the
     * players and summons of theirs within {@link #RECALL_ALONG} back to it and clears it; how many it brought.
     */
    static int recall(Player p) {
        ServerLevel level = (ServerLevel) p.level();
        Mark m = MARKS.get(p);
        if (m == null || m.level() != level || m.at().distanceTo(p.position()) > RECALL_RANGE) {
            MARKS.put(p, new Mark(level, p.position()));
            level.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 0.2, p.getZ(), 30, 0.4, 0.1, 0.4, 0.2);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.6F, 1.4F);
            return 0;
        }
        MARKS.remove(p);
        List<LivingEntity> along = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RECALL_ALONG),
                l -> l != p && l.isAlive() && (l instanceof Player || l instanceof Mob mob && master(mob) == p)));
        along.add(p);
        for (LivingEntity l : along) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, l.getX(), l.getY(0.5), l.getZ(), 12, 0.3, 0.5, 0.3, 0.05);
            l.teleportTo(m.at().x, m.at().y, m.at().z);
            l.resetFallDistance();
        }
        level.playSound(null, m.at().x, m.at().y, m.at().z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.8F);
        return along.size();
    }

    /** Wyrmling Horn: a wyrmling comes for a while; it, or null. */
    static Phantom wyrmling(Player p) {
        Phantom w = com.cybersicilian.exile_tinkers.artefact.summon.Summons.WYRMLING.get().create(p.level());
        if (w == null) return null;
        w.setPhantomSize(0);
        w.moveTo(p.getX(), p.getY() + 2.5, p.getZ(), p.getYRot(), 0);
        w.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, WYRMLING_TICKS + 40, 0, false, false));
        Brought.add(w, p, WYRMLING_TICKS);
        WYRMLINGS.put(w, p);
        p.level().addFreshEntity(w);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.4F, 2.0F);
        return w;
    }

    /** Crystal-Keeper's Staff raises its crystal. */
    private static void onStopUsing(LivingEntityUseItemEvent.Stop e) {
        if (e.getEntity() instanceof ServerPlayer p && ArtefactVerbs.has(e.getItem(), KEEPER_CRYSTAL)) crystal(p);
    }

    /** Crystal-Keeper's Staff: a crystal stands beside {@code p}, in place of any they had; whether it went in. */
    static boolean crystal(Player p) {
        ServerLevel level = (ServerLevel) p.level();
        Crystal old = CRYSTALS.remove(p);
        if (old != null && TempBlocks.ours(old.level(), old.at())) old.level().removeBlock(old.at(), false);
        BlockPos behind = p.blockPosition().relative(p.getDirection().getOpposite());
        for (BlockPos at : new BlockPos[]{behind, behind.above()}) {
            if (TempBlocks.place(level, at, Blocks.END_ROD.defaultBlockState(), CRYSTAL_TICKS, p)) {
                CRYSTALS.put(p, new Crystal(level, at, level.getGameTime() + CRYSTAL_TICKS));
                level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.0F);
                return true;
            }
        }
        return false;
    }

    /** A shelled foe takes no harm and does none. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (SHELLED.isEmpty() || e.getEntity().level().isClientSide) return;
        if (shelled(e.getEntity()) || e.getSource().getEntity() != null && shelled(e.getSource().getEntity())) e.setCanceled(true);
    }

    /** Wyrmbreath arrows leave breath; Shulker spells shell; an itching foe drops its fight; Void Lute's summons shred. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        LivingEntity target = e.getEntity();
        DamageSource src = e.getSource();
        if (!(target.level() instanceof ServerLevel level) || e.getNewDamage() <= 0) return;
        long now = level.getGameTime();
        if (itching(target) && target instanceof Mob m) m.setTarget(null);
        if (src.getEntity() instanceof LivingEntity by && ArtefactVerbs.stamped(src.getDirectEntity(), WYRMBREATH)) {
            BREATHING.put(target, new Breath(by, now + BREATH_TICKS));
        }
        if (src.getEntity() instanceof ServerPlayer p && ArtefactVerbs.spellHit(src, p, SHELL) && target.isAlive()) shell(target);
        if (src.getEntity() instanceof Mob summon && master(summon) instanceof Player owner && ArtefactVerbs.using(owner, VOID_SONG)
                && owner.distanceToSqr(summon) <= VOID_RANGE * VOID_RANGE && ArtefactVerbs.foe(target, owner) && target.isAlive()) {
            shred(target, now);
        }
    }

    /** Void Lute: {@code foe} loses one more of its most health, up to {@link #VOID_MOST} of it; how much it has lost now. */
    static int shred(LivingEntity foe, long now) {
        AttributeInstance max = foe.getAttribute(Attributes.MAX_HEALTH);
        if (max == null) return 0;
        Shred had = SHREDDED.get(foe);
        int lost = had == null ? 0 : had.lost();
        double whole = foe.getMaxHealth() + lost;
        int next = (int) Math.min(lost + 1, Math.floor(whole * VOID_MOST));
        max.addOrUpdateTransientModifier(new AttributeModifier(VOID_ID, -next, AttributeModifier.Operation.ADD_VALUE));
        if (foe.getHealth() > foe.getMaxHealth()) foe.setHealth(foe.getMaxHealth());
        SHREDDED.put(foe, new Shred(next, now + VOID_TICKS));
        return next;
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        gates(level, now);
        if (now % 5 == 0) shells(level, now);
        if (now % 20 != 0) return;
        rides(level, now);
        breaths(level, now);
        crystals(level, now);
        wyrmlings(level, now);
        Iterator<Map.Entry<LivingEntity, Shred>> it = SHREDDED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Shred> s = it.next();
            if (s.getKey().level() != level || s.getValue().until() > now && s.getKey().isAlive()) continue;
            it.remove();
            AttributeInstance max = s.getKey().getAttribute(Attributes.MAX_HEALTH);
            if (max != null) max.removeModifier(VOID_ID);
        }
    }

    /** Gateway Crossbow: an owner's shots in flight near one gate come out of the other, flying on. */
    private static void gates(ServerLevel level, long now) {
        Iterator<Map.Entry<Player, Gates>> it = GATES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Player, Gates> entry = it.next();
            Gates g = entry.getValue();
            if (g.level != level) continue;
            if (g.until <= now || !entry.getKey().isAlive()) {
                it.remove();
                continue;
            }
            if (g.b == null) continue;
            if (now % 10 == 0) {
                for (Vec3 at : new Vec3[]{g.a, g.b}) level.sendParticles(ParticleTypes.PORTAL, at.x, at.y, at.z, 8, 0.3, 0.3, 0.3, 0.3);
            }
            pass(level, entry.getKey(), g.a, g.b, now);
            pass(level, entry.getKey(), g.b, g.a, now);
        }
    }

    /** Moves {@code owner}'s moving shots near {@code in} out at {@code out}, keeping their flight. */
    private static void pass(ServerLevel level, Player owner, Vec3 in, Vec3 out, long now) {
        for (Projectile pr : level.getEntitiesOfClass(Projectile.class, new AABB(in, in).inflate(GATE_REACH),
                pr -> pr.getOwner() == owner && pr.getDeltaMovement().lengthSqr() > 0.04
                        && now - pr.getPersistentData().getLong(GATED) > 20)) {
            Vec3 v = pr.getDeltaMovement();
            Vec3 to = out.add(v.normalize().scale(GATE_REACH + 0.5));
            pr.setPos(to.x, to.y, to.z);
            pr.getPersistentData().putLong(GATED, now);
            pr.hasImpulse = true;
        }
    }

    /** Dragon Harpoon: a ride ends when its time is up or the beast falls. */
    private static void rides(ServerLevel level, long now) {
        Iterator<Map.Entry<Player, Long>> it = RIDES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Player, Long> r = it.next();
            Player p = r.getKey();
            if (p.level() != level) continue;
            if (!p.isPassenger()) {
                it.remove();
            } else if (r.getValue() <= now || !p.getVehicle().isAlive()) {
                it.remove();
                p.stopRiding();
            }
        }
    }

    /** Wyrmbreath: breath clinging to a foe burns the other foes beside it. */
    private static void breaths(ServerLevel level, long now) {
        Iterator<Map.Entry<LivingEntity, Breath>> it = BREATHING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Breath> b = it.next();
            LivingEntity carrier = b.getKey();
            if (carrier.level() != level) continue;
            if (!carrier.isAlive() || b.getValue().until() <= now) {
                it.remove();
                continue;
            }
            LivingEntity owner = b.getValue().owner();
            level.sendParticles(ParticleTypes.DRAGON_BREATH, carrier.getX(), carrier.getY(0.5), carrier.getZ(), 10, 0.6, 0.4, 0.6, 0.01);
            for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, carrier.getBoundingBox().inflate(BREATH_RANGE),
                    l -> l != carrier && ArtefactVerbs.foe(l, owner))) {
                l.hurt(level.damageSources().indirectMagic(owner, owner), BREATH_DAMAGE);
            }
        }
    }

    /** Crystal-Keeper's Staff: a crystal heals its keeper nearby, and shatters when a foe comes up to it. */
    private static void crystals(ServerLevel level, long now) {
        Iterator<Map.Entry<Player, Crystal>> it = CRYSTALS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Player, Crystal> c = it.next();
            Crystal cr = c.getValue();
            if (cr.level() != level) continue;
            Player p = c.getKey();
            if (cr.until() <= now || !TempBlocks.ours(level, cr.at())) {
                it.remove();
                continue;
            }
            Vec3 at = Vec3.atCenterOf(cr.at());
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(CRYSTAL_GUARD),
                    l -> ArtefactVerbs.foe(l, p)).isEmpty()) {
                it.remove();
                level.removeBlock(cr.at(), false);
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 20, 0.3, 0.3, 0.3, 0.1);
                level.playSound(null, cr.at(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.2F, 0.8F);
                continue;
            }
            if (p.isAlive() && p.level() == level && p.position().distanceTo(at) <= CRYSTAL_REACH && p.getHealth() < p.getMaxHealth()) {
                p.heal(CRYSTAL_HEAL);
                Vec3 mid = at.lerp(p.getEyePosition(), 0.5);
                level.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 2, 0.1, 0.1, 0.1, 0);
            }
        }
    }

    /** Shulker Wand: a shelled foe stays put and shows its shell. */
    private static void shells(ServerLevel level, long now) {
        Iterator<Map.Entry<LivingEntity, Long>> it = SHELLED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Long> s = it.next();
            LivingEntity foe = s.getKey();
            if (foe.level() != level) continue;
            if (!foe.isAlive() || s.getValue() <= now) {
                it.remove();
                continue;
            }
            Vec3 v = foe.getDeltaMovement();
            foe.setDeltaMovement(0, Math.min(v.y, 0), 0);
            if (foe instanceof Mob m) {
                m.getNavigation().stop();
                m.setTarget(null);
            }
            if (now % 20 == 0) level.sendParticles(ParticleTypes.END_ROD, foe.getX(), foe.getY(0.5), foe.getZ(), 6, 0.4, 0.5, 0.4, 0);
        }
    }

    /** Wyrmling Horn: each wyrmling breathes on the nearest foe within reach every other second. */
    private static void wyrmlings(ServerLevel level, long now) {
        if (now % 40 != 0) return;
        Iterator<Map.Entry<Phantom, Player>> it = WYRMLINGS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Phantom, Player> w = it.next();
            Phantom wyrm = w.getKey();
            if (wyrm.level() != level) continue;
            if (!wyrm.isAlive()) {
                it.remove();
                continue;
            }
            LivingEntity foe = Act2Verbs.nearest(wyrm, w.getValue(), WYRMLING_REACH);
            if (foe == null) continue;
            wyrm.setTarget(foe);
            Vec3 a = wyrm.position(), b = foe.getBoundingBox().getCenter();
            for (int k = 1; k <= 6; k++) {
                Vec3 at = a.lerp(b, k / 6.0);
                level.sendParticles(ParticleTypes.DRAGON_BREATH, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.01);
            }
            foe.hurt(level.damageSources().indirectMagic(wyrm, w.getValue()), WYRMLING_BREATH);
        }
    }
}
