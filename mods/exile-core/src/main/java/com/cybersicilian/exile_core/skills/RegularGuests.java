package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.FoodStacks;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** A resident who has actually eaten on three different days will answer one nearby attack. */
final class RegularGuests {
    private static final String BOOK = "regularGuests";
    private record Defence(UUID host, UUID attacker, long until) {}
    private static final Map<Mob,Defence> HELP = new WeakHashMap<>();
    private RegularGuests() {}

    static void register() {
        add("hosting.regulars", "a fresh dish and an adult guest at a home table",
                "Serve the same guest on three days. They will help against one monster nearby.",
                RegularGuests::canFeed,RegularGuests::feed);
        NeoForge.EVENT_BUS.addListener(RegularGuests::attacked);
    }

    static boolean allowedMeal(ListTag book, UUID id, long today) {
        int i = Hosting.index(book,id);
        if (i < 0) return book.size() < 32;
        var row = book.getCompound(i);
        return row.getLong("day") < today && row.getInt("meals") < 3;
    }

    static int record(ListTag book, UUID id, long today) {
        if (!allowedMeal(book,id,today)) return 0;
        int i = Hosting.index(book,id);
        var row = i < 0 ? new CompoundTag() : book.getCompound(i);
        row.putUUID("id",id);
        row.putLong("day",today);
        row.putInt("meals",row.getInt("meals")+1);
        if (i < 0) book.add(row);
        return row.getInt("meals");
    }

    private static boolean canFeed(PerkAction c) {
        var dish = FoodStacks.food(c.h);
        return dish != null && dish.tier().isDish() && HomeMeals.clean(c.p,c.h) && Hosting.guest(c.p,c.mob)
                && allowedMeal(c.data.getList(BOOK,Tag.TAG_COMPOUND),c.mob.getUUID(),WorldCalendar.today(c.p.server))
                && HomeMeals.nearby(c.p,c.mob);
    }

    private static boolean feed(PerkAction c) {
        var book = c.data.getList(BOOK,Tag.TAG_COMPOUND);
        int meals = record(book,c.mob.getUUID(),WorldCalendar.today(c.p.server));
        if (meals == 0) return false;
        c.data.put(BOOK,book);
        var portion = c.h.copyWithCount(1);
        var food = portion.get(net.minecraft.core.component.DataComponents.FOOD);
        c.h.shrink(1);
        if (food != null) food.usingConvertsTo().ifPresent(s -> give(c.p,s.copy()));
        c.mob.heal(3);
        sound(c.mob,SoundEvents.GENERIC_EAT,1);
        Cue.show(c.p,c.mob.blockPosition(),portion);
        return c.say(label(c.mob)+" · "+meals+"/3");
    }

    private static void attacked(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0 || !p.isAlive()
                || !(e.getSource().getEntity() instanceof Monster enemy) || !enemy.isAlive() || enemy.level()!=p.level()
                || enemy.getType().is(Tags.EntityTypes.BOSSES) || enemy.isAlliedTo(p) || enemy.distanceToSqr(p)>144
                || !has(p,OddJobsWaveSevenPerks.REGULARS)) return;
        var book = state(p).getList(BOOK,Tag.TAG_COMPOUND);
        for (int i=0; i<book.size(); i++) {
            var row = book.getCompound(i);
            if (row.getInt("meals") != 3 || !row.hasUUID("id")
                    || !(p.serverLevel().getEntity(row.getUUID("id")) instanceof Mob m) || !Hosting.guest(p,m)
                    || m.distanceToSqr(p)>144 || m.distanceToSqr(enemy)>144 || m.isAlliedTo(enemy)
                    || !m.canAttack(enemy) || !m.hasLineOfSight(enemy)) continue;
            var path = m.getNavigation().createPath(enemy,1);
            if (path == null || !path.canReach()) continue;
            m.setTarget(enemy);
            if (m.getTarget()!=enemy) continue;
            HELP.put(m,new Defence(Characters.id(p),enemy.getUUID(),p.level().getGameTime()+400));
            state(m).remove("seated");
            state(m).remove("visiting");
            if (m.getPose()==Pose.SITTING) m.setPose(Pose.STANDING);
            m.getNavigation().moveTo(path,0.8);
            row.putInt("meals",0);
            Cue.done(p.serverLevel(),m.blockPosition());
            Hosting.award(p,"regulars");
            return;
        }
    }

    static boolean defending(Mob m) {
        var defence = HELP.get(m);
        if (defence == null || !(m.level() instanceof ServerLevel level) || level.getGameTime() >= defence.until
                || !m.isAlive() || m.getTarget()==null || !m.getTarget().isAlive() || !defence.attacker.equals(m.getTarget().getUUID())) return false;
        var p = Characters.awake(level.getServer(),defence.host);
        return p != null && p.isAlive() && p.level()==level && p.distanceToSqr(m)<=24*24;
    }

    static void check(Mob m) {
        var defence = HELP.get(m);
        if (defence == null || defending(m)) return;
        HELP.remove(m);
        if (m.getTarget()!=null && defence.attacker.equals(m.getTarget().getUUID())) {
            m.setTarget(null);
            m.getNavigation().stop();
        }
    }
}
