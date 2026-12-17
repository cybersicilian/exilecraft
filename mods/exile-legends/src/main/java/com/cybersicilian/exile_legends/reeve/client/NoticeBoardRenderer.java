package com.cybersicilian.exile_legends.reeve.client;

import com.cybersicilian.exile.rules.ask.Stars;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_legends.reeve.BoardLayout;
import com.cybersicilian.exile_legends.reeve.NoticeBoardBlock;
import com.cybersicilian.exile_legends.reeve.NoticeBoardBlockEntity;
import com.cybersicilian.exile_legends.reeve.Poster;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws what is pinned on a notice board, on the cork itself: wanted posters with the beast's portrait or the outlaw's
 * face and the price, need posters with the goods and how many, and slips for townsfolk's notes, the builders' wants and
 * the town's news. The sheet pointed at lifts, and its full words are held up beside it, over the board's other half.
 * Papers: {@code tools/gui/notice_sheets.py}.
 */
final class NoticeBoardRenderer implements BlockEntityRenderer<NoticeBoardBlockEntity> {
    /** Beyond this the sheets are paper and pictures only; beyond {@link #FAR} the board is bare. */
    private static final double READ = 14, FAR = 48;
    /** Read by at least this light, so a board at night can still be made out up close. */
    private static final int LEAST_LIGHT = 8;
    private static final int INK = 0xFF2B1C12, FADED = 0xFF6B5237, RED = 0xFF8A1F1A, GREEN = 0xFF35602A, BRASS = 0xFF8A5A12;
    /** The reading sheet. */
    private static final int READ_W = 72, READ_H = 104;

    NoticeBoardRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(NoticeBoardBlockEntity board, float partial, PoseStack pose, MultiBufferSource buffers, int packed, int overlay) {
        if (board.posters().isEmpty() || board.getLevel() == null) return;
        BoardLayout.Size size = NoticeClient.size(board.getBlockState());
        Direction facing = board.getBlockState().getValue(NoticeBoardBlock.FACING);
        boolean big = size == BoardLayout.Size.BIG;
        int world = LevelRenderer.getLightColor(board.getLevel(), board.getBlockPos().relative(facing).above(big ? 1 : 0));
        int light = LightTexture.pack(Math.max(LEAST_LIGHT, LightTexture.block(world)), LightTexture.sky(world));
        Vec3 eye = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        boolean near = eye.distanceToSqr(Vec3.atCenterOf(board.getBlockPos())) < READ * READ;

        List<List<BoardLayout.Spot>> pages = NoticeClient.pages(board);
        int shown = NoticeClient.page(board, pages.size());
        List<BoardLayout.Spot> page = pages.get(shown);
        BoardLayout.Spot at = NoticeClient.pointed(board, page);

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(size.left, size.low + size.high() * size.unit, (big ? 1f : 0.5f) / 16 + 0.004f);
        pose.scale(size.unit, size.unit, size.unit);
        PosterPainter by = new PosterPainter(pose, buffers, light);
        for (BoardLayout.Spot spot : page) {
            Poster p = board.posters().get(spot.index());
            boolean lifted = at != null && at.index() == spot.index();
            int lie = (p.id() + p.title().getString()).hashCode();   // each sheet hangs a little askew, always the same way
            pose.pushPose();
            pose.translate(spot.x() + spot.w() / 2, -spot.y() - spot.h() / 2, lifted ? 2.5f : 0);
            if (lifted) pose.scale(1.06f, 1.06f, 1);
            else pose.mulPose(Axis.ZP.rotationDegrees((Math.floorMod(lie, 9) - 4) * 0.5f));
            pose.translate(-spot.w() / 2, spot.h() / 2, 0);
            if (p.kind().tall) tall(by, p, near);
            else slip(by, p, near, lie);
            pose.popPose();
        }
        if (pages.size() > 1 && near) {
            by.line(Component.literal(shown + 1 + " / " + pages.size()), size.wide() / 2f - 12, size.high() + 1.5f, 2.6f, 24, 5, 0xFFE8CC80);
        }
        if (at != null) reading(by, board.posters().get(at.index()), at, size);
        pose.popPose();
    }

    /** A poster: its heading, its picture, its few large words, and the price or the count under them. */
    private static void tall(PosterPainter by, Poster p, boolean near) {
        int look = switch (p.kind()) {
            case WANTED, HUNT -> 0;
            case RELIEF -> 80;
            default -> 40;
        };
        by.piece(0, 0, 0, BoardLayout.SHEET_W, BoardLayout.TALL_H, look, 0);
        by.piece(16.5f, -0.5f, 0.6f, 5, 5, p.kind() == Poster.Kind.WANTED ? 166 : 160, 16);
        picture(by, p, 6, 14, 0.5f, 26, 23);
        seal(by, p, 27, 46);
        if (!near) return;
        by.line(p.kind().heading(), 4, 5.5f, 0.3f, 30, 7, p.kind() == Poster.Kind.NEED ? INK : RED);
        by.line(what(p), 4, 38.5f, 0.3f, 30, 6, INK);
        if (p.pay() > 0) by.line(Component.literal(Coins.format(p.pay())), 4, 46, 0.3f, sealed(p) ? 22 : 30, 6, BRASS);
        else if (p.stars() == 0 && !p.by().getString().isEmpty()) by.line(p.by(), 4, 46.5f, 0.3f, sealed(p) ? 22 : 30, 5, FADED);
    }

    /** A slip: the goods on the left, the words beside them, the writer's face in the corner. */
    private static void slip(PosterPainter by, Poster p, boolean near, int lie) {
        by.piece(0, 0, 0, BoardLayout.SHEET_W, BoardLayout.SLIP_H, Math.floorMod(lie >> 4, 3) * 40, 60);
        by.piece(16.5f, -0.5f, 0.6f, 5, 5, 160 + Math.floorMod(lie >> 8, 2) * 6, 16);
        by.item(p.icon(), 8.5f, 15, 0.5f, 11);
        by.item(p.face(), 31.5f, 21, 0.5f, 7);
        seal(by, p, 27, 14);
        if (!near) return;
        if (p.kind() == Poster.Kind.NOTICE) {
            by.words(p.title(), 15, 8, 0.3f, 20, 16, 0.6f, INK);
            return;
        }
        by.line(p.kind() == Poster.Kind.TALE ? p.title() : p.kind().heading(), 4, 4.5f, 0.3f, 30, 4.5f, FADED);
        by.words(what(p), 15, 10, 0.3f, 20, 8, 0.45f, INK);
        if (p.pay() > 0) by.line(Component.literal(Coins.format(p.pay())), 14, 19.5f, 0.3f, p.face().isEmpty() ? 20 : 13, 5, BRASS);
    }

    /** The sheet pointed at, held up large over the board's other half with all its words. */
    private static void reading(PosterPainter by, Poster p, BoardLayout.Spot at, BoardLayout.Size size) {
        float middle = size.wide() / 2f;
        boolean onLeft = at.x() + at.w() / 2 < middle;
        float x = size == BoardLayout.Size.SMALL ? size.wide() + 6 : onLeft ? size.wide() - READ_W - 4 : 4;
        float y = (size.high() - READ_H) / 2f;
        float z = 8;
        boolean alarm = p.kind() == Poster.Kind.WANTED || p.kind() == Poster.Kind.HUNT || p.kind() == Poster.Kind.RELIEF;
        by.piece(x, y, z, READ_W, READ_H, alarm ? 76 : 0, 92);
        by.line(p.kind().heading(), x + 8, y + 5, z + 0.3f, READ_W - 16, 8, alarm ? RED : INK);
        picture(by, p, x + 20, y + 15, z + 0.5f, 32, 26);
        if (!p.creature().isEmpty() || !p.icon().isEmpty()) by.item(p.face(), x + READ_W - 13, y + 33, z + 0.5f, 12);
        by.line(what(p), x + 6, y + 43, z + 0.3f, READ_W - 12, 7, INK);
        by.words(p.body(), x + 6, y + 52, z + 0.3f, READ_W - 12, 27, 0.5f, INK);
        if (!p.by().getString().isEmpty()) by.line(p.by(), x + 16, y + 80, z + 0.3f, READ_W - 32, 4.5f, FADED);
        MutableComponent foot = Component.empty();
        if (p.pay() > 0) foot.append(Coins.format(p.pay()));
        if (p.stars() > 0) foot.append(p.pay() > 0 ? "  " : "").append(Stars.glyphs(p.stars()));
        by.line(foot, x + 8, y + 85.5f, z + 0.3f, READ_W - 16, 6, BRASS);
        by.line(p.hint(), x + 6, y + 93, z + 0.3f, READ_W - 12, 5.5f, p.ready() ? GREEN : FADED);
    }

    /** The creature's portrait, else the wanted face, else the goods, in a box. */
    private static void picture(PosterPainter by, Poster p, float x, float y, float z, float w, float h) {
        if (by.portrait(p.creature(), x, y, z, w, h)) return;
        boolean face = p.icon().isEmpty();
        by.item(face ? p.face() : p.icon(), x + w / 2, y + h / 2, z, Math.min(w, h) * (face ? 0.95f : 0.8f));
    }

    /** Wax on a sheet that is the reader's: red once taken on, green when they can hand it in. */
    private static void seal(PosterPainter by, Poster p, float x, float y) {
        if (sealed(p)) by.piece(x, y, 0.7f, 9, 9, p.ready() ? 170 : 160, 0);
    }

    private static boolean sealed(Poster p) {
        return p.taken() || p.ready();
    }

    /** "24 × Oak Planks", or the name alone when there is nothing to count. */
    private static Component what(Poster p) {
        return p.count() > 1 ? Component.translatable("exile_legends.poster.count", p.count(), p.title()) : p.title();
    }

    @Override
    public AABB getRenderBoundingBox(NoticeBoardBlockEntity board) {
        return new AABB(board.getBlockPos()).inflate(2, 0, 2).expandTowards(0, 2, 0);
    }

    @Override
    public int getViewDistance() {
        return Mth.floor(FAR);
    }
}
