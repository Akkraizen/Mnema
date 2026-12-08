# Deploying the vault server

`server/vault` is meant for one owner. It runs next to PostgreSQL behind a reverse proxy that terminates TLS. The files in [`deploy/`](../deploy) start all three with Docker Compose: PostgreSQL 17, the server, and Caddy, which obtains and renews a certificate on its own.

## Requirements

- A host with Docker and the Compose plugin.
- A domain name whose A or AAAA record points to the host, and ports 80 and 443 open to the internet (Caddy needs them for the certificate).

## First start

1. Copy the repository to the host.
2. In `deploy/`, copy `.env.example` to `.env` and fill it in:
   - `MNEMA_DOMAIN` — the domain, for example `vault.example.org`;
   - `POSTGRES_PASSWORD` — a long random password, for example from `openssl rand -base64 32`;
   - `MNEMA_SETUP_TOKEN` — another long random value. It allows exactly one setup.
3. Start the stack: `docker compose up -d --build` in `deploy/`. The first build compiles the server and takes a few minutes.
4. Check that `https://<domain>/v1/prelogin` answers `412` with `{"code":"not_set_up"}`.
5. In the desktop or Android app: Settings → Синхронизация с сервером, enter `https://<domain>`, a device name and the setup token, then connect. The app uploads the vault header and every record.
6. Remove `MNEMA_SETUP_TOKEN` from `.env` and run `docker compose up -d` again. Setup is now closed for good.

## More devices

On a new device, choose «У меня уже есть хранилище на сервере» on the create-vault screen, enter the server address, a device name and the master password, then press «Подключиться». The device appears as waiting under Settings → Синхронизация → Устройства on a connected device. Approve it there and press «Подключиться» on the new device again.

## Configuration

The server reads these environment variables:

| Variable | Default | Meaning |
|---|---|---|
| `MNEMA_DATABASE_URL` | required | JDBC URL of the PostgreSQL database |
| `MNEMA_DATABASE_USER` | required | Database user |
| `MNEMA_DATABASE_PASSWORD` | required | Database password |
| `MNEMA_SETUP_TOKEN` | unset | Enables `POST /v1/setup` while no account exists |
| `MNEMA_PORT` | `8080` | HTTP port inside the container |
| `MNEMA_BEHIND_PROXY` | `true` | Trust `X-Forwarded-*` headers from the proxy for rate limiting |
| `MNEMA_SIGN_IN_ATTEMPTS_PER_MINUTE` | `10` | Sign-in and setup attempts per client address and minute |
| `MNEMA_MAX_BODY_BYTES` | `67108864` | Largest accepted request body |
| `MNEMA_NTFY_URL` | unset | ntfy topic URL for expiry reminders and security alerts (a new device waiting for approval, a failed sign-in), for example `https://ntfy.sh/<long-random-topic>` or a self-hosted server |
| `MNEMA_NTFY_TOKEN` | unset | Access token for a protected ntfy topic |

Database migrations run on start. Tombstones older than 90 days are purged once a day.

## Reminders

Set `MNEMA_NTFY_URL` in `.env` and add `MNEMA_NTFY_URL: ${MNEMA_NTFY_URL:-}` and `MNEMA_NTFY_TOKEN: ${MNEMA_NTFY_TOKEN:-}` to the `vault` service (the provided compose file already passes them). Subscribe to the topic in the ntfy app on the phone. On a public ntfy server, use a long random topic name or an access token, because anyone who knows the topic can read it. Messages contain only a fixed text.

## Backups

The database holds only ciphertext, the vault header and device names. Back it up with `docker compose exec db pg_dump -U mnema mnema > mnema.sql`. A backup is useless without the master password or the recovery key, and so is a stolen one.

## Updating

Pull the new version of the repository and run `docker compose up -d --build` in `deploy/`.

## Running next to other services

If the host already runs a reverse proxy, drop the `proxy` service from `docker-compose.yml`, publish the `vault` service on a local port (for example `127.0.0.1:8080:8080`) and point the existing proxy at it over TLS. Keep `MNEMA_BEHIND_PROXY=true` only when the proxy sets `X-Forwarded-For`.
