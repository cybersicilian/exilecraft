package com.cybersicilian.exile_legends.reeve.client;

import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import com.cybersicilian.exile_legends.reeve.BoardLayout;
import com.cybersicilian.exile_legends.reeve.BoardPart;
import com.cybersicilian.exile_legends.reeve.NoticeBoardBlock;
import com.cybersicilian.exile_legends.reeve.NoticeBoardBlockEntity;
import com.cybersicilian.exile_legends.reeve.NoticePayloads;
import com.cybersicilian.exile_legends.reeve.Poster;
import com.cybersicilian.exile_legends.reeve.ReeveInit;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client side of the notice board: keeps what the server pins up, knows which sheet the player points at, sends what
 * they use, and turns the pages with the wheel. The census board's cards still stand on their rack ({@link NoticeRack}).
 */
public final class NoticeClient {
    private NoticeClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(ReeveInit.NOTICE_BOARD_ENTITY.get(), NoticeBoardRenderer::new));
        NeoForge.EVENT_BUS.addListener(NoticeClient::wheel);
        NeoForge.EVENT_BUS.addListener(NoticeClient::outline);
    }

    /** The census board: its cards on the rack. */
    public static void open(NoticePayloads.View msg) {
        if (WorldBoards.at(msg.pos()) instanceof NoticeRack open && open.refresh(msg)) return;
        WorldBoards.open(new NoticeRack(msg));
    }

    /** The sheets have come for the board at their foot. */
    public static void pin(NoticePayloads.Pinned msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getBlockEntity(msg.pos()) instanceof NoticeBoardBlockEntity board)) return;
        boolean first = board.posters().isEmpty();
        board.pin(msg.posters());
        // a board from before it had a block entity is drawn once its chunk section is built again
        if (first) mc.level.sendBlockUpdated(msg.pos(), board.getBlockState(), board.getBlockState(), Block.UPDATE_IMMEDIATE);
    }

    static BoardLayout.Size size(BlockState state) {
        return state.getValue(NoticeBoardBlock.PART).big() ? BoardLayout.Size.BIG : BoardLayout.Size.SMALL;
    }

    static List<List<BoardLayout.Spot>> pages(NoticeBoardBlockEntity board) {
        return BoardLayout.pages(board.posters().stream().map(p -> p.kind().tall).toList(), size(board.getBlockState()));
    }

    /** The page shown: the one turned to, or the last there is. */
    static int page(NoticeBoardBlockEntity board, int pages) {
        return Mth.clamp(board.page, 0, pages - 1);
    }

    /** The board whose face the player points at now, or null. */
    @Nullable
    private static NoticeBoardBlockEntity aimed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit)) return null;
        BlockState s = mc.level.getBlockState(hit.getBlockPos());
        if (!s.is(ReeveInit.NOTICE_BOARD.get()) || hit.getDirection() != s.getValue(NoticeBoardBlock.FACING)) return null;
        return mc.level.getBlockEntity(NoticeBoardBlock.foot(s, hit.getBlockPos())) instanceof NoticeBoardBlockEntity b ? b : null;
    }

    /** The sheet of {@code board} the player points at, or null. */
    @Nullable
    static BoardLayout.Spot pointed(NoticeBoardBlockEntity board, List<BoardLayout.Spot> page) {
        if (aimed() != board) return null;
        BlockState s = board.getBlockState();
        BoardLayout.Size size = size(s);
        Direction right = s.getValue(NoticeBoardBlock.FACING).getCounterClockWise();
        Vec3 at = Minecraft.getInstance().hitResult.getLocation().subtract(Vec3.atBottomCenterOf(board.getBlockPos()));
        float along = (float) (at.x * right.getStepX() + at.z * right.getStepZ());
        return BoardLayout.at(page, (along - size.left) / size.unit, size.high() - ((float) at.y - size.low) / size.unit).orElse(null);
    }

    /** The board at {@code foot} used: the sheet pointed at, else the board itself with the goods in hand, else the next page. */
    public static void use(BlockPos foot, Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (player != mc.player || !(mc.level.getBlockEntity(foot) instanceof NoticeBoardBlockEntity board)) return;
        List<List<BoardLayout.Spot>> pages = pages(board);
        BoardLayout.Spot spot = pointed(board, pages.get(page(board, pages.size())));
        if (spot != null) {
            Poster p = board.posters().get(spot.index());
            // carrying what it asks hands it in; crouching instead only takes it on
            boolean secondary = player.isSecondaryUseActive();
            boolean deliver = NoticePayloads.transfer(p.id(), p.ready(), secondary, p.ready() != secondary);
            if (!p.id().isEmpty()) PacketDistributor.sendToServer(new NoticePayloads.Pick(foot, p.id(), deliver));
        } else if (!player.getMainHandItem().isEmpty()) {
            PacketDistributor.sendToServer(new NoticePayloads.Pick(foot, "", false));
        } else if (player.isShiftKeyDown()) {
            PacketDistributor.sendToServer(new NoticePayloads.Pick(foot,
                    com.cybersicilian.exile_legends.reeve.NoticeBoard.REGISTER, false));
        } else {
            turn(board, pages.size(), 1);
        }
    }

    private static void wheel(InputEvent.MouseScrollingEvent e) {
        if (Minecraft.getInstance().screen != null || e.getScrollDeltaY() == 0) return;
        NoticeBoardBlockEntity board = aimed();
        if (board == null) return;
        int pages = pages(board).size();
        if (pages < 2) return;
        e.setCanceled(true);
        turn(board, pages, e.getScrollDeltaY() > 0 ? -1 : 1);
    }

    private static void turn(NoticeBoardBlockEntity board, int pages, int by) {
        if (pages < 2) return;
        board.page = Math.floorMod(page(board, pages) + by, pages);
        Player player = Minecraft.getInstance().player;
        if (player != null) player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.4f, 1f);
    }

    /** No wire box round one ninth of the board: the sheet pointed at lifts instead. */
    private static void outline(RenderHighlightEvent.Block e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        BlockState s = mc.level.getBlockState(e.getTarget().getBlockPos());
        if (s.is(ReeveInit.NOTICE_BOARD.get()) && s.getValue(NoticeBoardBlock.PART) != BoardPart.SINGLE) e.setCanceled(true);
    }
}
