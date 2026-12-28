package com.cybersicilian.exile_core.ledger.client;

/** Page coordinates only. Never changes the selected grid layer, placement or construction order. */
final class BlueprintCamera {
    static final float ISO_TILT = (float) Math.toDegrees(Math.asin(1 / Math.sqrt(3)));
    private enum Drag { ORBIT, PAN, CUT }
    private Drag drag;
    private double lastX, lastY;
    private int left, top, width, height;
    private final int layers;
    private int visible;
    private float yaw, tilt, zoom, panX, panY;

    BlueprintCamera(int layers) {
        this.layers = layers;
        reset();
    }

    void reset() {
        cancel();
        yaw = -45;
        tilt = ISO_TILT;
        zoom = 1;
        panX = panY = 0;
        visible = layers;
    }

    void layout(int x, int y, int w, int h) {
        left = x;
        top = y;
        width = w;
        height = h;
        boundPan();
    }

    float yaw() { return yaw; }
    float tilt() { return tilt; }
    float zoom() { return zoom; }
    float centerX() { return left + width * .5f + panX; }
    float centerY() { return top + height * .5f + panY; }
    int visible() { return visible; }
    int trackLeft() { return left + 128; }
    int trackRight() { return left + width - 70; }
    int trackY() { return top - 17; }
    int thumb() {
        return layers == 1 ? trackRight() : trackLeft() + Math.round((visible - 1f) / (layers - 1) * (trackRight() - trackLeft()));
    }

    void rotate(float degrees) { yaw = (yaw + degrees) % 360; }
    void step(int by) { visible = Math.clamp(visible + by, 1, layers); }
    boolean dragging() { return drag != null; }
    void cancel() { drag = null; }

    private boolean over(double x, double y) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private void scrub(double x) {
        double t = Math.clamp((x - trackLeft()) / (trackRight() - trackLeft()), 0, 1);
        visible = 1 + (int) Math.round(t * (layers - 1));
    }

    boolean press(double x, double y, int button) {
        cancel();
        if (button == 0 && layers > 1 && trackRight() > trackLeft() && x >= trackLeft() && x <= trackRight()
                && y >= trackY() && y < trackY() + 13) {
            drag = Drag.CUT;
            scrub(x);
        } else if (over(x, y) && (button == 0 || button == 1)) {
            drag = button == 0 ? Drag.ORBIT : Drag.PAN;
        } else return false;
        lastX = x;
        lastY = y;
        return true;
    }

    private boolean held(int button) { return drag != null && button == (drag == Drag.PAN ? 1 : 0); }

    boolean move(double x, double y, int button) {
        if (!held(button)) return false;
        float dx = (float) (x - lastX), dy = (float) (y - lastY);
        lastX = x;
        lastY = y;
        switch (drag) {
            case CUT -> scrub(x);
            case ORBIT -> {
                rotate(dx * 240f / width);
                tilt = Math.clamp(tilt + dy * 100f / height, 5f, 89f);
            }
            case PAN -> {
                panX += dx;
                panY += dy;
                boundPan();
            }
        }
        return true;
    }

    boolean release(int button) {
        if (!held(button)) return false;
        cancel();
        return true;
    }

    boolean scroll(double x, double y, double delta, boolean peel) {
        if (delta == 0 || !Double.isFinite(delta) || !over(x, y)) return false;
        if (peel) {
            step((int) Math.signum(delta));
            return true;
        }
        // Hold the point under the cursor still as the model grows around it.
        float next = Math.clamp(zoom * (float) Math.pow(1.18, delta), .5f, 8f);
        float change = 1 - next / zoom;
        panX += (float) (x - centerX()) * change;
        panY += (float) (y - centerY()) * change;
        zoom = next;
        boundPan();
        return true;
    }

    private void boundPan() {
        float limit = Math.max(0, zoom - 1) * .5f;
        panX = Math.clamp(panX, -width * limit, width * limit);
        panY = Math.clamp(panY, -height * limit, height * limit);
    }
}
