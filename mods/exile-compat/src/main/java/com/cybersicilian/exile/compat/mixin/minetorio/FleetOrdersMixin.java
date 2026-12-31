package com.cybersicilian.exile.compat.mixin.minetorio;

import com.cybersicilian.exile.compat.minetorio.FleetSurvey;
import com.cybersicilian.exile_core.automata.WorkOrders;
import com.cybersicilian.exile_core.automata.WorkOrders.Channel;
import com.cybersicilian.exile_core.automata.WorkOrders.Task;
import com.cybersicilian.exile_core.automata.WorkProgram.Verb;
import com.projectreddog.minetorio.blueprint.DeconstructionData;
import com.projectreddog.minetorio.logistics.LogisticNetworks;
import com.projectreddog.minetorio.logistics.RoboportBlockEntity;
import com.projectreddog.minetorio.logistics.RobotCarrier;
import com.projectreddog.minetorio.registry.ModItems;
import com.projectreddog.minetorio.storage.ChestBlockEntity;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Narrow the scheduler's candidate sets before promises, stock accounting and launches.
 * No duplicated flight code or synthetic items. Keep the original tests in every autonomous path. */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.logistics.RoboportBlockEntity", remap = false)
public abstract class FleetOrdersMixin implements WorkOrders.Fleet {
    @Unique private static final String INSIDE =
            "Lcom/projectreddog/minetorio/logistics/RoboportBlockEntity;inside(Ljava/util/List;Lnet/minecraft/core/BlockPos;)Z";

    @Shadow private static boolean inside(List<BoundingBox> areas, BlockPos pos) { throw new AssertionError(); }
    @Shadow private static int count(ChestBlockEntity chest, ItemStack stack) { throw new AssertionError(); }
    @Shadow private boolean takeRobot(Item item) { throw new AssertionError(); }
    @Shadow static ChestBlockEntity storage(List<ChestBlockEntity> chests, ItemStack stack, BlockPos at, boolean whole) {
        throw new AssertionError();
    }

    @Unique private RoboportBlockEntity exile$port() { return (RoboportBlockEntity) (Object) this; }

    @Override public int exile$docked(Channel channel) {
        int[] bays = exile$port().robotsHeld();
        return bays[channel == Channel.LOGISTICS ? 0 : 1];
    }

    @Override public boolean exile$within(Channel channel, BlockPos point) {
        var area = channel == Channel.LOGISTICS ? LogisticNetworks.logistics(exile$port())
                : LogisticNetworks.construction(exile$port());
        return LogisticNetworks.within(area, point);
    }

    @Override public Map<String, Object> exile$scan(Channel channel, java.util.function.Predicate<BlockPos> allowed, BlockPos center) {
        return FleetSurvey.scan(exile$port(), channel, allowed, center);
    }

    @Unique private Task exile$task(Channel channel) {
        var level = exile$port().getLevel();
        return level instanceof ServerLevel server ? WorkOrders.current(this, channel, server.getGameTime()) : null;
    }

    @Inject(method = "takeRobot(Lnet/minecraft/world/item/Item;)Z", at = @At("HEAD"), cancellable = true)
    private void exile$permit(Item item, CallbackInfoReturnable<Boolean> result) {
        Channel channel;
        if (item == ModItems.LOGISTIC_ROBOT.get()) channel = Channel.LOGISTICS;
        else if (item == ModItems.CONSTRUCTION_ROBOT.get()) channel = Channel.CONSTRUCTION;
        else return;
        Task task = exile$task(channel);
        if (task != null && task.held()) result.setReturnValue(false);
    }

    @Unique private boolean exile$job(List<BoundingBox> areas, BlockPos pos, Verb verb) {
        if (!inside(areas, pos)) return false;
        var task = exile$task(Channel.CONSTRUCTION);
        return task == null || !task.held() && task.program().verb() == verb && task.program().includes(pos)
                && task.allowed().test(pos);
    }

    // The pinned builder checks damaged structures, damaged carriages, block ghosts, then rail ghosts.
    @Redirect(method = "dispatchBuilders", at = @At(value = "INVOKE", target = INSIDE, ordinal = 0), require = 1)
    private boolean exile$repair(List<BoundingBox> areas, BlockPos pos) { return exile$job(areas, pos, Verb.REPAIR); }

    @Redirect(method = "dispatchBuilders", at = @At(value = "INVOKE", target = INSIDE, ordinal = 1), require = 1)
    private boolean exile$carriage(List<BoundingBox> areas, BlockPos pos) { return exile$job(areas, pos, Verb.REPAIR); }

    @Redirect(method = "dispatchBuilders", at = @At(value = "INVOKE", target = INSIDE, ordinal = 2), require = 1)
    private boolean exile$build(List<BoundingBox> areas, BlockPos pos) { return exile$job(areas, pos, Verb.BUILD); }

    @Redirect(method = "dispatchBuilders", at = @At(value = "INVOKE", target = INSIDE, ordinal = 3), require = 1)
    private boolean exile$rail(List<BoundingBox> areas, BlockPos pos) { return exile$job(areas, pos, Verb.BUILD); }

    @Redirect(method = "dispatchModules", at = @At(value = "INVOKE", target = INSIDE), require = 1)
    private boolean exile$module(List<BoundingBox> areas, BlockPos pos) { return exile$job(areas, pos, Verb.MODULE); }

    @Redirect(method = "dispatchDismantlers", at = @At(value = "INVOKE", target = INSIDE), require = 1)
    private boolean exile$mark(List<BoundingBox> areas, BlockPos pos) {
        var task = exile$task(Channel.CONSTRUCTION);
        if (task == null) return inside(areas, pos);
        if (task.held() || !inside(areas, pos) || !task.program().includes(pos) || !task.allowed().test(pos)) return false;
        var level = (ServerLevel) exile$port().getLevel();
        var kind = DeconstructionData.get(level).upgradeItem(level, pos) == null ? Verb.DISMANTLE : Verb.UPGRADE;
        return task.program().verb() == kind;
    }

    @Redirect(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lcom/projectreddog/minetorio/storage/ChestBlockEntity;request(I)Lnet/minecraft/world/item/ItemStack;"), require = 1)
    private ItemStack exile$request(ChestBlockEntity chest, int slot) {
        var stack = chest.request(slot);
        var task = exile$task(Channel.LOGISTICS);
        if (task == null) return stack;
        if (task.held() || task.program().verb() != Verb.DELIVER) return ItemStack.EMPTY;
        var p = task.program();
        return (p.at() == null || p.at().equals(chest.getBlockPos())) && p.matches(stack)
                && task.allowed().test(chest.getBlockPos()) ? stack : ItemStack.EMPTY;
    }

    @Redirect(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lcom/projectreddog/minetorio/storage/ChestBlockEntity;requestCount(I)I"), require = 1)
    private int exile$ceiling(ChestBlockEntity chest, int slot) {
        int requested = chest.requestCount(slot);
        var task = exile$task(Channel.LOGISTICS);
        return task == null || task.held() ? requested : Math.min(requested, task.program().count());
    }

    // Only the candidate-provider lookup. The first count subtracts stock at the destination.
    @Redirect(method = "serverTick", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/projectreddog/minetorio/logistics/RoboportBlockEntity;count(Lcom/projectreddog/minetorio/storage/ChestBlockEntity;Lnet/minecraft/world/item/ItemStack;)I"), require = 1)
    private int exile$provider(ChestBlockEntity chest, ItemStack wanted) {
        var task = exile$task(Channel.LOGISTICS);
        if (task != null && (task.held() || task.program().from() != null && !task.program().from().equals(chest.getBlockPos())
                || !task.allowed().test(chest.getBlockPos()))) return 0;
        return count(chest, wanted);
    }

    @Inject(method = "serve", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$serve(ServerLevel level, RobotCarrier carrier, List<ChestBlockEntity> chests, int launches,
                              CallbackInfoReturnable<Integer> result) {
        var task = exile$task(Channel.LOGISTICS);
        if (task != null && (task.held() || task.program().verb() != Verb.SERVE
                || !task.owner().equals(carrier.entity().getUUID()))) result.setReturnValue(0);
    }

    @Redirect(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lcom/projectreddog/minetorio/logistics/RoboportBlockEntity;chestsInRange(Lnet/minecraft/server/level/ServerLevel;)Ljava/util/List;"), require = 1)
    private List<ChestBlockEntity> exile$sweep(RoboportBlockEntity port, ServerLevel level) {
        var task = exile$task(Channel.LOGISTICS);
        if (task == null) return port.chestsInRange(level);
        if (task.held() || task.program().verb() != Verb.COLLECT) return List.of();
        BlockPos source = task.program().at();
        return port.chestsInRange(level).stream().filter(c -> (source == null || source.equals(c.getBlockPos()))
                && task.allowed().test(c.getBlockPos())).toList();
    }

    @Redirect(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lcom/projectreddog/minetorio/logistics/RoboportBlockEntity;storage(Ljava/util/List;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;Z)Lcom/projectreddog/minetorio/storage/ChestBlockEntity;"), require = 1)
    private ChestBlockEntity exile$store(List<ChestBlockEntity> network, ItemStack load, BlockPos near, boolean whole) {
        var task = exile$task(Channel.LOGISTICS);
        if (task == null) return storage(network, load, near, whole);
        if (task.held() || !task.program().matches(load)) return null;
        return storage(network.stream().filter(c -> task.allowed().test(c.getBlockPos())).toList(), load, near, whole);
    }

    // An active-provider sweep normally borrows from other ports. Keep programmed bays independent.
    @Redirect(method = "robotFrom", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/projectreddog/minetorio/logistics/RoboportBlockEntity;takeRobot(Lnet/minecraft/world/item/Item;)Z"), require = 1)
    private boolean exile$borrow(RoboportBlockEntity other, Item item) {
        var peer = (FleetOrdersMixin) (Object) other;
        return exile$task(Channel.LOGISTICS) == null && peer.exile$task(Channel.LOGISTICS) == null && peer.takeRobot(item);
    }
}
