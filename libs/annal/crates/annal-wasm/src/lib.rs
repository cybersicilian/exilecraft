//! Tier 1 as a WebAssembly module: the fixture, so the JVM (through Chicory) can run the same code the native build
//! runs and compare bytes, and the bundled decoder (`annal_decode`), so an archive can carry a reader that needs
//! only a WebAssembly runtime. Empty on every other target.
#![cfg(target_arch = "wasm32")]

use annal_store::{fixture, segment};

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

/// The bundled decoder. Reads the sealed segment in the `len` bytes at `at` (from `annal_alloc`) and writes, at
/// `out` (8 bytes from `annal_alloc`), the address and the length of its text form (`segment::text`), each a
/// little-endian u32. Returns 0, or 1 if the bytes are not a segment.
#[unsafe(no_mangle)]
pub extern "C" fn annal_decode(at: u32, len: u32, out: u32) -> u32 {
    // SAFETY: `at` came from `annal_alloc(len)` and the host filled it, so `len` bytes there are initialised.
    let bytes = unsafe { std::slice::from_raw_parts(at as *const u8, len as usize) };
    let Ok(text) = segment::text(bytes) else { return 1 };
    let text = text.into_bytes().leak();
    let words = [text.as_ptr() as u32, text.len() as u32];
    // SAFETY: `out` came from `annal_alloc(8)`, so 8 bytes there belong to the caller.
    unsafe {
        std::ptr::copy_nonoverlapping(words[0].to_le_bytes().as_ptr(), out as *mut u8, 4);
        std::ptr::copy_nonoverlapping(words[1].to_le_bytes().as_ptr(), (out + 4) as *mut u8, 4);
    }
    0
}
