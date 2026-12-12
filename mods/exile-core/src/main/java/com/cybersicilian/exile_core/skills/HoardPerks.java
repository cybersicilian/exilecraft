package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.Houses;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Hoarding's perks on the hoard (#1821). A hoard is any container block inside a room of the holder's own home
 * ({@link Houses#inHome}). When someone else opens one, what it holds is counted; when they close it, what went is:
 * <ul>
 *   <li><b>Jealous</b>: the holder is told who took what, and from where, wherever they are in that world.</li>
 *   <li><b>Guard Dog</b>: the holder's tamed animals sitting within {@link #DOG_REACH} blocks of the hoard get up, and
 *       those that can bite go for the taker.</li>
 * </ul>
 * Limits: the owner is found only while they stand in the world their home is in ({@link Houses#inHome} asks that);
 * a container opened with no click on it (a backpack, a menu opened by another mod) is no hoard.
 */
public final class HoardPerks {
    public static final String JEALOUS = "hoarding.jealous", GUARD_DOG = "hoarding.guard_dog";
    static final double DOG_REACH = 8;

    private record Click(BlockPos pos, long tick) {}

    /** Who is in a hoard now: where it is, whose it is, and what it held when they opened it. */
    private record Watch(BlockPos pos, List<UUID> owners, Map<Item, Integer> before) {}

    private static final Map<UUID, Click> CLICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Watch> WATCHES = new ConcurrentHashMap<>();

    private HoardPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, HoardPerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(HoardPerks::onOpen);
        NeoForge.EVENT_BUS.addListener(HoardPerks::onClose);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            CLICKS.remove(e.getEntity().getUUID());
            WATCHES.remove(e.getEntity().getUUID());
        });
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!e.isCanceled() && e.getEntity() instanceof ServerPlayer p && NicheActs.real(p)) {
            CLICKS.put(p.getUUID(), new Click(e.getPos().immutable(), p.level().getGameTime()));
        }
    }

    private static void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Click click = CLICKS.remove(p.getUUID());
        if (click == null || click.tick() != p.level().getGameTime()) return;
        List<UUID> owners = new ArrayList<>();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (o != p && o.level() == p.level() && (ExileSkills.has(o, JEALOUS) || ExileSkills.has(o, GUARD_DOG))
                    && Houses.inHome(o, click.pos())) owners.add(o.getUUID());
        }
        if (!owners.isEmpty()) WATCHES.put(p.getUUID(), new Watch(click.pos(), owners, count(e.getContainer())));
    }

    private static void onClose(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Watch w = WATCHES.remove(p.getUUID());
        if (w == null) return;
        Map<Item, Integer> after = count(e.getContainer());
        List<Component> taken = new ArrayList<>();
        w.before().forEach((item, n) -> {
            int gone = n - after.getOrDefault(item, 0);
            if (gone > 0) taken.add(Component.literal(gone + " ").append(new ItemStack(item).getHoverName()));
        });
        if (taken.isEmpty()) return;
        for (UUID id : w.owners()) {
            ServerPlayer o = p.server.getPlayerList().getPlayer(id);
            if (o == null || o.level() != p.level()) continue;
            if (ExileSkills.has(o, JEALOUS)) {
                com.cybersicilian.exile_core.cue.Words.letter(o, "Your hoard", "A watchful neighbour", Component.translatableWithFallback("exile_core.hoarding.taken",
                        "%s took %s from your hoard at %s", p.getDisplayName(), ComponentUtils.formatList(taken, Component.literal(", ")),
                        w.pos().toShortString()));
            }
            if (ExileSkills.has(o, GUARD_DOG)) rouse(p.serverLevel(), o, w.pos(), p);
        }
    }

    /** Guard Dog: the owner's sitting pets near the hoard get up, and the biters go for the taker. */
    private static void rouse(ServerLevel level, ServerPlayer owner, BlockPos hoard, ServerPlayer taker) {
        for (TamableAnimal pet : level.getEntitiesOfClass(TamableAnimal.class, new AABB(hoard).inflate(DOG_REACH),
                a -> a.isTame() && a.isInSittingPose() && owner.getUUID().equals(a.getOwnerUUID()))) {
            pet.setOrderedToSit(false);
            pet.setInSittingPose(false);
            if (pet.getAttribute(Attributes.ATTACK_DAMAGE) == null) continue;
            pet.setTarget(taker);
            if (pet instanceof NeutralMob angry) {
                angry.setPersistentAngerTarget(taker.getUUID());
                angry.startPersistentAngerTimer();
            }
            level.playSound(null, pet.blockPosition(), SoundEvents.WOLF_GROWL, SoundSource.NEUTRAL, 1f, 1f);
        }
    }

    /** What the menu's container slots hold, by item: the player's own inventory is left out. */
    private static Map<Item, Integer> count(AbstractContainerMenu menu) {
        Map<Item, Integer> out = new LinkedHashMap<>();
        for (Slot slot : menu.slots) {
            if (slot.container instanceof Inventory) continue;
            ItemStack s = slot.getItem();
            if (!s.isEmpty()) out.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        return out;
    }
}
