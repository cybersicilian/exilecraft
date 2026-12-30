package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/** Measure charge before vanilla resets it, move the original stack only after a direct damaging blow. */
final class Haymaker {
    private Haymaker() {}
    private record Blow(long tick, UUID character, UUID target, ItemStack tool, EquipmentSlot slot, ItemStack item) {}
    private static final Map<ServerPlayer, Blow> SWINGS = new WeakHashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Haymaker::swing);
        NeoForge.EVENT_BUS.addListener(Haymaker::landed);
        ServerPerkTicks.add(e -> SWINGS.remove((ServerPlayer)e.getEntity()));
    }

    static boolean foe(ServerPlayer p, LivingEntity hit) {
        if (hit == p || !hit.isAlive() || hit.level() != p.level() || p.isAlliedTo(hit)
                || SentinelPerks.ally(p,hit) || Servants.servantOf(hit,p)) return false;
        if (hit instanceof Mob m) return MishapPerks.hostile(p,m);
        return hit instanceof ServerPlayer q && NicheActs.real(q) && !q.isSpectator() && !q.isCreative()
                && p.server.isPvpAllowed() && p.canHarmPlayer(q) && !Fellows.housemate(p,Characters.id(q));
    }

    private static void swing(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        SWINGS.remove(p);
        if (!e.isCanceled() && e.getTarget() instanceof LivingEntity hit)
            prepare(p,hit,p.getAttackStrengthScale(0.5F));
    }

    static boolean prepare(ServerPlayer p, LivingEntity hit, float charge) {
        ItemStack tool = p.getMainHandItem();
        if (charge < GritPerks.CHARGED || !tool.is(Tags.Items.TOOLS) || !NicheActs.real(p)
                || p.isSpectator() || !p.isAlive() || !ExileSkills.has(p,GritPerks.HAYMAKER) || !foe(p,hit))
            return false;
        EquipmentSlot slot = hit.getMainHandItem().isEmpty() ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
        ItemStack item = hit.getItemBySlot(slot);
        if (item.isEmpty()) return false;
        SWINGS.put(p,new Blow(p.level().getGameTime(),Characters.id(p),hit.getUUID(),tool,slot,item));
        return true;
    }

    private static void landed(LivingDamageEvent.Post e) {
        var source = e.getSource();
        if (!(source.getEntity() instanceof ServerPlayer p) || source.getDirectEntity() != p
                || !source.is(DamageTypes.PLAYER_ATTACK)) return;
        LivingEntity hit = e.getEntity();
        Blow blow = SWINGS.get(p);
        if (blow == null || !blow.target().equals(hit.getUUID())) return;
        SWINGS.remove(p);
        if (e.getNewDamage() <= 0 || blow.tick() != p.level().getGameTime() || !Characters.is(p,blow.character())
                || !p.isAlive() || p.isSpectator() || p.getMainHandItem() != blow.tool()
                || !blow.tool().is(Tags.Items.TOOLS) || !ExileSkills.has(p,GritPerks.HAYMAKER)
                || !foe(p,hit) || hit.getItemBySlot(blow.slot()) != blow.item()) return;
        if (dislodge(hit,blow.slot()))
            hit.level().playSound(null,hit.blockPosition(),SoundEvents.ITEM_BREAK,SoundSource.PLAYERS,0.7F,1.4F);
    }

    private static boolean dislodge(LivingEntity hit, EquipmentSlot slot) {
        ItemStack item = hit.getItemBySlot(slot);
        if (item.isEmpty() || hit instanceof ServerPlayer victim && !item.onDroppedByPlayer(victim)) return false;
        var loose = new ItemEntity(hit.level(),hit.getX(),hit.getY() + 0.5,hit.getZ(),item.copy());
        loose.setDefaultPickUpDelay();
        if (hit.getUseItem() == item) hit.stopUsingItem();
        hit.setItemSlot(slot,ItemStack.EMPTY);
        if (hit.level().addFreshEntity(loose)) return true;
        hit.setItemSlot(slot,item);
        return false;
    }
}
