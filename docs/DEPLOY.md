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
3. Start the stack: `docker compose up -d --build` in `deploy/`. The first build compiles the server and takes a few minutes. With automatic deployment set up, `MNEMA_VAULT_IMAGE=ghcr.io/<owner>/mnema-vault:latest docker compose up -d --no-build` starts it from the published image instead.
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

`MNEMA_VAULT_IMAGE` in `.env` is read by Docker Compose, not by the server: it names the image of the `vault` service. Leave it empty to build the image locally as `mnema-vault:local`; automatic deployment sets it.

Database migrations run on start. Tombstones older than 90 days are purged once a day.

## Reminders

Set `MNEMA_NTFY_URL` in `.env` and add `MNEMA_NTFY_URL: ${MNEMA_NTFY_URL:-}` and `MNEMA_NTFY_TOKEN: ${MNEMA_NTFY_TOKEN:-}` to the `vault` service (the provided compose file already passes them). Subscribe to the topic in the ntfy app on the phone. On a public ntfy server, use a long random topic name or an access token, because anyone who knows the topic can read it. Messages contain only a fixed text.

## Backups

The database holds only ciphertext, the vault header and device names. Back it up with `docker compose exec db pg_dump -U mnema mnema > mnema.sql`. A backup is useless without the master password or the recovery key, and so is a stolen one.

## Updating

Pull the new version of the repository and run `docker compose up -d --build` in `deploy/`, or let GitHub Actions do it as described below.

## Automatic deployment

`.github/workflows/deploy-server.yml` runs on every push to `main` that changes the server, the shared protocol, `deploy/` or the build, and on demand from the Actions tab. It runs the server-only checks (`checkArchitecture jvmTest test` with `-Pmnema.serverOnly=true`), builds the image from `deploy/Dockerfile` for `linux/amd64` and pushes it to `ghcr.io/<owner>/mnema-vault` as `sha-<commit>` and `latest`. The image holds only the compiled server, no configuration. Then it connects to the host over SSH, copies `docker-compose.yml`, `Caddyfile` and `update.sh` into the deployment folder and runs `update.sh` with the new image. The script signs in to the registry with the run's token only for the pull, writes the image to `MNEMA_VAULT_IMAGE` in `.env`, restarts the stack with `docker compose up -d --no-build --wait` and keeps the three previous images for a rollback. Database migrations run when the new server starts.

### Setting it up

1. Do the first start above in a folder of its own on the host, for example `~/mnema`, holding only `.env` (the workflow copies the other files). Docker Compose 2.17 or newer is needed for `--wait`.
2. Create a user for deployments that may run `docker`, and a dedicated key pair for it: `ssh-keygen -t ed25519 -N "" -f mnema-deploy`. Add `mnema-deploy.pub` to that user's `~/.ssh/authorized_keys`.
3. In the repository settings, create the environment `vault-server`. Add a required reviewer if each deployment should wait for approval, and limit its deployment branches to `main`.
4. Add these to the environment:

| Name | Kind | Value |
|---|---|---|
| `DEPLOY_HOST` | secret | Host name or address of the server |
| `DEPLOY_USER` | secret | The deployment user |
| `DEPLOY_SSH_KEY` | secret | The private key `mnema-deploy` |
| `DEPLOY_SSH_KNOWN_HOSTS` | secret | The output of `ssh-keyscan -p <port> <host>`, checked against the host's own keys |
| `DEPLOY_PORT` | variable | SSH port, `22` when unset |
| `DEPLOY_PATH` | variable | Deployment folder relative to the user's home or absolute, `mnema` when unset |
| `MNEMA_URL` | variable | `https://<domain>`; when set, the run fails unless `/v1/prelogin` answers `200` or `412` after the update |

Until the four secrets are set, a run publishes the image and skips the deployment with a warning.

### Rolling back

On the host, run `sh update.sh ghcr.io/<owner>/mnema-vault:sha-<commit>` in the deployment folder with an earlier commit. A private image needs `docker login ghcr.io` first. A rollback across a database migration needs a backup from before it.

### Hosts on ARM

The image is built for `linux/amd64` only. On an ARM host keep updating by hand with `docker compose up -d --build`, which builds the image locally.

## Running next to other services

The bundled Caddy starts only while `.env` holds `COMPOSE_PROFILES=proxy`, as in `.env.example`. If the host already runs a reverse proxy on ports 80 and 443, remove that line: the stack then starts without Caddy, and the server is reachable from the host only, at `127.0.0.1:8090` (change it with `MNEMA_VAULT_PUBLISH`, for example `127.0.0.1:8095`). Point the existing proxy at that address and let it terminate TLS. For a Caddy installed on the host, add to its Caddyfile:

```
vault.example.org {
	encode gzip
	header {
		Strict-Transport-Security "max-age=31536000"
		-Server
	}
	reverse_proxy 127.0.0.1:8090
}
```

Keep `MNEMA_BEHIND_PROXY=true` only when the proxy sets `X-Forwarded-For`; Caddy does.
