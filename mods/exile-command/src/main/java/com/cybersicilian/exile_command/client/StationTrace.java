package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_command.net.TownView.Room;
import com.cybersicilian.exile_command.net.TownView.Station;
import net.minecraft.core.BlockPos;

/** The last readout links an entity to a station. A profession alone never locates anyone. */
record StationTrace(Station station, Room room) {
    static StationTrace at(TownView view,int entity) {
        return view==null ? null : at(view.stations(),view.rooms(),entity);
    }

    static StationTrace at(java.util.List<Station> stations,java.util.List<Room> rooms,int entity) {
        if (entity<0) return null;
        Station held=null;
        for (Station row:stations) if (row.hand()==entity) {
            if (held!=null || row.state()==TownView.State.IDLE) return null;
            held=row;
        }
        if (held==null) return null;
        for (Station row:stations) if (row!=held && row.at().equals(held.at())) return null;
        Room place=null;
        for (Room r:rooms) if (inside(r,held.at())) {
            if (place!=null || r.type().isBlank() || r.type().equals("unknown") || r.freeBed()) return null;
            place=r;
        }
        return place==null ? null : new StationTrace(held,place);
    }

    private static boolean inside(Room room,BlockPos p) {
        var a=room.min();
        var b=room.max();
        return a.getX()<=p.getX() && p.getX()<=b.getX() && a.getY()<=p.getY() && p.getY()<=b.getY()
                && a.getZ()<=p.getZ() && p.getZ()<=b.getZ();
    }
    boolean shortOnInputs() { return station.state()==TownView.State.SHORT; }
}
