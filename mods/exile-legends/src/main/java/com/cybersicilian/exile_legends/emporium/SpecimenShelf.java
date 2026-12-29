package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile.rules.implant.LimbState.Kind;
import com.cybersicilian.exile.rules.implant.LimbState.Trait;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Shared by all visits. Server thread only. The donor key is private, even on the label. */
final class SpecimenShelf {
    private static final int PER_SIDE = 4;
    private final List<Jar> stock = new ArrayList<>();

    record Jar(UUID id, UUID donor, BodyPart part, Kind tissue, String species, Trait trait) {
        Jar {
            if (!tissue.fits(part) || tissue.powered() || tissue==Kind.MISSING)
                throw new IllegalArgumentException("Invalid specimen");
        }
        String number() { return id.toString().substring(0,5).toUpperCase(java.util.Locale.ROOT); }
        Kind fitting(UUID buyer) {
            return tissue==Kind.FLESH && trait==Trait.PLAIN && !donor.equals(buyer) ? Kind.nativeGraft(part,species) : tissue;
        }
        Trait inherited(UUID buyer) {
            if (trait!=Trait.PLAIN || donor.equals(buyer)) return trait;
            // A native specimen expresses a latent quality in a new host. Same jar, same quality.
            var all = Trait.values();
            return all[1+Math.floorMod(id.hashCode(),all.length-1)];
        }
        String label(UUID buyer) {
            if (donor.equals(buyer)) return "Your Own " + MeatTreatment.Surgery.side(part);
            Kind kind = fitting(buyer);
            return inherited(buyer).describe(kind.graft() ? kind.label(part) : MeatTreatment.Surgery.side(part));
        }
    }

    List<Jar> forPart(BodyPart part) {
        return stock.stream().filter(j -> j.part()==part).toList();
    }

    private void shelve(Jar jar) {
        var jars = forPart(jar.part());
        if (jars.size()>=PER_SIDE) stock.remove(jars.getFirst());
        stock.add(jar);
    }

    /** Check the exact quoted jar before the operation can charge. Only explicit amputations go on sale. */
    boolean exchange(UUID patient, String species, LimbState.Change change, Jar jar, BooleanSupplier operate) {
        if (jar!=null && (jar.part()!=change.part() || jar.fitting(patient)!=change.after() || jar.inherited(patient)!=change.next() || !stock.contains(jar)))
            return false;
        if (!operate.getAsBoolean()) return false;
        if (jar!=null) stock.remove(jar);
        if (change.after()==Kind.MISSING && (change.before()==Kind.FLESH || change.before().graft()))
            shelve(new Jar(UUID.randomUUID(),patient,change.part(),change.before(),species,change.prior()));
        return true;
    }

    ListTag save() {
        var list = new ListTag();
        for (var jar : stock) {
            var tag = new CompoundTag();
            tag.putUUID("lot",jar.id());
            tag.putUUID("donor",jar.donor());
            tag.putString("part",jar.part().id());
            tag.putString("tissue",jar.tissue().name());
            tag.putString("species",jar.species());
            tag.putString("trait",jar.trait().name());
            list.add(tag);
        }
        return list;
    }

    void load(ListTag list) {
        stock.clear();
        var seen = new java.util.HashSet<UUID>();
        for (int i=0;i<list.size();i++) {
            var tag = list.getCompound(i);
            var part = BodyPart.byId(tag.getString("part"));
            if (part.isEmpty() || !tag.hasUUID("lot") || !tag.hasUUID("donor")) continue;
            try {
                var jar = new Jar(tag.getUUID("lot"),tag.getUUID("donor"),part.get(),
                        Kind.valueOf(tag.getString("tissue")),tag.getString("species"),tag.contains("trait") ? Trait.valueOf(tag.getString("trait")) : Trait.PLAIN);
                if (seen.add(jar.id())) shelve(jar);
            } catch (IllegalArgumentException invalid) {
                // Unknown or incompatible tissue cannot be sold.
            }
        }
    }
}
