//! `annal-view FOLDER [ADDRESS]`: serves a web view of the record in FOLDER, read-only, on ADDRESS (by default
//! `127.0.0.1:7417`, this machine only). Open the address in a browser.
#![forbid(unsafe_code)]

fn main() {
    let args: Vec<String> = std::env::args().collect();
    let Some(folder) = args.get(1) else {
        eprintln!("usage: annal-view FOLDER [ADDRESS]   (ADDRESS defaults to 127.0.0.1:7417)");
        std::process::exit(2);
    };
    let address = args.get(2).map_or("127.0.0.1:7417", String::as_str);
    let view = match annal_view::View::open(folder) {
        Ok(view) => view,
        Err(e) => {
            eprintln!("annal-view: cannot read {folder}: {e:?}");
            std::process::exit(1);
        }
    };
    let listener = match std::net::TcpListener::bind(address) {
        Ok(l) => l,
        Err(e) => {
            eprintln!("annal-view: cannot listen on {address}: {e}");
            std::process::exit(1);
        }
    };
    println!("annal-view: {} rows in {folder}; http://{}/", view.next_seq(), listener.local_addr().map_or(address.to_owned(), |a| a.to_string()));
    annal_view::serve(view, listener);
}
