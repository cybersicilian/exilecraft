#!/usr/bin/env bash
# Idempotent, non-interactive environment setup for Exilecraft cloud/dev workspaces.
# Invoked from the repository root by .agents/environment.json.
set -euo pipefail

repo_root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$repo_root"

# 1. Install Gradle build-slot and game-slot init script.
if [ -x tools/game-slot/install.sh ]; then
  bash tools/game-slot/install.sh
fi

# 2. If Maven Central rate-limits this host (HTTP 429), route Gradle through Google's mirror.
gradle_init_dir="${GRADLE_USER_HOME:-$HOME/.gradle}/init.d"
mkdir -p "$gradle_init_dir"
if command -v curl >/dev/null 2>&1; then
  mc_status="$(curl -sS -o /dev/null -w '%{http_code}' --max-time 5 \
    https://repo.maven.apache.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.pom || true)"
  if [ "$mc_status" = "429" ]; then
    cat <<'EOF' > "$gradle_init_dir/maven-mirror.gradle"
// Use Google's official Maven Central mirror when Maven Central rate-limits cloud IPs (HTTP 429).
def mirrorUrl = 'https://maven-central.storage-download.googleapis.com/maven2/'

def rewriteRepos = { repositories ->
    repositories.all { repo ->
        if (repo instanceof org.gradle.api.artifacts.repositories.MavenArtifactRepository) {
            def url = repo.url?.toString()
            if (url != null && (url.startsWith('https://repo.maven.apache.org/maven2') || url.startsWith('https://repo1.maven.org/maven2'))) {
                repo.setUrl(mirrorUrl)
            }
        }
    }
    if (repositories.findByName('GoogleMavenCentralMirror') == null) {
        def mirror = repositories.maven {
            name = 'GoogleMavenCentralMirror'
            url = mirrorUrl
        }
        repositories.remove(mirror)
        repositories.addFirst(mirror)
    }
}

gradle.beforeSettings { settings ->
    rewriteRepos(settings.pluginManagement.repositories)
    rewriteRepos(settings.dependencyResolutionManagement.repositories)
}

allprojects {
    buildscript {
        rewriteRepos(repositories)
    }
    rewriteRepos(repositories)
}
EOF
  fi
fi

# 3. Install Python dependencies used by repo checks, sprite/texture, structure, and audio tools.
if command -v python3 >/dev/null 2>&1; then
  if ! python3 -c 'import PIL, numpy, scipy, soundfile' >/dev/null 2>&1; then
    python3 -m pip install --quiet --no-input pillow numpy scipy soundfile
  fi
fi

# 4. Install Bun devDependencies for the Skald quest-language compiler/tests.
if command -v bun >/dev/null 2>&1 && [ -f tools/skald/package.json ]; then
  (cd tools/skald && bun install --frozen-lockfile)
fi

# 5. Ensure Rust wasm32 target (for annal-wasm / exile-sim-module) and fetch exile-sim-rules crates.
if command -v rustup >/dev/null 2>&1; then
  if ! rustup target list --installed | grep -qx 'wasm32-unknown-unknown'; then
    rustup target add wasm32-unknown-unknown
  fi
fi
if command -v cargo >/dev/null 2>&1 && [ -f libs/exile-sim/rules/Cargo.toml ]; then
  cargo fetch --locked --manifest-path libs/exile-sim/rules/Cargo.toml
fi

# 6. Install packwiz via Go for modpack manifest maintenance and exports.
if command -v go >/dev/null 2>&1; then
  go_bin="$(go env GOPATH)/bin"
  export PATH="$go_bin:$HOME/.local/bin:$PATH"
  if ! command -v packwiz >/dev/null 2>&1; then
    go install github.com/packwiz/packwiz@latest
  fi
  # Persist PATH in ~/.bashrc for non-interactive bash shells.
  if [ -f "$HOME/.bashrc" ]; then
    if sed --version >/dev/null 2>&1; then
      sed -i '/case \$- in/,/esac/d' "$HOME/.bashrc" 2>/dev/null || true
    fi
    path_line="export PATH=\"$go_bin:\$HOME/.local/bin:\$PATH\""
    grep -qxF "$path_line" "$HOME/.bashrc" || echo "$path_line" >> "$HOME/.bashrc"
  fi
fi
