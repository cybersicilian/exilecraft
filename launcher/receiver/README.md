# Exilecraft private diagnostic receiver

This package is ready to deploy on a private network with Python 3.11+, SQLite and an HTTPS certificate trusted by the players' Java 21 installations. It contains no credentials. There is no public read or download route.

## Bring up a private inbox

Run as an unprivileged service account in a private directory on persistent storage. Use your real certificate chain and the corresponding private key. Keep the key and database on the server. Generate a write token locally and distribute it privately to the group.

```sh
umask 077
python3 -c 'import secrets; print(secrets.token_urlsafe(32))' > write-token
python3 receiver.py --bind 127.0.0.1 --port 8443 \
  --certificate fullchain.pem --key privkey.pem \
  --token-file write-token --database reports.sqlite3
```

The default listener serves loopback only. For the group, bind to a private interface behind a firewall or forward through a rate-limited reverse proxy on the private network. Keep HTTPS verification enabled on both hops. Restrict ingress, apply request and connection limits, and keep request bodies, credentials, IP addresses and query strings out of proxy logs. The small built-in listener is intended for a trusted private network. Use the same DNS name as the certificate.

## Connect a launcher

Save this as `~/.exilecraft/diagnostics.json` under the player's home directory. Replace both values. On Windows the folder is `%USERPROFILE%\.exilecraft`. Restrict file permissions to the player. Never put this file in a release archive, feed, or Git. The token must contain 32–128 URL-safe letters, numbers, hyphens or underscores. Rotate a shared token on the server and affected clients together.

```json
{
  "endpoint": "https://logs.example.invalid:8443/v1/reports",
  "token": "REPLACE_WITH_THE_PRIVATE_WRITE_TOKEN"
}
```

Restart the launcher. **Logs · Auto** means configured, **Pending** means it will retry, **Offline** means no usable configuration and **Off** means disabled by the player. Select Logs to inspect the host or turn sharing off. Turning it off clears unsent reports. Remove the configuration to disconnect. No global certificate changes or trust overrides are needed.

## What arrives

The launcher sends install and launch events, failures, and diagnostic extracts from the selected launcher's managed instances. Every 30 seconds while open and again on restart it checks the last 256 KiB of each latest.log and newest crash report, limited to the past week. The extracts contain the release checksum, time, OS family, Java major version, error count and up to 32 exception classes or stack locations. No raw log lines, chat, exception messages, user identifiers, saves, paths or credentials are requested. The launcher retries up to 32 queued reports and never blocks play on delivery.

The HTTPS POST at `/v1/reports` accepts at most 16 KiB and requires the bearer write token and an exact JSON schema. Identical requests are stored once. A 204 acknowledges delivery. A 401 indicates a token mismatch. Check the database locally with the service account.

```sh
sqlite3 reports.sqlite3 "select datetime(received,'unixepoch'), body from reports order by received desc limit 10"
```

Each accepted write prunes older records beyond 30 days or 10,000 reports. A silent server retains its last records until the next write. Protect the database and follow the same retention policy for backups. Treat all submitted class and method names as untrusted data.
