package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.tyrant.TyrantRegistry;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static com.cybersicilian.exile_frontier.reach.ReachWorks.*;

/** The held part selects the operation. A survey is a reference, never prepaid inventory. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class WorksControls {
    private static final String SURVEY = "exile_frontier:works_survey";
    private WorksControls() {}

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || player.isSpectator() || !player.isAlive()) return;
        var level = player.serverLevel();
        var pos = event.getPos();
        if (!player.canInteractWithBlock(pos, .25) || !level.mayInteract(player, pos) || !level.isLoaded(pos)) return;
        var stack = player.getMainHandItem();
        var master = FormedParts.loadedMaster(level, pos).orElse(null);
        var works = master == null ? null : kind(master);
        var pending = player.getPersistentData().getCompound(SURVEY);
        String tool = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        boolean continuing = tool.equals(pending.getString("tool"));
        boolean control = works != null && pos.equals(master.controllerPos()) &&
                (stack.is(works.module) || stack.is(Items.COMPASS) || stack.is(Items.CLOCK)
                || stack.is(Items.SHEARS) || stack.is(Items.BARREL)
                || works == MILL && stack.is(ReachRegistry.TENSIUM_INGOT.get())
                || works == GROUND && stack.is(TyrantRegistry.FULGURIUM_WIRE_ITEM.get())
                || works == VEIL && stack.is(ReachRegistry.PRISMIUM_INGOT.get()));
        if (!control && !continuing) return;
        if (event.getFace() == null) return;
        if (master != null && !level.mayInteract(player, master.controllerPos())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (stack.is(Items.COMPASS) && control) {
            player.getPersistentData().remove(SURVEY);
            works.describe(player, master);
            return;
        }
        if (continuing) {
            var source = resolve(player.server, pending);
            if (source == null || !owned(player, source) || !state(source).getUUID("owner").equals(
                    com.cybersicilian.exile_core.character.Characters.id(player))) {
                cancel(player, "Survey ended. Check the source Works.");
                return;
            }
            if (source == master) {
                cancel(player, "Survey cancelled.");
                return;
            }
            var target = GlobalPos.of(level.dimension(), pos.immutable());
            if (stack.is(Items.BARREL)) {
                if (source.level() != level || !pos.closerThan(source.controllerPos(), 17)
                        || !(level.getBlockEntity(pos) instanceof BarrelBlockEntity)) {
                    tell(player, "Choose a barrel within 16 blocks of the Works.");
                    return;
                }
                locate(state(source), "stock", target);
                source.changed();
                cancel(player, "Stock barrel linked.");
            } else if (stack.is(TyrantRegistry.FULGURIUM_WIRE_ITEM.get())) {
                wire(player, source, master, target, event.getFace());
            } else if (stack.is(ReachRegistry.TENSIUM_INGOT.get())) {
                if (Governors.connect(player, source, master)) cancel(player, "Governor linked.");
            } else if (PrismFreight.survey(player, source, pending, master, target, event.getFace())) {
                cancel(player, "Aperture linked.");
            }
            return;
        }
        if (!owned(player, master)) {
            tell(player, "Only the maker can commission this Works.");
            return;
        }
        if (stack.is(works.module)) {
            works.install(player, master);
            return;
        }
        if (works.tier(master) == 0) {
            works.describe(player, master);
            return;
        }
        var data = state(master);
        if (stack.is(Items.CLOCK)) {
            if (works == VEIL) {
                data.putBoolean("inscribe", !data.getBoolean("inscribe"));
                master.changed();
                tell(player, data.getBoolean("inscribe") ? "Inscriber feed on. Place it beside the Veil barrel." : "Inscriber feed off.");
                return;
            }
            if (works == MILL) {
                data.putBoolean("order", !data.getBoolean("order"));
                master.changed();
            }
            works.describe(player, master);
            return;
        }
        if (stack.is(Items.SHEARS)) {
            String key = works == GROUND ? "lines" : works == MILL ? "governors" : "routes";
            var links = data.getList(key, Tag.TAG_COMPOUND);
            if (links.isEmpty()) {
                tell(player, "No links to cut.");
                return;
            }
            var link = links.getCompound(links.size() - 1);
            if (link.contains("pending")) {
                tell(player, "Clear the destination tank before cutting this link.");
                return;
            }
            links.remove(links.size() - 1);
            if (link.getString("station").equals(MILL.name())) {
                var mill = resolve(player.server, link);
                if (mill != null && reference(master).equals(state(mill).getCompound("ground"))) {
                    state(mill).remove("ground");
                    mill.setChanged();
                }
            }
            master.changed();
            tell(player, "Last link removed.");
            return;
        }
        var survey = reference(master);
        survey.putString("tool", tool);
        player.getPersistentData().put(SURVEY, survey);
        tell(player, stack.is(Items.BARREL) ? "Select the stock barrel within 16 blocks."
                : works == MILL ? "Choose a shaft-driven frame in this world. Each governor costs one Tensium ingot."
                : works == GROUND ? "Select a receiver with 16 wire. Hold a redstone torch off hand for priority."
                : "Select a source barrel or tank. For a crossing, select the Rift Stabilizer first.");
    }

    private static void cancel(ServerPlayer player, String message) {
        player.getPersistentData().remove(SURVEY);
        tell(player, message);
    }

    private static void wire(ServerPlayer player, FormedMasterBlockEntity ground, FormedMasterBlockEntity target,
                             GlobalPos pos, net.minecraft.core.Direction side) {
        var lines = StormLines.lines(ground);
        if (lines.size() >= GROUND.tier(ground) * 4 || player.getMainHandItem().getCount() < 16) {
            tell(player, "Fit another arrester for more lines. Each line costs 16 wire.");
            return;
        }
        var level = player.serverLevel();
        var station = target == null ? null : kind(target);
        CompoundTag link;
        if (station != null) {
            if (station == GROUND || station.tier(target) == 0 || !owned(player, target)
                    || !target.controllerPos().equals(pos.pos())) {
                tell(player, "Choose your commissioned Mill, Temper or Veil controller.");
                return;
            }
            link = reference(target);
            link.putString("station", station.name());
        } else {
            var device = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.pos(), side);
            if (level != ground.level() || target != null || device == null || !device.canReceive()) {
                tell(player, "Choose an FE input face in the Strikefields or a Reach Works controller.");
                return;
            }
            link = new CompoundTag();
            locate(link, "at", pos);
            link.putString("side", side.getName());
            link.putString("block", BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.pos()).getBlock()).toString());
        }
        for (int i = 0; i < lines.size(); i++) {
            var previous = lines.getCompound(i);
            if (pos.equals(location(previous, "at")) || station != null && station.name().equals(previous.getString("station"))) {
                tell(player, "Already linked. Use shears on the bank to remove its newest line.");
                return;
            }
        }
        link.putBoolean("priority", player.getOffhandItem().is(Items.REDSTONE_TORCH));
        player.getMainHandItem().consume(16, player);
        lines.add(link);
        state(ground).put("lines", lines);
        ground.changed();
        if (station == MILL) {
            state(target).put("ground", reference(ground));
            target.setChanged();
        }
        cancel(player, link.getBoolean("priority") ? "Priority line connected." : "Line connected.");
    }
}
