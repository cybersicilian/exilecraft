package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.DistrictNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StringUtil;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The roster and town ledger share an inline editor. */
final class ZoneLabel {
    private static final int NAME_MAX = 32;
    private int renaming = -1;
    private final StringBuilder draft = new StringBuilder();
    private java.util.UUID town;
    private String before;

    void start(DistrictTray.Shown d) {
        if (typing()) finish(false);
        renaming = d.view().id();
        town = DistrictTray.town();
        before = d.view().name();
        draft.append(before);
    }

    boolean editing(DistrictTray.Shown d) {
        return d.view().id() == renaming && DistrictTray.town().equals(town);
    }

    String name(DistrictTray.Shown d) { return editing(d) ? draft + "_" : d.view().name(); }

    void cancel() { if (typing()) finish(false); }

    boolean typing() {
        return renaming != -1;
    }

    boolean key(int key) {
        if (renaming == -1) return false;
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> finish(true);
            case GLFW.GLFW_KEY_ESCAPE -> finish(false);
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (!draft.isEmpty()) draft.setLength(draft.length() - 1);
            }
            default -> {
            }
        }
        return true;
    }

    boolean typed(char c) {
        if (renaming == -1) return false;
        if (StringUtil.isAllowedChatCharacter(c) && draft.length() < NAME_MAX) draft.append(c);
        return true;
    }

    private void finish(boolean keep) {
        String name = draft.toString().strip();
        if (keep && !name.isEmpty() && !name.equals(before) && Minecraft.getInstance().getConnection() != null
                && DistrictTray.book().stream().anyMatch(d -> editing(d) && d.view().name().equals(before))) {
            PacketDistributor.sendToServer(new DistrictNetwork.Rename(renaming, name));
        }
        renaming = -1;
        draft.setLength(0);
    }
}
