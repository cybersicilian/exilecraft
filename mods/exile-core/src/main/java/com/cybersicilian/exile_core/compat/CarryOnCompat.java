package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.CarryWeight;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.carry.Carrying;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.event.level.BlockEvent;
import tschipp.carryon.common.carry.CarryOnData;
import com.cybersicilian.exile_core.crime.Stores;
import net.minecraft.server.level.ServerLevel;
import tschipp.carryon.common.carry.CarryOnDataManager;
import tschipp.carryon.common.carry.PickupHandler;

/**
 * Carry On (mod id {@code carryon}, 2.2.6), gated by Construction (#298; design in
 * docs/inspiration/2026-11-29-games-and-mods.md). Carry On lifts and sets down in its {@code RightClickBlock} listener
 * (priority HIGH), posting a {@code BreakEvent} before a lift and an {@code EntityPlaceEvent} before a set-down so claim
 * mods can refuse them. Core marks the right-click first (HIGHEST), then:
 * <ul>
 *   <li><b>Lift</b>: weighs the block ({@link Carrying#weigh}); too heavy cancels Carry On's break event, so nothing is
 *       lifted, the click does nothing else, and a knock signals the refusal.</li>
 *   <li><b>Strongbox</b> (Plundering 70, #1501): a hostile camp's store lifts however heavy, and the lift is plunder.</li>
 *   <li><b>Carry</b>: an allowed lift writes where it started and its class into Carry On's own carry data, which is
 *       saved and synced with the player. Nothing runs per tick.</li>
 *   <li><b>Set-down</b>: at least {@link CarryWeight#MIN_MOVE} blocks from the lift pays Construction XP by class,
 *       once (the carry data is cleared with the block).</li>
 * </ul>
 * Entities stay off, and the blacklist lives in {@code pack/config/carryon-common.toml}. A block whose sneak-use is a
 * verb of its own ({@code #exile:sneak_use}: knapping, clay forming, a cauldron's tip-out...) is never lifted: Core
 * puts that tag in Carry On's own {@code carryon:block_blacklist}, so the click reaches the block (#1867).
 */
final class CarryOnCompat {
    private static final String FROM = "exile_carry_from", WEIGHT = "exile_carry_weight";

    /** The lift being weighed in the current right-click (server thread): its class once allowed, or refused. */
    private static CarryWeight lifted;
    private static boolean refused;

    private CarryOnCompat() {}

    static void init(IEventBus game) {
        game.addListener(EventPriority.HIGHEST, false, RightClickBlock.class, CarryOnCompat::beforeCarryOn);
        game.addListener(EventPriority.LOWEST, true, RightClickBlock.class, CarryOnCompat::afterCarryOn);
        game.addListener(EventPriority.HIGHEST, false, BlockEvent.BreakEvent.class, CarryOnCompat::onLift);
        game.addListener(EventPriority.LOWEST, false, BlockEvent.EntityPlaceEvent.class, CarryOnCompat::onSetDown);
    }

    private static void beforeCarryOn(RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        CarryOnData data = CarryOnDataManager.getCarryData(p);
        boolean lift = !data.isCarrying() && PickupHandler.canCarryGeneral(p);
        if (lift && com.cybersicilian.exile_core.crafting.CraftingEvents.tryInlay(e, p)) return;
        if (lift || data.isCarrying(CarryOnData.CarryType.BLOCK)) Carrying.beginMove(p);
    }

    private static void onLift(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !Carrying.moving(p) || p.isCreative()) return;
        // A fixture shares its block id with ordinary furniture. Only the one placed by a structure stays put.
        if (com.cybersicilian.exile_core.loot.find.Fixtures.is(p.level().getBlockEntity(e.getPos()))) {
            e.setCanceled(true);
            refused = true;
            return;
        }
        CarryWeight w = Carrying.weigh(p.level(), e.getPos(), e.getState());
        boolean strongbox = p.level() instanceof ServerLevel sl && Stores.liftsWhole(p, sl, e.getPos());
        if (strongbox || w.liftableAt(ExileSkills.level(p, Skill.CONSTRUCTION))) {
            lifted = w;
            if (strongbox) Stores.liftedWhole(p, (ServerLevel) p.level(), e.getPos());
            return;
        }
        e.setCanceled(true);
        refused = true;
        Cue.no(p, e.getPos(), Why.UNSKILLED);
    }

    private static void afterCarryOn(RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Carrying.moving(p)) return;
        Carrying.endMove();
        CarryWeight w = lifted;
        boolean no = refused;
        lifted = null;
        refused = false;
        if (no) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        CarryOnData data = CarryOnDataManager.getCarryData(p);
        if (w == null || !data.isCarrying(CarryOnData.CarryType.BLOCK)) return;
        data.getNbt().putLong(FROM, e.getPos().asLong());
        data.getNbt().putString(WEIGHT, w.name());
        CarryOnDataManager.setCarryData(p, data);
    }

    private static void onSetDown(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Carrying.moving(p)) return;
        CompoundTag nbt = CarryOnDataManager.getCarryData(p).getNbt();
        if (!nbt.contains(FROM)) return;
        BlockPos from = BlockPos.of(nbt.getLong(FROM));
        String weight = nbt.getString(WEIGHT);
        nbt.remove(FROM);
        Arrays.stream(CarryWeight.values()).filter(w -> w.name().equals(weight)).findFirst()
                .filter(w -> CarryWeight.pays(from.distSqr(e.getPos())))
                .ifPresent(w -> ExileXp.award(p, Skill.CONSTRUCTION, w.xp));
    }
}
