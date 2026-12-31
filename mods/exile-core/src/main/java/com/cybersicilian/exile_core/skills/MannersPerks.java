package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.house.HouseData;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.item.UseAnim;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Manners, good and bad (#2421):
 * <ul>
 *   <li><b>Carousing's Belch</b>: finishing a drink clears your nausea, and the chickens within 6 blocks run.</li>
 *   <li><b>Hats' Doff</b>: take your hat off with a boss within 16 blocks and it stops to look, three seconds (once a
 *       minute).</li>
 *   <li><b>Hosting's Doorbell</b>: when another player walks into your home, a bell rings for you even across dimensions.</li>
 *   <li>Construction's Creaky Boards follows the placed planks in {@link BuiltWork}.</li>
 * </ul>
 */
public final class MannersPerks {
    public static final String BELCH = "carousing.belch", DOFF = "hats.doff", DOORBELL = "hosting.doorbell",
            CREAKY = "construction.creaky_boards";
    static final double CHICKENS = 6, BOSS_RANGE = 16;
    static final int LOOK = 60, DOFF_EVERY = 1200;

    /** Compare room membership at the visitor. The person listening can be anywhere. */
    private record Rooms(UUID visitor, Set<UUID> homes) {}
    private static final Map<ServerPlayer,Rooms> INSIDE = new java.util.WeakHashMap<>();
    private MannersPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MannersPerks::onDrink);
        NeoForge.EVENT_BUS.addListener(MannersPerks::onEquip);
        ServerPerkTicks.add(MannersPerks::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) INSIDE.remove(p);
        });
    }

    /** Belch. */
    private static void onDrink(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getItem().getUseAnimation() != UseAnim.DRINK || !NicheActs.real(p)
                || !ExileSkills.has(p, BELCH)) return;
        p.removeEffect(MobEffects.CONFUSION);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1.0F, 0.7F);
        for (Chicken c : p.level().getEntitiesOfClass(Chicken.class, p.getBoundingBox().inflate(CHICKENS))) {
            var away = DefaultRandomPos.getPosAway(c, 10, 4, p.position());
            if (away != null) c.getNavigation().moveTo(away.x, away.y, away.z, 1.6);
        }
    }

    /** Doff: the hat comes off. */
    private static void onEquip(LivingEquipmentChangeEvent e) {
        if (e.getSlot() != EquipmentSlot.HEAD || e.getFrom().isEmpty() || !e.getTo().isEmpty()
                || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, DOFF)) return;
        var bosses = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(BOSS_RANGE),
                m -> m.isAlive() && m.getType().is(Tags.EntityTypes.BOSSES) && m.distanceToSqr(p) <= BOSS_RANGE * BOSS_RANGE && m.hasLineOfSight(p));
        if (bosses.isEmpty() || !OddJobsWaveFourPerks.isHat(e.getFrom()) || !PerkAction.ready(p, "doff", DOFF_EVERY)) return;
        for (Mob boss : bosses) {
            boss.getNavigation().stop();
            boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, LOOK, 9), p);
            boss.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, LOOK, 9), p);
            boss.getLookControl().setLookAt(p, 30F, 30F);
        }
    }

    static void doorbell(ServerPlayer other) {
        var visitor = Characters.id(other);
        var prior = INSIDE.remove(other);
        if (other.isSpectator() || !other.isAlive()) return;
        var level = other.serverLevel();
        var at = other.blockPosition();
        var dim = level.dimension().location().toString();
        var now = HouseData.get(other.server).ownersInRooms(dim,at);
        if (now.isEmpty()) return;
        for (var id : now) {
            if (id.equals(visitor) || prior != null && visitor.equals(prior.visitor) && prior.homes.contains(id)) continue;
            var host = Characters.awake(other.server,id);
            ring(host,other);
        }
        INSIDE.put(other,new Rooms(visitor,Set.copyOf(now)));
    }

    static void ring(ServerPlayer host,net.minecraft.world.entity.Entity guest) {
        if (host==null || !ExileSkills.has(host,DOORBELL)) return;
        host.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.PLAYERS,.8F,1.2F);
        host.displayClientMessage(net.minecraft.network.chat.Component.literal("Doorbell · ").append(guest.getDisplayName()),true);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 4 == 0 && NicheActs.real(p)) doorbell(p);
    }
}
