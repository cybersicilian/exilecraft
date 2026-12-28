package com.cybersicilian.exile_wilderness.client.migrants;

import java.nio.ByteBuffer;

/** Unit mesh in flight coordinates. The last component is the wing joint weight. */
final class BirdShape {
    static final int QUADS = 6, STRIDE = 20, TRIANGLE_VERTICES = QUADS * 6;
    static final int INSTANCE_BYTES = 7 * Float.BYTES;
    static final int CAPACITY = 9 * 19; // 3x3 cells, at most 19 birds each

    private BirdShape() {}

    static void triangles(ByteBuffer out) {
        quad(out, 0x6B5F52, -.75f,-.05f,0,0, -.75f,.05f,0,0, .35f,.16f,0,0, .35f,-.16f,0,0);
        quad(out, 0x4A4038, .35f,-.07f,0,0, .35f,.07f,0,0, 1,.05f,.06f,0, 1,-.05f,.06f,0);
        for (int side : new int[]{-1,1}) {
            float root = side * .1f, joint = side * .6f, tip = side * 1.15f;
            quad(out, 0x7A6E60, .3f,root,.02f,0, -.2f,root,.02f,0, -.25f,joint,0,.5f, .3f,joint,0,.5f);
            quad(out, 0x4F463D, .3f,joint,0,.5f, -.25f,joint,0,.5f, -.25f,tip,0,1, -.05f,tip,0,1);
        }
    }

    private static void quad(ByteBuffer out, int rgb, float... corners) {
        for (int i : new int[]{0,1,2,2,3,0}) {
            for (int j = 0; j < 4; j++) out.putFloat(corners[i*4+j]);
            out.put((byte)(rgb >> 16)).put((byte)(rgb >> 8)).put((byte)rgb).put((byte)255);
        }
    }
}
