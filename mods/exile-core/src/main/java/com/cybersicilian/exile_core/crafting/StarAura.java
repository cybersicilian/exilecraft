package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** One star sustains a primary, Renewal and a spawn rite. All costs and release checks belong to the circle. */
public final class StarAura {
    private static final String SOCKET = "cairn_star", PAID = "cairn_star_paid", RENEWAL = "cairn_renewal";

    private static final String LIGHT = "cairn_light", COMPANION = "cairn_companion";

    private StarAura() {}

    /** A spawn rite takes the central beam when alone, or a separate orbit beside the aura. */
    public record Display(StarMotion main, boolean companion, @javax.annotation.Nullable StarMotion orbit) {
        Display(StarMotion main,boolean companion) { this(main,companion,null); }
    }

    /** Only the server knows the datapack's required layers. Mirror its pulse, including paused rites. */
    private static void illuminate(FormedMachine m, Action primary, boolean main, boolean heal) {
        String key = main ? primary.key() : heal ? Action.STAR_RENEWAL.key() : "";
        if (key.equals(m.data().getString(LIGHT)) && (main && heal)==m.data().getBoolean(COMPANION)) return;
        m.data().putString(LIGHT,key);
        m.data().putBoolean(COMPANION,main && heal);
        m.changed();
    }

    /** A channel temporarily previews its own sign. Its time limit also covers unloaded or interrupted casts. */
    @javax.annotation.Nullable
    public static Display display(Level level, BlockPos altar) {
        var m = HeartbloodCircle.master(level,altar);
        return m==null ? null : display(m,HeartbloodCircle.casting(m,level.getGameTime()));
    }

    @javax.annotation.Nullable
    public static Display display(FormedMachine m, Action cast) {
        if (!charged(m)) return null;
        if (cast.star()) return new Display(cast.motion,false);
        if (cast.spawns()) return new Display(cast==Action.BATTLE ? StarMotion.BATTLE : StarMotion.PEACE,false);
        int n=CairnSpawns.paused(m) ? 0 : CairnSpawns.bound(m);
        StarMotion field=n>0 ? StarMotion.BATTLE : n<0 ? StarMotion.PEACE : null;
        var data = m.data();
        String key = data.getString(LIGHT);
        for (Action a : HeartbloodMessages.RITES)
            if (a.star() && a.key().equals(key))
                return new Display(a.motion,data.getBoolean(COMPANION),field);
        return new Display(field==null ? StarMotion.GOLD : field,false);
    }

    public static boolean active(Level level, BlockPos altar) {
        var m = HeartbloodCircle.master(level, altar);
        return m != null && charged(m);
    }

    public static boolean charged(FormedMachine m) {
        return m != null && m.data().contains(SOCKET);
    }

    public static java.util.stream.Stream<Holder<MobEffect>> effects() {
        return HeartbloodMessages.RITES.stream().filter(Action::star).map(StarAura::effect);
    }

    private static Holder<MobEffect> effect(Action action) {
        return switch (action) {
            case STAR_HASTE -> MobEffects.DIG_SPEED;
            case STAR_SPEED -> MobEffects.MOVEMENT_SPEED;
            case STAR_LEAP -> MobEffects.JUMP;
            case STAR_GUARD -> MobEffects.DAMAGE_RESISTANCE;
            case STAR_MIGHT -> MobEffects.DAMAGE_BOOST;
            case STAR_RENEWAL -> MobEffects.REGENERATION;
            default -> throw new IllegalArgumentException("Not a star rite: "+action);
        };
    }

    /** Preserve saved effect IDs. An empty socket value means a star with no primary rite yet. */
    static Action primary(FormedMachine m) {
        if (!charged(m)) return Action.NONE;
        var key = m.data().getString(SOCKET);
        for (Action a : HeartbloodMessages.RITES)
            if (a.star() && a!=Action.STAR_RENEWAL && effect(a).getRegisteredName().equals(key)) return a;
        return Action.NONE;
    }

    static boolean bound(FormedMachine m, Action action) {
        return charged(m) && action.star() && (action==Action.STAR_RENEWAL
                ? m.data().getBoolean(RENEWAL) : primary(m)==action);
    }

    /** Called only at release. The circle saves this together with the chalice debit. */
    static boolean bind(FormedMachine m, Action action) {
        if (!action.star() || !charged(m) || bound(m,action)) return false;
        if (action==Action.STAR_RENEWAL) m.data().putBoolean(RENEWAL,true);
        else m.data().putString(SOCKET,effect(action).getRegisteredName());
        return true;
    }

    static boolean install(ServerPlayer p, FormedMachine m, ItemStack held) {
        if (!held.is(Items.NETHER_STAR) && !held.is(Items.BEACON)) return false;
        var pos = m.controllerPos().above();
        if (charged(m)) { Cue.no(p,pos,Why.FULL); return true; }
        if (held.is(Items.NETHER_STAR) && !ItemStack.isSameItemSameComponents(held,new ItemStack(Items.NETHER_STAR))) {
            Cue.no(p,pos,Why.WRONG_TOOL);
            return true;
        }
        if (!p.getAbilities().instabuild) {
            held.shrink(1);
            m.data().putBoolean(PAID,true);
        }
        m.data().putString(SOCKET,"");
        CairnSpawns.refresh(m);
        m.changed();
        ExileHints.fire(p,"supercharge",m.level().getBlockState(pos),pos);
        Cue.burst(p.serverLevel(),Vec3.atCenterOf(pos).add(0,.65,0),SoundEvents.BEACON_ACTIVATE,
                .75f,1f,ParticleTypes.END_ROD,18);
        p.displayClientMessage(Component.translatable(HeartbloodCircle.KEY+"star.set"),true);
        return true;
    }

    static void release(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !charged(m)) return;
        boolean paid = m.data().getBoolean(PAID);
        CairnSpawns.release(m);
        m.data().remove(SOCKET);
        m.data().remove(PAID);
        m.data().remove(RENEWAL);
        m.data().remove(LIGHT);
        m.data().remove(COMPANION);
        if (paid) Block.popResource(level, m.controllerPos().above(2), new ItemStack(Items.NETHER_STAR));
    }

    /** A damaged course pauses its rite. Repairs restore it without granting a different effect. */
    private static int duration(Action action, int tier) {
        var rules = HeartbloodLayout.rules();
        if (rules != null && action.star()) for (var focus : rules.rites())
            if (focus.action()==action && focus.minimum()<=tier) return focus.pattern().base().seconds()*20;
        return 0;
    }

    static Tell.Figure reading(FormedMachine m) {
        var icon = new ItemStack(Items.NETHER_STAR);
        if (!charged(m)) return new Tell.Figure(Tell.Figure.COUNT,icon,Component.translatable(HeartbloodCircle.KEY+"star.socket"));
        int tier = Math.clamp(m.data().getInt("cairn_tier"),1,5);
        var aura = new RitualRules.Aura(tier);
        var primary = primary(m);
        boolean main = duration(primary,tier)>0;
        boolean heal = bound(m,Action.STAR_RENEWAL) && duration(Action.STAR_RENEWAL,tier)>0;
        if (!main && !heal) return new Tell.Figure(Tell.Figure.COUNT,icon,Component.translatable(HeartbloodCircle.KEY+
                (primary!=Action.NONE || bound(m,Action.STAR_RENEWAL) ? "dormant"
                        : CairnSpawns.bound(m)!=0 ? "star.bound" : "star.cast")));
        var label = Component.literal("✦ ").append(effect(main ? primary : Action.STAR_RENEWAL).value().getDisplayName());
        if (main && aura.amplifier()==1) label.append(" II");
        if (main && heal) label.append(" + ♥");
        return new Tell.Figure(Tell.Figure.COUNT,icon,label.append(" · "+aura.radius()+" m"));
    }

    static void pulse(ServerLevel level, FormedMachine m, int tier) {
        if (!charged(m)) return;
        var primary = primary(m);
        int main = duration(primary,tier);
        int heal = bound(m,Action.STAR_RENEWAL) ? duration(Action.STAR_RENEWAL,tier) : 0;
        illuminate(m,primary,main>0,heal>0);
        if (main==0 && heal==0) return;
        var center = Vec3.atCenterOf(m.controllerPos().above());
        var aura = new RitualRules.Aura(tier);
        for (var player : CairnFriends.targets(level,center,aura.radius())) {
            if (main>0) player.addEffect(new MobEffectInstance(effect(primary),main,aura.amplifier(),true,false,true));
            if (heal>0) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,heal,0,true,false,true));
        }
        level.sendParticles(ParticleTypes.END_ROD,center.x,center.y+1,center.z,8,.08,.35,.08,.015);
    }
}
