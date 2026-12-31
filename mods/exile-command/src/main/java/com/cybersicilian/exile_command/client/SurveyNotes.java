package com.cybersicilian.exile_command.client;

/** Short-lived directions to observed surfaces. The survey never estimates a harvest or a stock count. */
final class SurveyNotes {
    enum Side { LEFT, AHEAD, RIGHT, BEHIND, HERE }
    record Sighting(String name, Side side) {}
    record View(Sighting wood, Sighting stone) {
        static final View EMPTY = new View(null,null);
    }
    private record Seen(String name, long tick, double x, double y, double z) {
        boolean recent(long now, double px, double py, double pz) {
            double dx=x-px, dy=y-py, dz=z-pz;
            return now>=tick && now-tick<=200 && dx*dx+dy*dy+dz*dz<=RANGE*RANGE;
        }
        Sighting from(double px,double pz,float yaw) {
            var dx=x-px;
            var dz=z-pz;
            double rad=Math.toRadians(yaw);
            // Looking south (yaw zero), right is west. No absolute heading or position is exposed.
            double right=-dx*Math.cos(rad)-dz*Math.sin(rad);
            double forward=dz*Math.cos(rad)-dx*Math.sin(rad);
            var side=dx*dx+dz*dz<1 ? Side.HERE : Math.abs(right)>Math.abs(forward)
                    ? (right>0?Side.RIGHT:Side.LEFT) : (forward>=0?Side.AHEAD:Side.BEHIND);
            return new Sighting(name,side);
        }
    }

    static final int RANGE=24;
    private Seen wood, stone;
    private long last=-1;

    void clear() { last=-1; wood=stone=null; }
    boolean scan(long now) {
        if (now<last) clear();
        if (last>=0 && now-last<4) return false;
        last=now;
        return true;
    }
    void timber(String name,double x,double y,double z) { wood=new Seen(name,last,x,y,z); }
    void rock(double x,double y,double z) { stone=new Seen("",last,x,y,z); }
    View read(long now,double x,double y,double z,float yaw) {
        if (wood!=null && !wood.recent(now,x,y,z)) wood=null;
        if (stone!=null && !stone.recent(now,x,y,z)) stone=null;
        return new View(wood==null?null:wood.from(x,z,yaw),stone==null?null:stone.from(x,z,yaw));
    }
}
