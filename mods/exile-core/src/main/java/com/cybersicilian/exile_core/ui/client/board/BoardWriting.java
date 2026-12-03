package com.cybersicilian.exile_core.ui.client.board;

import com.cybersicilian.exile_core.ui.board.BoardPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import org.lwjgl.glfw.GLFW;

/**
 * The pen on a board's plate: while it is down the keys write the search there, and the board keeps only the things
 * it finds as each letter goes down. Nothing is drawn on the screen; the words are on the board in the world, as on a
 * sign. Enter lifts the pen and keeps the search; Escape rubs it out. Backspace takes a letter, with Ctrl a word, and
 * Ctrl+V pastes.
 */
final class BoardWriting extends Screen {
    private final StoodBoard board;

    private BoardWriting(StoodBoard board) {
        super(Component.empty());
        this.board = board;
    }

    /** Puts the pen down on your own board's plate. */
    static void start(StoodBoard board) {
        board.writing = true;
        Minecraft.getInstance().setScreen(new BoardWriting(board));
    }

    /** Lifts the pen, if it is down. */
    static void stop() {
        if (Minecraft.getInstance().screen instanceof BoardWriting w) w.onClose();
    }

    @Override
    public void tick() {
        if (WorldBoards.up() != board) onClose();   // the board folded under the pen
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (!StringUtil.isAllowedChatCharacter(c)) return false;
        write(board.typed + c);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> onClose();
            case GLFW.GLFW_KEY_ESCAPE -> {
                write("");
                onClose();
            }
            case GLFW.GLFW_KEY_BACKSPACE -> write(hasControlDown() ? dropWord(board.typed) : dropLast(board.typed));
            default -> {
                if (!isPaste(key)) return false;
                write(board.typed + StringUtil.filterText(Minecraft.getInstance().keyboardHandler.getClipboard()));
            }
        }
        return true;
    }

    private void write(String words) {
        String w = words.length() > BoardPayloads.MOST_TYPED ? words.substring(0, BoardPayloads.MOST_TYPED) : words;
        if (!w.equals(board.typed)) board.search(w);
    }

    private static String dropLast(String s) { return s.isEmpty() ? s : s.substring(0, s.length() - 1); }

    private static String dropWord(String s) {
        String t = s.stripTrailing();
        int cut = t.lastIndexOf(' ');
        return cut < 0 ? "" : t.substring(0, cut + 1);
    }

    @Override
    public void onClose() {
        board.writing = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == this) mc.setScreen(null);
    }

    @Override
    public void removed() { board.writing = false; }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}

    @Override
    public Component getNarrationMessage() { return Component.literal(board.typed); }
}
