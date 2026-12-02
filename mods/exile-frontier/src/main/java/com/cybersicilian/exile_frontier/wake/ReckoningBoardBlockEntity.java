package com.cybersicilian.exile_frontier.wake;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the Reckoning Board shows: every rung of the {@link BossLadder} and whether its boss has fallen. Nothing is
 * saved; the server reads the world's boss flags every couple of seconds and sends the board to the clients that
 * see it only when a rung changes, so the tubes light the moment a boss falls.
 */
@KeepsState.Exempt("Saves nothing: it reads the world's boss flags.")
public class ReckoningBoardBlockEntity extends BlockEntity {
    static final int REFRESH = 40;

    /** One rung as the board shows it. */
    public record Shown(int act, ResourceLocation entity, boolean fallen) {
    }

    private List<Shown> rungs = List.of();

    public ReckoningBoardBlockEntity(BlockPos pos, BlockState state) {
        super(FrontierRegistries.RECKONING_BOARD_ENTITY.get(), pos, state);
    }

    public List<Shown> rungs() {
        return rungs;
    }

    /** How an act's tube is lit: 0 dark (no fallen boss or none on the board), 1 partly, 2 every rung fallen. */
    public int lit(int act) {
        int on = 0;
        int of = 0;
        for (Shown s : rungs) {
            if (s.act() == act) {
                of++;
                on += s.fallen() ? 1 : 0;
            }
        }
        return on == 0 ? 0 : on < of ? 1 : 2;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ReckoningBoardBlockEntity board) {
        if (level.getGameTime() % REFRESH != 0 || !(level instanceof ServerLevel server)) {
            return;
        }
        List<Shown> now = new ArrayList<>();
        for (BossLadder.Rung rung : BossLadder.rungs()) {
            now.add(new Shown(rung.act(), rung.entity(), BossLadder.fallen(server.getServer(), rung)));
        }
        if (!now.equals(board.rungs)) {
            board.rungs = List.copyOf(now);
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (Shown s : rungs) {
            CompoundTag t = new CompoundTag();
            t.putInt("act", s.act());
            t.putString("entity", s.entity().toString());
            t.putBoolean("fallen", s.fallen());
            list.add(t);
        }
        tag.put("rungs", list);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (!tag.contains("rungs", Tag.TAG_LIST)) {
            return; // the world save holds nothing; only the update tag carries rungs
        }
        List<Shown> read = new ArrayList<>();
        ListTag list = tag.getList("rungs", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(t.getString("entity"));
            if (id != null) {
                read.add(new Shown(t.getInt("act"), id, t.getBoolean("fallen")));
            }
        }
        rungs = List.copyOf(read);
    }
}
