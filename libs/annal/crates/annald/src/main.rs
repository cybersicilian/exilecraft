//! `annald LOG_FOLDER [SOCKET_PATH | tcp:PORT]`: serves the world whose log is in LOG_FOLDER on a Unix socket at
//! SOCKET_PATH (by default `net::socket_for(LOG_FOLDER)`, which fits the path limit however deep the folder), or on
//! loopback TCP at PORT, until a client calls `daemon.stop`. With TCP the port actually bound is printed. Keep the socket outside the log folder: a sweep removes files it does not
//! know. A caller must first show the owner's token, which is derived from the key in LOG_FOLDER.key (`identity`).
//! One daemon serves a world at a time: a second one started on the same folder stops at once, and so does one
//! pointed at a socket another daemon is answering on.

#[cfg(unix)]
fn main() -> std::process::ExitCode {
    use annal_store::dir::FsDir;
    let args: Vec<String> = std::env::args().skip(1).collect();
    let (folder, socket) = match args.as_slice() {
        [folder] => (folder.clone(), annald::net::socket_for(std::path::Path::new(folder)).to_string_lossy().into_owned()),
        [folder, socket] => (folder.clone(), socket.clone()),
        _ => {
            eprintln!("usage: annald LOG_FOLDER [SOCKET_PATH | tcp:PORT]");
            return std::process::ExitCode::from(2);
        }
    };
    let (folder, socket) = (&folder, &socket);
    let run = || -> Result<(), String> {
        // Held until the process ends: no second daemon may write this log.
        let _guard = annald::guard::Guard::take(std::path::Path::new(folder)).map_err(|e| e.to_string())?;
        let world = annald::World::open(FsDir::open(folder).map_err(|e| format!("{e:?}"))?).map_err(|e| format!("{e:?}"))?;
        let key = annald::identity::Key::file(std::path::Path::new(folder)).and_then(|path| annald::identity::Key::load_or_create(&path)).map_err(|e| e.to_string())?;
        if let Some(port) = socket.strip_prefix("tcp:") {
            let listener = annald::net::loopback(port.parse().map_err(|_| format!("not a port: {port}"))?).map_err(|e| e.to_string())?;
            println!("annald: loopback port {}", listener.local_addr().map_err(|e| e.to_string())?.port());
            return annald::net::serve(world, listener, Some(key.owner_token())).map(drop).map_err(|e| e.to_string());
        }
        if socket.len() > annald::net::MAX_SOCKET_PATH {
            return Err(format!("the socket path is over {} bytes; leave it out to get one that fits", annald::net::MAX_SOCKET_PATH));
        }
        // A socket file left by a daemon that died would refuse the bind; one a daemon still answers on is its own.
        if std::os::unix::net::UnixStream::connect(socket).is_ok() {
            return Err(format!("a daemon is already answering on {socket}"));
        }
        let _ = std::fs::remove_file(socket);
        let listener = std::os::unix::net::UnixListener::bind(socket).map_err(|e| e.to_string())?;
        annald::net::serve(world, listener, Some(key.owner_token())).map(drop).map_err(|e| e.to_string())?;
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
