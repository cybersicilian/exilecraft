//! The standard packs' vectors in one place: natively, [`digests`] (and `cargo run --example digests`); as a
//! WebAssembly module, `annal_pack_digest`, which `jvm/packs.sh` runs inside the JVM and compares. A pack passes its
//! vectors when the text matches its committed `vectors.txt` (each pack's own test) and the digest is the same from
//! both builds (tier-4 law: each pack passes its vectors natively and as WebAssembly).
#![cfg_attr(target_arch = "wasm32", allow(unsafe_code))]
#![cfg_attr(not(target_arch = "wasm32"), forbid(unsafe_code))]

use annal_det::Hash;

/// The packs, in dependency order, by the number the module takes.
pub const PACKS: [&str; 12] = ["geo", "ecology", "demography", "culture", "faith-tales", "artifacts", "economy", "kin-polity", "conflict", "sifting", "deeds", "building"];

/// Pack `n`'s vectors digest, or `None` past the last pack.
pub fn digest(n: u32) -> Option<Hash> {
    Some(match n {
        0 => annal_std_geo::vectors_digest(),
        1 => annal_std_ecology::vectors_digest(),
        2 => annal_std_demography::vectors_digest(),
        3 => annal_std_culture::vectors_digest(),
        4 => annal_std_faith_tales::vectors_digest(),
        5 => annal_std_artifacts::vectors_digest(),
        6 => annal_std_economy::vectors_digest(),
        7 => annal_std_kin_polity::vectors_digest(),
        8 => annal_std_conflict::vectors_digest(),
        9 => annal_std_sifting::vectors_digest(),
        10 => annal_std_deeds::vectors_digest(),
        11 => annal_std_building::vectors_digest(),
        _ => return None,
    })
}

/// Every pack's name and digest, one line each.
pub fn digests() -> String {
    PACKS.iter().enumerate().map(|(n, name)| format!("{name} {}\n", digest(n as u32).expect("a pack").hex())).collect()
}

#[cfg(target_arch = "wasm32")]
mod wasm {
    /// A buffer of `len` bytes for the host; never freed.
    #[unsafe(no_mangle)]
    pub extern "C" fn annal_alloc(len: u32) -> u32 {
        let mut buf = Vec::<u8>::with_capacity(len as usize);
        let at = buf.as_mut_ptr();
        std::mem::forget(buf);
        at as u32
    }

    /// Writes pack `n`'s 32-byte vectors digest at `out` (from `annal_alloc(32)`). Returns 0, or 1 past the last pack.
    #[unsafe(no_mangle)]
    pub extern "C" fn annal_pack_digest(n: u32, out: u32) -> u32 {
        let Some(hash) = super::digest(n) else { return 1 };
        // SAFETY: `out` came from `annal_alloc(32)`, so 32 bytes there belong to the caller.
        unsafe { std::ptr::copy_nonoverlapping(hash.0.as_ptr(), out as *mut u8, 32) };
        0
    }
}
