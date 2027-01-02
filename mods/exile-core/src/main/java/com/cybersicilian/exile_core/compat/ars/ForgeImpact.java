package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.Weave;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellProjectileHitEvent;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.hollingsworth.arsnouveau.common.items.SpellBook;
import java.util.*;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.LoadedCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-only, one first impact per projectile and one short echo chain per caster. */
final class ForgeImpact {
    private record Shot(ItemStack book, Weave weave, int stamp, int price, LoadedCard link, ArsPractice.Trial study, boolean prepaid) {
        boolean held(ServerPlayer p) {
            return prepaid || (link==null?book==p.getMainHandItem():link.seated(p,book));
        }
    }
    private record Echo(Shot shot, HitResult hit, ServerLevel level, int row, int left, int iteration, long due) {}
    private static final Map<EntityProjectileSpell, Shot> shots = new WeakHashMap<>();
    private static final Map<UUID, Echo> pending = new HashMap<>();
    private static final List<Echo> paid = new ArrayList<>();
    private static final ThreadLocal<Map<SpellContext, Integer>> fees = ThreadLocal.withInitial(IdentityHashMap::new);

    static void init() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, ForgeImpact::launch);
        bus.addListener(EventPriority.LOWEST, ForgeImpact::impact);
        bus.addListener(ForgeImpact::tick);
        bus.addListener(ForgeImpact::tickLenses);
        bus.addListener((SpellCostCalcEvent.Pre e) -> charge(e));
        bus.addListener((SpellCostCalcEvent.Post e) -> charge(e));
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) pending.remove(p.getUUID());
        });
        bus.addListener((ServerStoppedEvent e) -> { pending.clear(); shots.clear(); paid.clear(); });
    }

    private static void charge(SpellCostCalcEvent event) {
        Integer extra = fees.get().get(event.context);
        if (extra != null) event.currentCost = Math.clamp((long) event.currentCost + extra, extra, Integer.MAX_VALUE);
    }

    private static void launch(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel) || event.loadedFromDisk()
                || !(event.getEntity() instanceof EntityProjectileSpell bolt)
                || !(bolt.getOwner() instanceof ServerPlayer p) || bolt.resolver() == null) return;
        track(bolt,p);
    }

    /** Paid mechanical flights intercept the carrier at join. Track it before another listener cancels that join. */
    static void track(EntityProjectileSpell bolt,ServerPlayer p) {
        if (shots.containsKey(bolt) || bolt.resolver()==null) return;
        var context=bolt.resolver().spellContext;
        if (context==null) return;
        var book=BoundSpell.tool(p,context);
        if (!(book.getItem() instanceof SpellBook)) return;
        var tag = Spellforge.data(book);
        var weave = Weave.decode(tag.getString("pattern")).orElse(null);
        var caster = SpellCasterRegistry.from(book);
        if (weave == null || caster == null || caster.getCurrentSlot() != weave.source()
                || !BoundSpell.matches(p,caster.getSpell(),context)
                || tag.getInt("stamp") != Spellforge.stamp(caster)
                || !ArsLens.launching(p, context) && !Spellforge.allowed(p, book, caster.getSpell(), true)) return;
        shots.put(bolt, new Shot(book, weave, tag.getInt("stamp"), tag.getInt("price"),DeckRuntime.active(p),ArsPractice.find(context),ArsLens.launching(p, context)));
    }

    private static void impact(SpellProjectileHitEvent event) {
        var bolt = event.getProjectile();
        if (!(bolt.getOwner() instanceof ServerPlayer p)) return;
        Shot shot = shots.remove(bolt);
        if (shot == null || !shot.held(p) || !shot.prepaid && pending.containsKey(p.getUUID())) return;
        var hit = event.getHitResult();
        if (hit == null || hit.getType() == HitResult.Type.MISS) return;
        var level = p.serverLevel();
        var pos = hit instanceof BlockHitResult b ? b.getBlockPos().above() : BlockPos.containing(hit.getLocation());
        var target = hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity l ? l : null;
        int wounds = (int)Math.ceil(3 * (1 - p.getHealth() / p.getMaxHealth()));
        var signs = new Weave.Signs(target instanceof Enemy, hit instanceof BlockHitResult, level.isRainingAt(pos),
                level.isNight(), target != null && target.isOnFire(), target != null && target.getHealth() < target.getMaxHealth(),
                target != null, level.canSeeSky(pos), Spellforge.data(shot.book).getInt("drops"), wounds,
                WorkshopWards.read(shot.weave, level, hit));
        int index = shot.weave.match(signs);
        if (index < 0) return;
        int count = shot.weave.strands().get(index).count(signs);
        if (count <= 0) return;
        var echo = new Echo(shot, hit, level, index, count, 1, level.getGameTime() + 1);
        if (shot.prepaid) paid.add(echo);
        else pending.put(p.getUUID(), echo);
    }

    // Sentries do not get player ticks. Each paid projectile owns its own pending effect.
    private static void tickLenses(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        for (var echo : List.copyOf(paid)) {
            long now = echo.level.getGameTime();
            if (now < echo.due) continue;
            paid.remove(echo);
            var caster = com.cybersicilian.exile_core.spellcraft.deck.Sentries.caster(echo.level);
            var book = SpellCasterRegistry.from(echo.shot.book);
            var strand = echo.shot.weave.strands().get(echo.row);
            var spell = book.getSpell(strand.seal());
            int cost = spell.getCost() + Spellforge.fee(book, echo.shot.weave, echo.row, echo.shot.price);
            int circle = ArsCards.circle(spell) + strand.limit() - 1;
            boolean fired = com.cybersicilian.exile_core.power.thaumic.LensSpell.paid(caster, cost, circle,
                    () -> play(caster, echo));
            if (fired && echo.left > 1)
                paid.add(new Echo(echo.shot, echo.hit, echo.level, echo.row, echo.left - 1, echo.iteration + 1, now + 12));
        }
    }

    private static void drops(ItemStack book, int delta) {
        CustomData.update(DataComponents.CUSTOM_DATA, book, tag -> {
            var data = tag.getCompound(Spellforge.KEY);
            data.putInt("drops", Math.clamp(data.getInt("drops") + delta, 0, 3));
        });
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var book = p.getMainHandItem();
        var level = p.serverLevel();
        long now = level.getGameTime();
        if (now % 40 == 0 && book.getItem() instanceof SpellBook && level.isRainingAt(p.blockPosition())) {
            var tag = Spellforge.data(book);
            if (tag.getInt("drops") < 3 && tag.getString("pattern").contains("R")) drops(book, 1);
        }
        var echo = pending.get(p.getUUID());
        if (echo == null) return;
        if (echo.level != level || !p.isAlive() || p.isSpectator() || !echo.shot.held(p)) {
            pending.remove(p.getUUID());
            return;
        }
        if (now < echo.due) return;
        pending.remove(p.getUUID());
        if (play(p, echo) && echo.left > 1)
            pending.put(p.getUUID(), new Echo(echo.shot, echo.hit, level, echo.row, echo.left - 1, echo.iteration + 1, now + 12));
    }

    private static boolean play(ServerPlayer p, Echo echo) {
        Shot shot = echo.shot;
        var book = shot.book;
        var tag = Spellforge.data(book);
        var caster = SpellCasterRegistry.from(book);
        if (caster == null || caster.getCurrentSlot() != shot.weave.source() || shot.stamp != Spellforge.stamp(caster)
                || tag.getInt("stamp") != shot.stamp
                || !shot.weave.encode().equals(tag.getString("pattern")) || tag.getInt("price") != shot.price) return false;
        HitResult hit = echo.hit;
        if (hit instanceof EntityHitResult e) {
            if (!e.getEntity().isAlive() || e.getEntity().level() != echo.level || e.getEntity().isRemoved()) return false;
            hit = new EntityHitResult(e.getEntity());
        }
        if (p.distanceToSqr(hit.getLocation()) > 96 * 96 || !echo.level.hasChunkAt(BlockPos.containing(hit.getLocation()))) return false;
        var strand = shot.weave.strands().get(echo.row);
        boolean rain = strand.vessel() == Weave.Vessel.RAIN;
        if (rain && tag.getInt("drops") < 1) return false;
        var spell = caster.getSpell(strand.seal());
        if ((!shot.prepaid && !Spellforge.allowed(p, book, spell, false)) ||
                !CircleGate.mayCast(p, ArsCards.circle(spell) + strand.limit() - 1)) return false;
        ArsSpellcraft.mirror(p);
        var context = new SpellContext(echo.level, spell, p, new PlayerCaster(p), book);
        ArsPractice.echo(shot.study,context,strand,echo.row,echo.iteration);
        fees.get().put(context, Spellforge.fee(caster, shot.weave, echo.row, shot.price));
        try {
            var resolver = new SpellResolver(context);
            if (!resolver.canCast(p) || resolver.postEvent().isCanceled()) return false;
            resolver.onResolveEffect(echo.level, hit);
            resolver.expendMana();
            if (rain) {
                if (shot.link==null) drops(book,-1);
                else if (!shot.link.update(p,b -> drops(b,-1))) return false;
            }
            var v = hit.getLocation();
            echo.level.sendParticles(ParticleTypes.ENCHANT, v.x, v.y + .25, v.z, 12, .3, .3, .3, .5);
            return true;
        } finally {
            fees.get().remove(context);
            ArsSpellcraft.mirror(p);
        }
    }
}
