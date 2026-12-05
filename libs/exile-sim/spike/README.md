# The SpacetimeDB spike (#1753)

Throwaway: a toy module and a plain Java client, kept as the reference for #1755's link. Findings are in
[docs/spacetime.md](../../../docs/spacetime.md) § What the spike found. Not part of the Gradle build.

Run it from here, on a fresh local server that never touches your SpacetimeDB login or Maincloud:

    export PATH=/opt/homebrew/opt/rustup/bin:$PATH          # Homebrew's own Rust has no Wasm target
    (cd module && cargo build --release --target wasm32-unknown-unknown)
    openssl ecparam -name prime256v1 -genkey -noout | openssl pkcs8 -topk8 -nocrypt -out k.priv
    openssl ec -in k.priv -pubout -out k.pub; : > cli.toml
    spacetimedb-standalone start --listen-addr 127.0.0.1:3197 --data-dir "$PWD/data" \
      --jwt-priv-key-path k.priv --jwt-pub-key-path k.pub --non-interactive &
    spacetime --config-path cli.toml publish --anonymous --server http://127.0.0.1:3197 --yes=all \
      --bin-path module/target/wasm32-unknown-unknown/release/exile_sim_spike.wasm exile-sim-spike
    javac -cp "$GSON" -d out java/*.java && java -cp "out:$GSON" Spike      # GSON: any gson 2.x jar

Stop the server when you are done.
