package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.shop.ShopValues;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Party rites use the original grave. Its inventory and ordinary retrieval stay with the grave provider. */
public final class Undertaking {
    private Undertaking() {}
    private static final String RITES="exile_rites", CURRENT="exile_latest_grave", REST="exile_table_rest";
    public interface Grave {
        UUID buriedCharacter();
        UUID deathId();
        CompoundTag memory();
        List<ItemStack> goods();
        void carve(String line);
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(Undertaking::respawn);
        add("undertaking.lay_out","an empty hand and a party member’s grave","Close their eyes and reserve their belongings for their return.",
                c -> c.h.isEmpty() && friend(c)!=null && !rite(c,"guard"), c -> markGrave(c,"guard"));
        add("undertaking.headstone","named paper and a party member’s grave","Carve the paper’s name on the grave.",
                c -> c.h.has(DataComponents.CUSTOM_NAME) && c.h.is(net.minecraft.world.item.Items.PAPER)
                        && friend(c)!=null, c -> {
                    String line=c.h.getHoverName().getString().strip();
                    if (line.isEmpty() || line.length()>80) return false;
                    friend(c).carve(line);
                    return markGrave(c,"carved");
                });
        add("undertaking.ghost_whisper","a party member’s grave","Listen for the cause of death and the last direction of the attacker.",
                c -> friend(c)!=null && friend(c).memory().contains("cause"), c -> whisper(c,friend(c)));
        add("undertaking.rest_in_peace","a party member’s grave before they respawn","Tend the grave to preserve the full time left on their meal effects.",
                c -> canTend(c)!=null, Undertaking::tend);
        add("undertaking.wake","a drink and another guest at home","Share a toast at home after a party member dies.",
                c -> c.h.getUseAnimation()==UseAnim.DRINK && c.data.contains("wakeFor") && Houses.homeHere(c.p)
                        && guests(c).size()>1, Undertaking::toast);
    }

    /** Called when the grave provider snapshots the player. No item copies are saved here. */
    public static void remember(ServerPlayer p,UUID death,List<ItemStack> contents,CompoundTag memory,net.minecraft.world.damagesource.DamageSource source) {
        if (death==null || !p.isDeadOrDying()) return;
        long worth=0;
        for (var stack:contents) worth+=ShopValues.appraise(p,stack);
        memory.putLong("graveWorth",worth);
        var data=state(p);
        data.putUUID(CURRENT,death);
        data.remove(REST);
        if (source!=null) {
            var attacker=source.getEntity();
            memory.putString("cause",attacker==null ? source.getMsgId() : attacker.getDisplayName().getString());
            if (attacker!=null) {
                memory.putUUID("killer",attacker.getUUID());
                var motion=attacker.getDeltaMovement();
                if (motion.horizontalDistanceSqr()>.0001) memory.putString("bearing",heading(motion.x,motion.z));
                else if (attacker.distanceToSqr(p)>.01)
                    memory.putString("bearing",heading(attacker.getX()-p.getX(),attacker.getZ()-p.getZ()));
            }
        }
        var meal=new CompoundTag();
        long now=p.level().getGameTime();
        p.getData(ExileFood.STATE).activeTableEffects(now).forEach((id,until) -> meal.putLong(id,until-now));
        data.put("lastMeal",meal);
        for (var member:p.server.getPlayerList().getPlayers())
            if (member!=p && Fellows.sameParty(p,member)) state(member).putUUID("wakeFor",Characters.id(p));
    }

    private static String heading(double x,double z) {
        return net.minecraft.core.Direction.getNearest(x,0,z).getName();
    }

    private static boolean whisper(PerkAction c, Grave grave) {
        var memory=grave.memory();
        String dir=memory.getString("bearing");
        if (memory.hasUUID("killer")) {
            var entity=c.l.getEntity(memory.getUUID("killer"));
            if (entity!=null && !entity.isRemoved() && !entity.blockPosition().equals(c.b))
                dir=heading(entity.getX()-c.b.getX()-.5,entity.getZ()-c.b.getZ()-.5);
        }
        return c.say(memory.getString("cause")+(dir.isBlank() ? "" : " · "+dir));
    }

    private static List<ServerPlayer> guests(PerkAction c) {
        return c.l.getEntitiesOfClass(ServerPlayer.class,c.p.getBoundingBox().inflate(12),
                p -> p.isAlive() && !p.isSpectator() && Houses.inHome(c.p,p.blockPosition()));
    }

    private static boolean toast(PerkAction c) {
        var crowd=guests(c);
        if (crowd.size()<2 || !c.data.hasUUID("wakeFor")) return false;
        UUID lost=c.data.getUUID("wakeFor");
        if (Fellows.party(c.p).flatMap(party -> party.member(lost)).isEmpty()) return false;
        c.data.remove("wakeFor");
        c.p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,c.h.finishUsingItem(c.l,c.p));
        for (var guest:crowd) guest.addEffect(new MobEffectInstance(MobEffects.REGENERATION,200,0));
        return true;
    }

    private static Grave friend(PerkAction c) {
        if (!c.edit() || !(c.l.getBlockEntity(c.b) instanceof Grave g)) return null;
        UUID owner=g.buriedCharacter();
        return owner!=null && !Characters.is(c.p,owner) && Fellows.party(c.p).flatMap(t -> t.member(owner)).isPresent() ? g : null;
    }

    private static ServerPlayer canTend(PerkAction c) {
        var grave=friend(c);
        if (grave!=null) for (var p:c.p.server.getPlayerList().getPlayers()) {
            if (p.isDeadOrDying() && Characters.is(p,grave.buriedCharacter()) && state(p).hasUUID(CURRENT)
                    && state(p).getUUID(CURRENT).equals(grave.deathId()) && !state(p).getBoolean(REST)) return p;
        }
        return null;
    }

    private static boolean tend(PerkAction c) {
        var dead=canTend(c);
        if (dead==null || !markGrave(c,"tended")) return false;
        state(dead).putBoolean(REST,true);
        return true;
    }

    private static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.isEndConquered() || !(e.getEntity() instanceof ServerPlayer p)) return;
        var data=state(p);
        if (!data.hasUUID(CURRENT)) return;
        if (data.getBoolean(REST)) {
            var meal=data.getCompound("lastMeal");
            for (String id:meal.getAllKeys()) p.getData(ExileFood.STATE).addTableEffect(
                    new Cuisine.TableEffect(id,p.level().getGameTime()+meal.getLong(id)));
        }
        data.remove(CURRENT);
        data.remove("lastMeal");
        data.remove(REST);
    }

    private static boolean rite(PerkAction c,String key) {
        var be=c.l.getBlockEntity(c.b);
        return be!=null && be.getPersistentData().getCompound(RITES).getBoolean(key);
    }

    private static boolean markGrave(PerkAction c,String key) {
        var be=c.l.getBlockEntity(c.b);
        if (be==null || friend(c)==null) return false;
        var tag=be.getPersistentData().getCompound(RITES);
        tag.putBoolean(key,true);
        if ("guard".equals(key)) ((Grave)be).memory().putBoolean("laidOut",true);
        be.getPersistentData().put(RITES,tag);
        be.setChanged();
        c.l.sendBlockUpdated(c.b,c.s,c.s,3);
        Cue.done(c.l,c.b);
        return true;
    }

    public static boolean reserved(BlockEntity be,net.minecraft.world.entity.player.Player player) {
        return be instanceof Grave grave && be.getPersistentData().getCompound(RITES).getBoolean("guard")
                && grave.buriedCharacter()!=null && !Characters.is(player,grave.buriedCharacter());
    }

    static boolean appraise(PerkAction c) {
        if (!(c.l.getBlockEntity(c.b) instanceof Grave grave)) return false;
        if (grave.memory().contains("graveWorth")) return c.say(grave.memory().getLong("graveWorth")+" garnet beads");
        long value=0;
        for (var stack:grave.goods()) value+=ShopValues.appraise(c.p,stack);
        return c.say(value+" garnet beads");
    }
}
