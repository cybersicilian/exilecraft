package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile_core.skills.SpellContact;
import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.api.util.DamageUtil;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

final class GlyphContact implements SpellContact.School {
    static void init() {
        SpellContact.register(new GlyphContact());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,(SpellCastEvent e) -> {
            if (!e.isCanceled() && !(e.spell.getCastMethod() instanceof MethodSelf))
                SpellContact.casting(e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,(SpellDamageEvent.Pre e) -> {
            if (!(e.target instanceof ServerPlayer p) || e.context==null || e.damage<=0) return;
            if (SpellContact.sheltered(p)) { e.damage=0; return; }
            var spell=e.context.getSpell();
            String title=spell.name();
            SpellContact.named(p,e.damageSource,Component.literal(title==null || title.isBlank()?spell.getDisplayString():title));
        });
    }

    public boolean hit(DamageSource source) { return source instanceof DamageUtil.SpellDamageSource; }
    public boolean projectile(Projectile shot) { return shot instanceof EntityProjectileSpell bolt && bolt.resolver()!=null; }
    public boolean applying(Class<?> frame) { return AbstractEffect.class.isAssignableFrom(frame); }
    public void turn(Projectile shot,ServerPlayer p,LivingEntity caster) {
        var bolt=(EntityProjectileSpell)shot;
        var resolver=bolt.resolver();
        var context=resolver.spellContext.clone();
        context.setCaster(p);
        context.withWrappedCaster(new PlayerCaster(p));
        bolt.setResolver(resolver.getNewResolver(context));
    }
}
