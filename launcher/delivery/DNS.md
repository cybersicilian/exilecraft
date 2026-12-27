# Exilecraft web and game routing

Share [mc.iancaltabiano.com](https://mc.iancaltabiano.com/). The home page and /download are public. The links under /download/ serve the same three native packages as the older invitation. The player ZIP is also available. Anyone with a download can read the pack. Private R2, server exports and publisher access remain separate.

| Record in iancaltabiano.com | Value | Proxy |
| --- | --- | --- |
| A mc | 192.0.2.1 | Proxied |
| A play.mc | Exilecraft VPS public IPv4 | DNS only |
| SRV _minecraft._tcp.mc | 0 5 25565 play.mc.iancaltabiano.com. | DNS only |

The proxied placeholder is intentional. The Worker handles every web request with no origin fetch. Minecraft Java uses SRV on the normal port. Enter mc.iancaltabiano.com in Multiplayer. A client missing SRV support can use play.mc.iancaltabiano.com directly. When moving the game change only the play.mc address. Never proxy the TCP target.

Keep public_host set to mc.iancaltabiano.com and zone_id set to the active personal zone ID in private owner.json. The deployment guard verifies the account, zone and route before attaching the exact host. Keep workers_dev enabled for deployed launchers, server and operator compatibility. Both origins support authenticated /v1 requests. Preserve the read and signing keys, and keep server-address.txt beside launcher-access.json. Use the current [deployment instructions](README.md) and a current operator kit. For the page artwork after initial setup, art changes or key rotation run this from the delivery directory after sharing the matching ZIP.

```sh
python3 -B cloud.py --owner "$OWNER" art /absolute/path/Exilecraft-Player.zip
dig +short _minecraft._tcp.mc.iancaltabiano.com SRV
dig +short play.mc.iancaltabiano.com A
curl -fsSI https://mc.iancaltabiano.com/
```

Compare downloaded release hashes, verify the signed update and Nightly manifest, and check the Java server list for Exilecraft. The page sends no index or referrer information to other sites. Rotating an invitation alone cannot suspend public access. To suspend all downloads and pack reads deploy in locked mode. To retire the web address remove the exact Worker route and its proxied placeholder together, preserving the game records and a resolvable mc address for Java. The prior BisectHosting address was deliberately retired without a legacy alias.
