package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.cybersicilian.exile_core.compat.client.FlightVisuals;
import com.hollingsworth.arsnouveau.api.event.*;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import java.util.*;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only an actual player cast from the matching held book may take over an Ars projectile. */
final class FlightCast {
    private FlightCast() {}
    private static final Map<SpellContext,Launch> pending=new IdentityHashMap<>();
    private static final Map<EntityProjectileSpell,Flight> finishes=new WeakHashMap<>();
    private static final List<FlightWorld> live=new ArrayList<>();
    private static final class Launch {
        final ServerPlayer owner;
        final Flight flight;
        final SpellCastEvent event;
        final V3 aim;
        final float reach;
        int lanes;
        EntityProjectileSpell first;
        boolean charged;
        Launch(ServerPlayer owner,Flight flight,SpellCastEvent event) {
            this.owner=owner; this.flight=flight; this.event=event;
            var card=DeckRuntime.active(owner);
            aim=FlightWorld.point(card==null?owner.getLookAngle():card.origin().dir());
            reach=DeckRuntime.reach();
        }
    }

    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("2").playToClient(
                FlightFrame.TYPE,FlightFrame.CODEC,(m,ctx) -> ctx.enqueueWork(() -> FlightVisuals.receive(m))));
        if (FMLEnvironment.dist.isClient()) FlightVisuals.install();
        var events=NeoForge.EVENT_BUS;
        events.addListener(EventPriority.HIGH,FlightCast::cast);
        events.addListener(EventPriority.LOWEST,(SpellCostCalcEvent.Pre e) -> cost(e,false));
        events.addListener(EventPriority.LOWEST,(SpellCostCalcEvent.Post e) -> cost(e,true));
        // After ForgeImpact has had a chance to recognize the book's bound first hit.
        events.addListener(EventPriority.LOWEST,FlightCast::join);
        events.addListener(EventPriority.LOWEST,FlightCast::impact);
        events.addListener(FlightCast::decorate);
        events.addListener(FlightCast::step);
        events.addListener((ServerStoppedEvent e) -> { pending.clear(); live.clear(); finishes.clear(); });
        FlightWorld.init();
    }

    static Flight match(SpellContext context) {
        if (context==null || !(context.getCaster() instanceof PlayerCaster)
                || !(context.getUnwrappedCaster() instanceof ServerPlayer p) || p.isSpectator()
                || !(context.getSpell().getCastMethod() instanceof MethodProjectile)) return Flight.DEFAULT;
        var stack=BoundSpell.tool(p,context);
        var caster=FlightPages.open(stack).orElse(null);
        if (caster==null || !BoundSpell.matches(p,caster.getSpell(),context)) return Flight.DEFAULT;
        return Spellforge.saved(stack,caster.getCurrentSlot(),caster.getSpell());
    }
    private static void cost(SpellCostCalcEvent event,boolean debit) {
        if (event.context==null || !(event.context.getUnwrappedCaster() instanceof ServerPlayer)) return;
        var launch=pending.get(event.context);
        Flight flight=launch==null ? match(event.context) : launch.flight;
        if (!flight.mechanical()) return;
        int fee=flight.fee(event.context.getSpell().getCost()-ArsCards.free());
        event.currentCost=Math.clamp((long)event.currentCost+fee,fee,Integer.MAX_VALUE);
        if (debit && launch!=null && launch.first!=null) launch.charged=true;
    }
    private static void cast(SpellCastEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Flight flight=match(e.context);
        if (flight.equals(Flight.DEFAULT)) return;
        var book=BoundSpell.tool(p,e.context);
        var caster=FlightPages.open(book).orElse(null);
        if (caster==null || flight.mechanical() && (!ArsLens.launching(p, e.context) && !Spellforge.allowed(p,book,caster.getSpell(),true)
                || !CircleGate.mayCast(p,Spellforge.carrier(caster.getSpell(),flight).circle()))) {
            e.setCanceled(true);
            return;
        }
        pending.put(e.context,new Launch(p,flight,e));
    }

    private static void join(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel)
                || !(e.getEntity() instanceof EntityProjectileSpell bolt) || bolt.resolver()==null) return;
        var launch=pending.get(bolt.resolver().spellContext);
        if (launch==null || launch.event.isCanceled() || launch.owner!=bolt.getOwner()) return;
        // A cosmetic-only page always keeps the original Ars entity, motion, resolution and cost.
        if (!launch.flight.mechanical()) { finishes.put(bolt,launch.flight); return; }
        if (launch.first==null) {
            launch.first=bolt;
            ForgeImpact.track(bolt,launch.owner);
        }
        launch.lanes++;
        e.setCanceled(true);
    }

    private static void step(ServerTickEvent.Post e) {
        var ready=List.copyOf(pending.values());
        pending.clear();
        for (var l:ready) {
            if (l.charged && !l.event.isCanceled() && l.first!=null && l.owner.serverLevel()==l.first.level())
                live.add(new FlightWorld(l.owner,l.first,l.flight,l.lanes,l.aim,l.reach));
        }
        live.removeIf(world -> !world.tick());
    }
    private static void decorate(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof EntityProjectileSpell bolt) || !(bolt.level() instanceof ServerLevel level)) return;
        Flight f=finishes.get(bolt);
        if (f==null || bolt.isRemoved()) return;
        FlightFrame.show(level,f,bolt.tickCount,List.of(new FlightPath.Trace(0,new V3(bolt.xo,bolt.yo,bolt.zo),
                FlightWorld.point(bolt.position()),FlightPath.Mark.TRAVEL)));
    }
    private static void impact(SpellProjectileHitEvent e) {
        var bolt=e.getProjectile();
        if (!(bolt.level() instanceof ServerLevel level)) return;
        var f=finishes.get(bolt);
        if (f==null || e.getHitResult()==null) return;
        var at=FlightWorld.point(e.getHitResult().getLocation());
        FlightFrame.show(level,f,bolt.tickCount,List.of(new FlightPath.Trace(0,at,at,FlightPath.Mark.STRIKE)));
    }
}
