package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Performance's songs (#2421): each goat horn's call carries one song, for whoever has its perk. Allies are yourself and
 * those {@link SentinelPerks#ally} names (party members, your own pets) within 16 blocks; foes are hostiles within 16.
 * <ul>
 *   <li><b>Warning Note</b> (Seek): every hostile within 32 blocks glows for five seconds, for everyone.</li>
 *   <li><b>Charge Call</b> (Call): allies sprint without spending stamina for six seconds.</li>
 *   <li><b>Stand Fast</b> (Ponder): allies can't be knocked back for six seconds.</li>
 *   <li><b>Dirge</b> (Yearn): foes are slowed for six seconds.</li>
 *   <li><b>Dawn Horn</b> (Sing): once a fight, every ally's stamina fills.</li>
 *   <li><b>Lullaby</b> (Dream): animals, and hostiles not after anyone, fall asleep where they stand for ten seconds.</li>
 *   <li><b>Work Song</b> (Admire or Feel): allies mine and fell faster for thirty seconds.</li>
 * </ul>
 * <b>Anthem</b>: with a boss within 64 blocks, Charge Call, Stand Fast and Dirge hold five minutes, the length of a
 * boss fight. A horn on its cooldown plays nothing. Bosses ignore every song.
 */
public final class HornPerks {
    public static final String WARNING = "performance.warning_note", CHARGE = "performance.charge_call", STAND_FAST = "performance.stand_fast",
            DIRGE = "performance.dirge", DAWN = "performance.dawn_horn", LULLABY = "performance.lullaby", WORK = "performance.work_song",
            ANTHEM = "performance.anthem";
    static final double EARSHOT = 16, WARN_REACH = 32, BOSS_NEAR = 64;
    static final int SHORT = 100, SONG = 120, ANTHEM_TICKS = 6000, SLEEP = 200, WORK_TICKS = 600, DAWN_EVERY = 1200;
    /** Charge Call and Stand Fast: game time each lasts until, on the ally. */
    public static final String FREE_SPRINT = "exile_free_sprint_until", STEADY = "exile_stand_fast_until";

    private HornPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HornPerks::onHorn);
        NeoForge.EVENT_BUS.addListener(HornPerks::onKnockback);
    }

    /** Whether Charge Call lets this player sprint for free right now (Stamina asks). */
    public static boolean freeSprint(ServerPlayer p) {
        var d = p.getPersistentData();
        return d.contains(FREE_SPRINT) && p.level().getGameTime() < d.getLong(FREE_SPRINT);
    }

    /** Which call a horn plays: its instrument's id path ("seek_goat_horn"), or "". */
    private static String call(ItemStack horn) {
        var instrument = horn.get(DataComponents.INSTRUMENT);
        return instrument == null ? "" : instrument.unwrapKey().map(k -> k.location().getPath()).orElse("");
    }

    private static List<ServerPlayer> allies(ServerPlayer p) {
        List<ServerPlayer> out = new ArrayList<>();
        out.add(p);
        out.addAll(p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(EARSHOT), o -> SentinelPerks.ally(p, o)));
        return out;
    }

    static List<Mob> foes(ServerPlayer p, double reach) {
        return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(reach),
                m -> m instanceof Enemy && m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES));
    }

    private static void onHorn(PlayerInteractEvent.RightClickItem e) {
        ItemStack held = e.getItemStack();
        if (!(e.getEntity() instanceof ServerPlayer p) || !(held.getItem() instanceof InstrumentItem)
                || p.getCooldowns().isOnCooldown(held.getItem()) || !NicheActs.real(p)) return;
        String call = call(held);
        long now = p.level().getGameTime();
        int song = ExileSkills.has(p, ANTHEM) && !p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(BOSS_NEAR),
                b -> b.isAlive() && b.getType().is(Tags.EntityTypes.BOSSES)).isEmpty() ? ANTHEM_TICKS : SONG;
        if (call.startsWith("seek") && ExileSkills.has(p, WARNING)) {
            for (Mob m : foes(p, WARN_REACH)) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, SHORT, 0, false, false));
        } else if (call.startsWith("call") && ExileSkills.has(p, CHARGE)) {
            for (ServerPlayer a : allies(p)) a.getPersistentData().putLong(FREE_SPRINT, now + song);
        } else if (call.startsWith("ponder") && ExileSkills.has(p, STAND_FAST)) {
            for (ServerPlayer a : allies(p)) a.getPersistentData().putLong(STEADY, now + song);
        } else if (call.startsWith("yearn") && ExileSkills.has(p, DIRGE)) {
            for (Mob m : foes(p, EARSHOT)) m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, song, 1), p);
        } else if (call.startsWith("sing") && ExileSkills.has(p, DAWN) && NicheActs.rationed(p, "dawn_horn", DAWN_EVERY)) {
            for (ServerPlayer a : allies(p)) Stamina.refill(a);
        } else if (call.startsWith("dream") && ExileSkills.has(p, LULLABY)) {
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(EARSHOT),
                    m -> m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES) && (m instanceof Animal || m instanceof Enemy && m.getTarget() == null))) {
                m.getNavigation().stop();
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLEEP, 9, false, false), p);
                m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, SLEEP, 9, false, false), p);
            }
        } else if ((call.startsWith("admire") || call.startsWith("feel")) && ExileSkills.has(p, WORK)) {
            for (ServerPlayer a : allies(p)) a.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, WORK_TICKS, 0), p);
        }
    }

    /** Refresh ongoing song effects without replaying one-shot calls, XP or the instrument. */
    static void sustain(ServerPlayer p,String voice,List<ServerPlayer> choir) {
        String call=voice.replace(' ','_');
        long end=p.level().getGameTime()+30;
        if(call.startsWith("yearn") && ExileSkills.has(p,DIRGE)) {
            for(var m:foes(p,EARSHOT))m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,30,1),p);
            return;
        }
        boolean charge=call.startsWith("call") && ExileSkills.has(p,CHARGE);
        boolean guard=call.startsWith("ponder") && ExileSkills.has(p,STAND_FAST);
        boolean work=(call.startsWith("admire") || call.startsWith("feel")) && ExileSkills.has(p,WORK);
        if(!charge && !guard && !work)return;
        for(var a:choir==null?allies(p):choir){
            if(work)a.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED,30,0),p);
            else {
                String key=charge?FREE_SPRINT:STEADY;
                var d=a.getPersistentData();
                d.putLong(key,Math.max(d.getLong(key),end));
            }
        }
    }

    /** Stand Fast. */
    private static void onKnockback(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getPersistentData().contains(STEADY)
                && p.level().getGameTime() < p.getPersistentData().getLong(STEADY)) {
            e.setCanceled(true);
        }
    }
}
