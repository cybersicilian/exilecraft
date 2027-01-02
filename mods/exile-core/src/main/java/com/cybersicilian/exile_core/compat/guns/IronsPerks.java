package com.cybersicilian.exile_core.compat.guns;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.combat.RangedAim;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.gear.ChargeCells;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FieldShots;
import com.cybersicilian.exile_core.skills.GunPractice;
import com.cybersicilian.exile_core.skills.GunsmithShots;
import com.cybersicilian.exile_core.skills.GunsmithingPerks;
import com.cybersicilian.exile_core.skills.HandCosts;
import com.cybersicilian.exile_core.skills.WarningShots;
import io.redspace.irons_artifice.api.BulletImpactEvent;
import io.redspace.irons_artifice.api.ComposeShotEvent;
import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.item.FireOutcome;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.MagazineContents;
import io.redspace.irons_artifice.modifier.modifiers.SuppressorAttachmentModifier;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Iron's profiles retain the exact firing stack, even for a delayed hit or a pellet. */
public final class IronsPerks {
    private IronsPerks() {}
    private static final String BAFFLE = "exile_baffle";
    private static final ThreadLocal<ServerPlayer> OFF_HAND = new ThreadLocal<>();
    private static final ThreadLocal<ServerPlayer> VOLLEY = new ThreadLocal<>();

    public static void init() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(IronsPerks::baffle);
        bus.addListener(IronsPerks::compose);
        bus.addListener(EventPriority.HIGH, IronsPerks::pull);
        bus.addListener(IronsPerks::launch);
        bus.addListener(IronsPerks::impact);
        bus.addListener(EventPriority.LOWEST, IronsPerks::kill);
        bus.addListener(EventPriority.LOW, IronsPerks::fired);
    }

    static boolean weapon(ItemStack gun) { return gun.getItem() instanceof GunItem; }
    static int count(ItemStack gun) { return GunItem.getMagazine(gun).count(); }
    static int capacity(ItemStack gun) { return ((GunItem)gun.getItem()).magazineCapacity(); }
    static String contents(ItemStack gun) {
        return count(gun)+"/"+capacity(gun)+(ChargeCells.firesCells(gun) ? " charges" : " bullets")
                +(settings(gun).getBoolean(BAFFLE) ? " · Baffled" : "");
    }

    private static CompoundTag settings(ItemStack gun) {
        return gun.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
    }

    static double speed(ServerPlayer p, ItemStack gun) {
        return GunplayManager.compose(p,((GunItem)gun.getItem()).getGun(),gun).value(ShotComponents.BULLET_SPEED);
    }

    private static boolean room(ItemStack gun) {
        return !GunItem.isReloading(gun) && count(gun) < capacity(gun);
    }

    private static void add(ItemStack gun) {
        GunItem.setMagazine(gun,new MagazineContents(count(gun)+1));
    }

    static boolean unload(ServerPlayer p, ItemStack gun) {
        if (GunItem.isReloading(gun) || count(gun)<=0 || ChargeCells.firesCells(gun)) return false;
        GunItem.setMagazine(gun,GunItem.getMagazine(gun).deplete());
        var round = new ItemStack(IronsArtificeItems.BULLET.get());
        if (!p.isCreative() && !p.addItem(round)) p.drop(round,false);
        return true;
    }

    private static ItemStack paper(ServerPlayer p) {
        return p.getInventory().items.stream().filter(RoleMaterials::blankSheet).filter(HandCosts::stock)
                .findFirst().orElse(ItemStack.EMPTY);
    }

    static boolean canWrap(ServerPlayer p, ItemStack gun, ItemStack round) {
        return room(gun) && !ChargeCells.firesCells(gun) && round.is(IronsArtificeItems.BULLET.get())
                && HandCosts.stock(round) && (Firearms.wrapped(round) || !paper(p).isEmpty());
    }

    static boolean wrap(ServerPlayer p, ItemStack gun, ItemStack round) {
        if (!canWrap(p,gun,round)) return false;
        if (!Firearms.wrapped(round)) paper(p).consume(1,p);
        round.consume(1,p);
        add(gun);
        return true;
    }

    private static void feed(ServerPlayer p, ItemStack gun) {
        var data = settings(gun);
        int turns = data.getInt(GunsmithingPerks.WIND);
        if (turns<=0 || !data.getBoolean(GunsmithingPerks.CLOCKWORK_KEY) || !room(gun)) return;
        if (ChargeCells.firesCells(gun)) {
            if (ChargeCells.spend(p,1)!=1) return;
        } else if (IronsArmsAmmo.spend(p,1)!=1) {
            var reserve = p.getInventory().items.stream().filter(s -> s.is(IronsArtificeItems.BULLET.get()))
                    .filter(HandCosts::stock).findFirst().orElse(ItemStack.EMPTY);
            if (reserve.isEmpty()) return;
            reserve.shrink(1);
        }
        add(gun);
        CustomData.update(DataComponents.CUSTOM_DATA,gun,t -> t.putInt(GunsmithingPerks.WIND,turns-1));
    }

    private static void baffle(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || e.getClickAction()!=ClickAction.SECONDARY
                || !e.getSlot().allowModification(p)) return;
        var gun = e.getStackedOnItem();
        var wool = e.getCarriedItem();
        if (!weapon(gun) || !wool.is(ItemTags.WOOL) || !HandCosts.stock(gun) || !HandCosts.stock(wool)) return;
        e.setCanceled(true);
        if (settings(gun).getBoolean(BAFFLE)) return;
        CustomData.update(DataComponents.CUSTOM_DATA,gun,t -> t.putBoolean(BAFFLE,true));
        HandCosts.reagent(p,wool,"gunsmithing.suppressor");
        e.getSlot().setChanged();
        ExileXp.awardFirst(p,Skill.GUNSMITHING,6,"suppressor:"+BuiltInRegistries.ITEM.getKey(gun.getItem()));
        p.level().playSound(null,p.blockPosition(),SoundEvents.WOOL_PLACE,SoundSource.PLAYERS,.8f,.8f);
    }

    private static void compose(ComposeShotEvent e) {
        var profile = e.getShotProfile();
        if (settings(profile.itemStack()).getBoolean(BAFFLE) && profile.peek(ShotComponents.GUNSHOT_SOUND)!=null)
            new SuppressorAttachmentModifier().apply(profile.components());
    }

    private static void pull(GunAboutToShootEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var gun = e.getShotProfile().itemStack();
        if (FieldShots.safety(p,gun)) e.setCanceled(true);
        else if (Firearms.wetRisk(p,gun) && p.getRandom().nextBoolean()) {
            FieldShots.jam(gun);
            p.level().playSound(null,p.blockPosition(),SoundEvents.DISPENSER_FAIL,SoundSource.PLAYERS,.8f,1.6f);
            e.setCanceled(true);
        }
    }

    private static void launch(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof Bullet shot) || shot.getProfile()==null
                || !(shot.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        var gun = shot.getProfile().itemStack();
        if (!weapon(gun)) return;
        // RangedAim and GunneryRest already handle vanilla Projectile subclasses.
        WarningShots.launch(p,shot);
        GunsmithShots.fire(p,shot,gun);
        GunPractice.fire(p,gun,shot,Firearms.sidearm(gun),-shot.getProfile().value(ShotComponents.GRAVITY));
        FieldShots.round(p,shot,gun);
    }

    private static void impact(BulletImpactEvent e) {
        var shot = e.getBullet();
        if (!(shot.getOwner() instanceof ServerPlayer p) || shot.getProfile()==null) return;
        var hit = e.getRayTraceResult();
        if (hit instanceof EntityHitResult entity && GunsmithShots.protectedAlly(p,entity.getEntity(),shot)) {
            e.setCanceled(true);
            return;
        }
        WarningShots.impact(shot,hit);
        var gun = shot.getProfile().itemStack();
        if (hit instanceof BlockHitResult block && carried(p,gun) && !Firearms.sidearm(gun))
            GunPractice.strike(p,gun,shot,block.getBlockPos());
    }

    private static boolean carried(ServerPlayer p, ItemStack gun) {
        for (int i=0; i<p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i)==gun) return true;
        return false;
    }

    private static void kill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || e.getEntity()==p
                || !(e.getSource().getDirectEntity() instanceof Bullet shot) || shot.getOwner()!=p
                || shot.getProfile()==null || !ExileSkills.has(p,"gunnery.last_round")) return;
        var gun = shot.getProfile().itemStack();
        if (weapon(gun) && Firearms.sidearm(gun) && carried(p,gun) && room(gun)) add(gun);
    }

    public static boolean offHand(net.minecraft.world.entity.LivingEntity shooter) {
        return OFF_HAND.get()==shooter;
    }

    /** Paired and volley shots share one trigger pull. The next independent pull still observes the delay. */
    public static boolean sharesTrigger(net.minecraft.world.entity.LivingEntity shooter) {
        return VOLLEY.get()==shooter || offHand(shooter);
    }

    static void secondGun(ServerPlayer p) {
        var gun = p.getOffhandItem();
        if (!weapon(gun) || count(gun)==0 || OFF_HAND.get()!=null || gun==p.getMainHandItem()) return;
        OFF_HAND.set(p);
        try {
            GunplayManager.tryFire(p,p.getLookAngle());
        } finally {
            OFF_HAND.remove();
        }
    }

    static void draw(ServerPlayer p) {
        GunplayManager.tryFire(p,p.getLookAngle());
    }

    private static void fired(GunShootEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        var gun = e.getShotProfile().itemStack();
        var data = settings(gun);
        if ("heavy".equals(data.getString(GunsmithingPerks.LOAD_KEY))) GunsmithingPerks.wear(gun);
        if (VOLLEY.get()==p) return;
        if (gun==p.getOffhandItem()) Firearms.offHandCost(p);
        if (gun==p.getMainHandItem() && !offHand(p)) {
            boolean fan = gun.is(Firearms.REVOLVERS) && p.isShiftKeyDown() && p.getOffhandItem().isEmpty()
                    && (ExileSkills.has(p,"gunnery.fan_the_hammer") || FieldShots.fanPrimed(p,gun));
            if (fan) FieldShots.cancelFan(p);
            int extra = fan ? count(gun) : data.getBoolean(GunsmithingPerks.TWIN_KEY) ? 1 : 0;
            if (extra>0) volley(p,gun,extra,fan);
            Firearms.secondGun(p);
        }
        feed(p,gun);
    }

    /** Use normal pulls so ammo, wear, misfires and attachments run once per shot. Never extend a burst on ammo saves. */
    private static void volley(ServerPlayer p, ItemStack gun, int extra, boolean fan) {
        VOLLEY.set(p);
        try {
            for (int i=0; i<Math.min(extra,capacity(gun)) && p.getMainHandItem()==gun && count(gun)>0; i++) {
                var aim = p.getLookAngle();
                if (fan) aim = RangedAim.turn(aim,Math.toRadians(p.getRandom().nextDouble()*9),p.getRandom());
                if (GunplayManager.tryFire(p,aim)!=FireOutcome.FIRED) break;
            }
        } finally {
            VOLLEY.remove();
        }
    }
}
