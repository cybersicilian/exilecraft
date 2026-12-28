package com.cybersicilian.exile_core.ledger.client;

import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/** Exercise the journal's real input and tick path without initializing Minecraft or a renderer. */
public final class LedgerFilmCheck {
    private static final class Demo implements LedgerFilm.Clip {
        int time, index, releases;
        public String title() { return "Demo"; }
        public int position() { return time; }
        public int duration() { return 3; }
        public boolean finished() { return time >= duration(); }
        public void advance() { time++; }
        public void restart() { time = 0; }
        public void render(GuiGraphics g, int w, int h, float partial) { throw new AssertionError("GPU access"); }
        public int number() { return index + 1; }
        public int count() { return 2; }
        public void change(int delta) { index = Math.floorMod(index + delta, count()); restart(); }
        public void release() { releases++; }
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("unexpected playback state");
    }

    public static void main(String[] args) {
        Demo demo = new Demo();
        int[] loads = {0}, returns = {0};
        var request = LedgerFilm.Request.chapter("create.ponder.analog_lever");
        var film = new LedgerFilm(key -> {
            check(key.equals(request));
            return ++loads[0] == 1 ? null : demo;
        }, request, () -> returns[0]++);
        film.tick();
        check(demo.time == 0);
        film.tick();
        check(demo.time == 1);
        film.key(GLFW.GLFW_KEY_SPACE);
        film.tick();
        check(demo.time == 1);
        film.key(GLFW.GLFW_KEY_ENTER);
        for (int i = 0; i < 5; i++) film.tick();
        check(demo.time == 3 && loads[0] == 2);
        film.key(GLFW.GLFW_KEY_SPACE);
        check(demo.time == 0);
        film.tick();
        film.key(GLFW.GLFW_KEY_RIGHT);
        check(demo.time == 0 && demo.number() == 2);
        film.key(GLFW.GLFW_KEY_LEFT);
        check(demo.number() == 1);
        film.tick();
        film.key(GLFW.GLFW_KEY_R);
        check(demo.time == 0);
        film.key(GLFW.GLFW_KEY_ESCAPE);
        film.release();
        film.release();
        check(returns[0] == 1 && demo.releases == 1);
        System.out.println("Deferred lookup, pause, resume, finish, replay, station selection, back and release passed");
    }
}
