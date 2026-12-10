//! Prints each standard pack's vectors digest, natively: `cargo run --release -p annal-std-wasm --example digests`.
fn main() {
    print!("{}", annal_std_wasm::digests());
}
