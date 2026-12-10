//! `annald LOG_FOLDER SOCKET_PATH`: serves the world whose log is in LOG_FOLDER on a Unix socket at SOCKET_PATH
//! until a client calls `daemon.stop`. Keep the socket outside the log folder: a sweep removes files it does not
//! know.

#[cfg(unix)]
fn main() -> std::process::ExitCode {
    use annal_store::dir::FsDir;
    let args: Vec<String> = std::env::args().skip(1).collect();
    let [folder, socket] = args.as_slice() else {
        eprintln!("usage: annald LOG_FOLDER SOCKET_PATH");
        return std::process::ExitCode::from(2);
    };
    let run = || -> Result<(), String> {
        let world = annald::World::open(FsDir::open(folder).map_err(|e| format!("{e:?}"))?).map_err(|e| format!("{e:?}"))?;
        // A socket file left by a daemon that died would refuse the bind.
        let _ = std::fs::remove_file(socket);
        let listener = std::os::unix::net::UnixListener::bind(socket).map_err(|e| e.to_string())?;
        annald::net::serve(world, listener).map(drop).map_err(|e| e.to_string())?;
        std::fs::remove_file(socket).map_err(|e| e.to_string())
    };
    match run() {
        Ok(()) => std::process::ExitCode::SUCCESS,
        Err(e) => {
            eprintln!("annald: {e}");
            std::process::ExitCode::FAILURE
        }
    }
}

#[cfg(not(unix))]
fn main() {
    eprintln!("annald needs Unix sockets; loopback TCP is not written yet");
}
