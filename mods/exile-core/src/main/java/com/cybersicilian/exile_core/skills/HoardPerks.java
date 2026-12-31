package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.Houses;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Count only what this character removed during their own menu clicks. Another viewer or a hopper can act between clicks. */
public final class HoardPerks {
    public static final String JEALOUS = "hoarding.jealous", GUARD_DOG = "hoarding.guard_dog";
    static final double DOG_REACH = 8;
    private record Click(BlockPos pos, long tick, String dim, UUID actor) {}
    private record Stock(Item item, DataComponentPatch parts) {
        String name() {
            var sample = new ItemStack(item);
            sample.applyComponents(parts);
            return sample.getHoverName().getString();
        }
    }

    static final class Watch {
        final Click click;
        final List<UUID> owners;
        final int menu;
        private final Map<Stock,Integer> net = new LinkedHashMap<>();
        private Map<Stock,Integer> start;

        Watch(Click click, List<UUID> owners, int menu) {
            this.click = click;
            this.owners = owners;
            this.menu = menu;
        }

        private static Map<Stock,Integer> count(Container box) {
            var counts = new LinkedHashMap<Stock,Integer>();
            for (int i = 0; i < box.getContainerSize(); i++) {
                var s = box.getItem(i);
                if (!s.isEmpty()) counts.merge(new Stock(s.getItem(), s.getComponentsPatch()), s.getCount(), Integer::sum);
            }
            return counts;
        }

        void begin(Container box) { start = count(box); }

        void end(Container box) {
            if (start == null) return;
            count(box).forEach((k, v) -> start.merge(k, -v, Integer::sum));
            start.forEach((k, v) -> { if (v != 0) net.merge(k, v, Integer::sum); });
            net.values().removeIf(v -> v == 0);
            start = null;
        }

        List<String> taken() {
            var result = new ArrayList<String>();
            net.forEach((k,v) -> { if (v > 0) result.add(v + " × " + k.name()); });
            return result;
        }
    }

    private static final Map<ServerPlayer,Click> CLICKS = new WeakHashMap<>();
    private static final Map<ServerPlayer,Watch> WATCHES = new WeakHashMap<>();
    private HoardPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, HoardPerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(HoardPerks::onOpen);
        NeoForge.EVENT_BUS.addListener(HoardPerks::onClose);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            CLICKS.remove(p);
            finish(p, WATCHES.remove(p));
            sync(p, false);
        });
        ServerPerkTicks.add(e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0)
                sync(p, p.isAlive() && p.containerMenu == p.inventoryMenu);
        });
    }

    private static void sync(ServerPlayer p, boolean receive) {
        var data = HouseData.get(p.server);
        var home = data.of(Characters.id(p));
        if (home == null) return;
        if (home.watch.listen(ExileSkills.has(p, JEALOUS))) data.setDirty();
        if (!receive) return;
        var messages = home.watch.drain();
        if (messages.isEmpty()) return;
        data.setDirty();
        Cue.read(p, messages.stream().map(Component::literal).toList());
    }

    private static String dim(ServerPlayer p) { return p.level().dimension().location().toString(); }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!e.isCanceled() && e.getEntity() instanceof ServerPlayer p && NicheActs.real(p))
            CLICKS.put(p, new Click(e.getPos().immutable(), p.level().getGameTime(), dim(p), Characters.id(p)));
    }

    private static Container storage(ServerPlayer p, AbstractContainerMenu menu, Click click) {
        if (!Characters.is(p, click.actor) || !dim(p).equals(click.dim) || !p.level().hasChunkAt(click.pos)
                || !(p.level().getBlockEntity(click.pos) instanceof Container box)) return null;
        for (var slot : menu.slots) {
            if (slot.container == box) return box;
            if (slot.container instanceof CompoundContainer pair && pair.contains(box)) return pair;
        }
        return null;
    }

    private static void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Click click = CLICKS.remove(p);
        if (click == null || click.tick != p.level().getGameTime() || storage(p, e.getContainer(), click) == null) return;
        var owners = HouseData.get(p.server).ownersInRooms(click.dim, click.pos).stream()
                .filter(id -> !id.equals(click.actor)).toList();
        if (!owners.isEmpty()) WATCHES.put(p, new Watch(click, owners, e.getContainer().containerId));
    }

    public static void before(ServerPlayer p, AbstractContainerMenu menu) {
        Watch w = WATCHES.get(p);
        if (w == null || menu.containerId != w.menu) return;
        Container box = storage(p, menu, w.click);
        if (box != null) w.begin(box);
    }

    public static void after(ServerPlayer p, AbstractContainerMenu menu) {
        Watch w = WATCHES.get(p);
        if (w == null || menu.containerId != w.menu) return;
        Container box = storage(p, menu, w.click);
        if (box != null) w.end(box);
    }

    private static void onClose(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Watch w = WATCHES.get(p);
        if (w != null && e.getContainer().containerId == w.menu) finish(p, WATCHES.remove(p));
    }

    private static void finish(ServerPlayer p, Watch w) {
        if (w == null || !Characters.is(p, w.click.actor)) return;
        List<String> taken = w.taken();
        if (taken.isEmpty()) return;
        var data = HouseData.get(p.server);
        for (UUID id : w.owners) {
            var home = data.of(id);
            if (home == null || !home.contains(w.click.dim, w.click.pos)) continue;
            var owner = Characters.awake(p.server, id);
            if (owner != null) sync(owner, false);
            if (home.watch.enabled()) {
                home.watch.queue(Component.translatableWithFallback("exile_core.hoarding.taken",
                        "%s took %s from your hoard at %s", Characters.name(p), String.join(", ", taken),
                        w.click.pos.toShortString()).getString());
                data.setDirty();
            }
            if (owner != null && ExileSkills.has(owner, GUARD_DOG) && w.click.dim.equals(dim(p)))
                rouse(p.serverLevel(), owner, w.click.pos, p);
        }
    }

    static boolean bed(PerkAction c, boolean apply) {
        if (!(c.mob instanceof TamableAnimal pet) || !pet.isTame() || !pet.isOwnedBy(c.p)
                || !pet.isAlive() || pet.isVehicle() || pet.isPassenger() || pet.isBaby()
                || pet.getAttribute(Attributes.ATTACK_DAMAGE) == null || pet.getAttributeValue(Attributes.ATTACK_DAMAGE)<=0
                || !c.p.hasLineOfSight(pet) || !Houses.inHome(c.p,pet.blockPosition())) return false;
        if (pet.isSleeping()) {
            if (apply) pet.stopSleeping();
            return true;
        }
        if (pet.getTarget()!=null || pet.hurtTime>0 || !pet.isOrderedToSit()) return false;
        var at=pet.blockPosition();
        for (var pos:BlockPos.betweenClosed(at.offset(-2,-1,-2),at.offset(2,1,2))) {
            if (!c.l.hasChunkAt(pos) || !pos.closerToCenterThan(pet.position(),2.5)) continue;
            var state=c.l.getBlockState(pos);
            if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART)!=BedPart.HEAD
                    || state.getValue(BedBlock.OCCUPIED) || !Houses.inHome(c.p,pos)
                    || !PerkAction.allowed(c.p,pos) || !c.l.getBlockState(pos.above()).isAir()) continue;
            if (!apply) return true;
            pet.getNavigation().stop();
            pet.startSleeping(pos.immutable());
            return pet.isSleeping();
        }
        return false;
    }

    static boolean resting(TamableAnimal pet) {
        return pet.isSleeping() || pet instanceof net.minecraft.world.entity.animal.Cat cat && cat.isLying();
    }

    private static void rouse(ServerLevel level, ServerPlayer owner, BlockPos hoard, ServerPlayer taker) {
        if (!level.getServer().isPvpAllowed() || taker.isCreative() || taker.isSpectator() || owner == taker
                || !owner.canHarmPlayer(taker) || owner.isAlliedTo(taker) || Fellows.sameParty(owner, taker)) return;
        for (var pet : level.getEntitiesOfClass(TamableAnimal.class, new AABB(hoard).inflate(DOG_REACH))) {
            if (!pet.isTame() || !resting(pet) || !owner.getUUID().equals(pet.getOwnerUUID())
                    || !pet.position().closerThan(hoard.getCenter(), DOG_REACH) || !pet.canAttack(taker)
                    || pet.getAttribute(Attributes.ATTACK_DAMAGE) == null || pet.getAttributeValue(Attributes.ATTACK_DAMAGE) <= 0) continue;
            pet.setTarget(taker);
            if (pet.getTarget() != taker) continue;
            if (pet.isSleeping()) pet.stopSleeping();
            pet.setOrderedToSit(false);
            pet.setInSittingPose(false);
            if (pet instanceof NeutralMob angry) {
                angry.setPersistentAngerTarget(taker.getUUID());
                angry.startPersistentAngerTimer();
            }
            level.playSound(null, pet.blockPosition(), SoundEvents.WOLF_GROWL, SoundSource.NEUTRAL, 1f, 1f);
        }
    }
}
