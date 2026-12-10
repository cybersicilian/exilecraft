//! The tier 1 fixture as a WebAssembly module, so the JVM (through Chicory) can run the same code the native build
//! runs and compare bytes. Empty on every other target.
#![cfg(target_arch = "wasm32")]

use annal_store::fixture;

/// A buffer of `len` bytes in the module's memory, for the host to read results from. Never freed: the harness
/// asks for a handful.
#[unsafe(no_mangle)]
pub extern "C" fn annal_alloc(len: u32) -> u32 {
    let mut buf = Vec::<u8>::with_capacity(len as usize);
    let at = buf.as_mut_ptr();
    std::mem::forget(buf);
    at as u32
}

/// Runs the fixture and writes its 32-byte digest at `out`. Returns 0, or 1 if the store refused.
#[unsafe(no_mangle)]
pub extern "C" fn annal_fixture(seed: u64, events: u64, seal_every: u64, out: u32) -> u32 {
    match fixture::run(seed, events, seal_every) {
        Ok(hash) => {
            // SAFETY: `out` came from `annal_alloc(32)`, so 32 bytes there belong to the caller.
            unsafe { std::ptr::copy_nonoverlapping(hash.0.as_ptr(), out as *mut u8, 32) };
            0
        }
        Err(_) => 1,
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn annal_merge(seed: u64, lanes: u32, per_lane: u32) -> u64 {
    fixture::merge_checksum(seed, lanes, per_lane)
}
