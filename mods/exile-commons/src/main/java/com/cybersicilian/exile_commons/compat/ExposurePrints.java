package com.cybersicilian.exile_commons.compat;

import com.cybersicilian.exile_commons.world.PhotoMarket;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ChartPerks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks;
import io.github.mortuusars.exposure.Exposure;
import io.github.mortuusars.exposure.neoforge.api.event.ModifyFrameExtraDataEvent;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import io.github.mortuusars.exposure.world.item.PhotographItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Only installed with Exposure. Record individual subjects before the film goes to the darkroom. */
final class ExposurePrints {
    private static final String BOSSES = "exile_commons:portraits";
    private ExposurePrints() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(ExposurePrints::portraits);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ExposurePrints::victory);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ExposurePrints::offer);
        NeoForge.EVENT_BUS.addListener(ExposurePrints::sight);
    }

    private static void portraits(ModifyFrameExtraDataEvent event) {
        if (event.getCameraHolderEntity() == null || event.getCameraHolderEntity().level().isClientSide) return;
        var subjects = new CompoundTag();
        for (var mob : event.getEntitiesInFrame())
            if (mob.getType().is(Tags.EntityTypes.BOSSES)) subjects.putBoolean(mob.getUUID().toString(),true);
        if (!subjects.isEmpty()) event.getData().put(BOSSES,subjects);
    }

    private static CompoundTag defeated(ServerPlayer p) {
        var data = p.getPersistentData();
        String root = Player.PERSISTED_NBT_TAG;
        if (!data.contains(root)) data.put(root,new CompoundTag());
        String key = BOSSES + "/" + Characters.id(p);
        var persisted = data.getCompound(root);
        if (!persisted.contains(key)) persisted.put(key,new CompoundTag());
        return persisted.getCompound(key);
    }

    private static void victory(LivingDeathEvent event) {
        var dead = event.getEntity();
        if (!dead.getType().is(Tags.EntityTypes.BOSSES)) return;
        var winner = event.getSource().getEntity() instanceof ServerPlayer p ? p : dead.getKillCredit();
        if (winner instanceof ServerPlayer p && NicheActs.real(p) && !p.isCreative())
            defeated(p).putBoolean(dead.getUUID().toString(),true);
    }

    static String claim(CompoundTag subjects, CompoundTag credit) {
        for (String id : subjects.getAllKeys()) if (subjects.getBoolean(id) && credit.getBoolean(id)) return id;
        return null;
    }

    private static void offer(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || p.isSpectator()
                || event.getHand()!=InteractionHand.MAIN_HAND || !p.isSecondaryUseActive()) return;
        ItemStack print = p.getMainHandItem();
        if (!(print.getItem() instanceof PhotographItem)) return;
        var frame = print.get(Exposure.DataComponents.PHOTOGRAPH_FRAME);
        if (frame == null || frame.identifier().isEmpty() || frame.isProjected()) return;
        if (event.getTarget() instanceof ServerPlayer friend && ExileSkills.has(p,OddJobsWaveNinePerks.POSTCARD)) {
            if (!Fellows.sameParty(p,friend) || friend == p || !NicheActs.real(friend) || !friend.isAlive() || friend.isSpectator()) return;
            if (!send(friend,print,frame)) {
                p.displayClientMessage(Component.literal("Your ally needs room for the print and a map covering its location."),true);
                return;
            }
        } else if (event.getTarget() instanceof TownspersonEntity buyer && ExileSkills.has(p,OddJobsWaveNinePerks.PHOTO_FINISH)) {
            var victories = defeated(p);
            String id = claim(frame.extraData().getCompound(BOSSES),victories);
            if (id == null || !PhotoMarket.sell(p,buyer,print)) return;
            victories.remove(id);
        } else return;
        Cue.done(p.serverLevel(),event.getTarget().blockPosition());
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static boolean send(ServerPlayer friend, ItemStack print, Frame frame) {
        var level = friend.serverLevel();
        var data = frame.getExtraDataForReading();
        var origin = data.get(Frame.POSITION);
        if (origin.isEmpty() || data.get(Frame.DIMENSION).filter(level.dimension().location()::equals).isEmpty()) return false;
        BlockPos pos = BlockPos.containing(origin.get());
        var inv = friend.getInventory();
        if (inv.getFreeSlot()<0 && inv.getSlotWithRemainingSpace(print)<0) return false;
        for (int i=0;i<inv.getContainerSize();i++) {
            var map = inv.getItem(i);
            if (!(map.getItem() instanceof MapItem)) continue;
            var sheet = MapItem.getSavedData(map,level);
            if (sheet == null || !ChartPerks.covers(sheet,level,pos)) continue;
            if (!inv.add(print.copyWithCount(1))) return false;
            print.shrink(1);
            String pin = "postcard/"+pos.asLong();
            MapItemSavedData.addTargetDecoration(map,pos,pin,MapDecorationTypes.RED_MARKER);
            sheet.addDecoration(MapDecorationTypes.RED_MARKER,level,pin,pos.getX(),pos.getZ(),180,Component.literal("Postcard"));
            Cue.mark(friend,pos);
            return true;
        }
        return false;
    }

    private static void sight(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount%12!=0 || !OddJobsWaveNinePerks.lensOpen(p)
                || !ExileSkills.has(p,OddJobsWaveNinePerks.LONG_LENS)) return;
        var level = p.serverLevel();
        var eye = p.getEyePosition();
        var end = eye.add(p.getLookAngle().scale(384));
        // Stop at the loaded frontier before clipping the sight line. No distant chunk requests.
        end = net.minecraft.world.level.BlockGetter.traverseBlocks(eye,end,level,
                (world,at) -> world.hasChunkAt(at) ? null : at.getCenter().subtract(p.getLookAngle().scale(1.75)),
                world -> eye.add(p.getLookAngle().scale(384)));
        var hit = level.clip(new ClipContext(eye,end,
                ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        if (hit.getType()!=HitResult.Type.BLOCK || !level.hasChunkAt(hit.getBlockPos())) return;
        var pos = hit.getBlockPos();
        var manager = level.structureManager();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var entry : manager.getAllStructuresAt(pos).entrySet()) {
            boolean loaded = true;
            for (long start : entry.getValue()) {
                if (!level.hasChunk(net.minecraft.world.level.ChunkPos.getX(start),net.minecraft.world.level.ChunkPos.getZ(start))) {
                    loaded = false;
                    break;
                }
            }
            if (!loaded) continue;
            var structure = entry.getKey();
            var key = registry.getKey(structure);
            if (key == null || !manager.getStructureAt(pos,structure).isValid()) continue;
            p.displayClientMessage(Component.translatableWithFallback(key.toLanguageKey("structure"),
                    key.getPath().replace('_',' ')),true);
            return;
        }
    }
}
