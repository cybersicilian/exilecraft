package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.PanelHost.Input;
import com.cybersicilian.exile_core.wiring.WireSignals;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** An unloaded signal panel is different from a removed one. Keep only the
 * positions of paid inputs, per dimension. Never persist a reading, a loaded
 * block entity, or a change to a native machine's own run or pulse setting. */
final class NativeSignals extends SavedData {
    private static final Factory<NativeSignals> FACTORY=new Factory<>(NativeSignals::new, NativeSignals::load);
    private final Map<BlockPos,Set<BlockPos>> cells=new HashMap<>();

    private static NativeSignals get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY,"exile_core_native_signals");
    }

    /** Called after a physical refit or break and on load, never on unload. */
    static void refit(FormedPartBlockEntity part) {
        if (part.nativeDesign().isEmpty() || !(part.getLevel() instanceof ServerLevel level)) return;
        var root=part.masterPos();
        var at=part.getBlockPos();
        if (ServicePosts.is(part)) return;
        var index=get(level);
        if (part.fitted() && MachineFrame.staged(part.getBlockState())
                && part.rack().faces().stream().anyMatch(f->part.rack().role(f)==Role.SIGNAL)) {
            if (index.cells.computeIfAbsent(root.immutable(),k->new HashSet<>()).add(at.immutable())) index.setDirty();
        } else {
            var members=index.cells.get(root);
            if (members!=null && members.remove(at)) {
                if (members.isEmpty()) index.cells.remove(root);
                index.setDirty();
            }
        }
    }

    static void describe(net.minecraft.server.level.ServerPlayer player,NativeAccess link) {
        var level=player.serverLevel();
        if (link.level()!=level || !link.open() || link.role()!=Role.SIGNAL || link.design().service()) return;
        var value=WireSignals.measure(level,link.part().getBlockPos(),link.face());
        String scope=switch (link.design().drawing().block()) {
            case "celestech:launch_platform" -> "Crane assembly only";
            case "celestech:rocket_shipyard" -> "Fabrication";
            case "celestech:supernova_chamber" -> "Charge only";
            default -> "Work";
        };
        String status=switch (read(level,link.root())) {
            case HIGH -> "✓ Input permits work";
            case LOW -> "○ Waiting for signal";
            case LEGACY, UNAVAILABLE -> "× Check fitting and wire";
        };
        String strength=value.isPresent()?Integer.toString(value.getAsInt()):"—";
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                scope+"  •  "+strength+"/15  •  "+status+"  •  Native stops take priority"),true);
    }

    static Input read(ServerLevel level,BlockPos root) {
        if (!level.getServer().isSameThread()) return Input.UNAVAILABLE;
        var installed=get(level).cells.get(root);
        if (installed==null) return Input.LEGACY;
        if (!level.hasChunkAt(root) || !level.shouldTickBlocksAt(root)) return Input.UNAVAILABLE;
        var owner=level.getBlockEntity(root);
        NativeFrames.Layout layout=null;
        boolean high=false;
        for (var at:installed) {
            if (!level.hasChunkAt(at) || !level.shouldTickBlocksAt(at)
                    || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || part.isRemoved() || !part.fitted() || !MachineFrame.staged(part.getBlockState())
                    || !part.masterPos().equals(root)) return Input.UNAVAILABLE;
            if (layout==null) {
                layout=NativeFrames.get(part.nativeDesign());
                if (layout==null || !layout.owner(owner) || !layout.fits(level,root)) return Input.UNAVAILABLE;
            }
            if (!layout.key().equals(part.nativeDesign())) return Input.UNAVAILABLE;
            boolean found=false;
            for (var face:part.rack().faces()) {
                if (part.rack().role(face)!=Role.SIGNAL) continue;
                var adjacent=at.relative(face);
                if (!layout.allows(at.subtract(root),face,Role.SIGNAL)
                        || !level.hasChunkAt(adjacent) || !level.shouldTickBlocksAt(adjacent)) return Input.UNAVAILABLE;
                found=true;
                var measured=WireSignals.measure(level,at,face);
                if (measured.isEmpty()) return Input.UNAVAILABLE;
                high|=measured.getAsInt()>0;
            }
            // Even a high input cannot clear another missing part of this survey.
            if (!found) return Input.UNAVAILABLE;
        }
        return high ? Input.HIGH : Input.LOW;
    }

    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries) {
        var rows=new ListTag();
        cells.forEach((root,points)->{
            var row=new CompoundTag();
            row.putLong("root",root.asLong());
            row.putLongArray("panels",points.stream().mapToLong(BlockPos::asLong).sorted().toArray());
            rows.add(row);
        });
        tag.put("inputs",rows);
        return tag;
    }

    private static NativeSignals load(CompoundTag tag,HolderLookup.Provider registries) {
        var index=new NativeSignals();
        var rows=tag.getList("inputs",Tag.TAG_COMPOUND);
        for (int i=0;i<rows.size();i++) {
            var row=rows.getCompound(i);
            var root=BlockPos.of(row.getLong("root"));
            for (long point:row.getLongArray("panels"))
                index.cells.computeIfAbsent(root,k->new HashSet<>()).add(BlockPos.of(point));
        }
        return index;
    }
}
