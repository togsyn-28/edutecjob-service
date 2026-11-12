# Deploying edutecjob-service

Manual local-build deploy process (the Bitbucket `release` pipeline exists but
its `docker run` command is missing several required env vars and the
`SPRING_PROFILES_ACTIVE=prod` flag — don't rely on it as-is; this doc is the
known-working path).

## Prerequisites (one-time setup)

- Docker Desktop with `buildx` (default on recent versions)
- AWS CLI configured with credentials that can push to this account's ECR
  (`aws configure`, or make sure `~/.aws/credentials` already has them)
- The EC2 SSH key (`/Users/apple/Documents/keycloak-key.pem` as of writing —
  despite the filename, this is the actual EC2 access key, not a Keycloak
  cert; see memory note if this ever changes)
- Know the current EC2 public IP. It is **not static** (no Elastic IP
  attached) — it changes on stop/start. Check the AWS Console if SSH/deploys
  suddenly stop connecting. As of writing: `13.205.247.100`.

## 1. Build the jar

```bash
cd /Users/apple/Documents/backend/edutecjob-service
./gradlew bootJar -x test
```

`-x test` skips tests for a faster deploy build — run `./gradlew test`
separately first if you want the safety net (recommended before anything
touching payment/pricing logic).

## 2. Build the Docker image

The `Dockerfile` just `COPY`s the jar built in step 1 — it does not build
from source itself, so step 1 must happen first.

```bash
docker buildx build --platform linux/amd64 -t edutecjob-service:latest .
```

`--platform linux/amd64` is required if you're building on Apple Silicon —
the EC2 instance is x86_64.

## 3. Tag and push to ECR

```bash
docker tag edutecjob-service:latest 614817375350.dkr.ecr.ap-south-1.amazonaws.com/edutecjob-service:latest
aws ecr get-login-password --region ap-south-1 | docker login --username AWS --password-stdin 614817375350.dkr.ecr.ap-south-1.amazonaws.com
docker push 614817375350.dkr.ecr.ap-south-1.amazonaws.com/edutecjob-service:latest
```

## 4. Deploy on the EC2 host

Pushing to ECR does **not** update the running container — SSH in and
restart it explicitly:

```bash
ssh -i /Users/apple/Documents/keycloak-key.pem ubuntu@<CURRENT_EC2_IP>
```

Then on the server:

```bash
aws ecr get-login-password --region ap-south-1 | docker login --username AWS --password-stdin 614817375350.dkr.ecr.ap-south-1.amazonaws.com
docker pull 614817375350.dkr.ecr.ap-south-1.amazonaws.com/edutecjob-service:latest
docker stop edutecjob-service
docker rm edutecjob-service
docker run -d --name edutecjob-service -p 8080:8080 \
  --network edutecjob-net \
  -e SPRING_PROFILES_ACTIVE=prod \
  -e DB_URL="<...>" \
  -e DB_USERNAME="<...>" \
  -e DB_PASSWORD="<...>" \
  -e KEYCLOAK_ISSUER_URI="<...>" \
  -e KEYCLOAK_SERVER_URL="<...>" \
  -e KEYCLOAK_TARGET_REALM="<...>" \
  -e KEYCLOAK_ADMIN_REALM="<...>" \
  -e KEYCLOAK_ADMIN_CLIENT_ID="<...>" \
  -e KEYCLOAK_ADMIN_CLIENT_SECRET="<...>" \
  -e PAYMENT_SERVICE_BASE_URL="<...>" \
  -e RAZORPAY_KEY_SECRET="<...>" \
  -e ADZUNA_APP_ID="<...>" \
  -e ADZUNA_APP_KEY="<...>" \
  -e S3_BUCKET_NAME="<...>" \
  614817375350.dkr.ecr.ap-south-1.amazonaws.com/edutecjob-service:latest
```

**Do not add `SPRING_JPA_HIBERNATE_DDL_AUTO`.** `ddl-auto` is deliberately
hardcoded to `validate` in `application-prod.yml` (checks the schema
matches, never changes it). Spring Boot env vars take *priority* over
`application.yml` values, so setting this would override `validate` with
whatever you pick (e.g. `update`) and let Hibernate auto-alter the
production schema on boot — a real risk to live data, not a missing
requirement.

No AWS access key/secret needed for S3 either — `S3Config.java` uses
`DefaultCredentialsProvider`, which picks up the EC2 instance's attached
IAM role automatically.

**`--network edutecjob-net` is not optional.** `edutecjob-service` talks to
`payment-gateway` by container name (`http://payment-gateway:8081/...`, set
via `PAYMENT_SERVICE_BASE_URL`) — that DNS resolution only works if both
containers are on the same custom Docker network. The default bridge
network does *not* support container-to-container name resolution.
Forgetting this flag doesn't fail loudly at startup — the app boots fine,
and everything works except wallet recharge/payment, which 500s the first
time someone tries to use it. If that happens and you don't want to
recreate the container, connect it to the network live instead:
`docker network connect edutecjob-net edutecjob-service` (no restart, no
downtime).

This full env var list comes directly from every `${...}` placeholder in
`src/main/resources/application-prod.yml` — if that file ever gains a new
`${SOMETHING}` reference, add it here too. To regenerate the list yourself
rather than trust this doc is still complete:

```bash
grep -oE '\$\{[A-Z_0-9]+(:[^}]*)?\}' src/main/resources/application-prod.yml | sed -E 's/\$\{([A-Z_0-9]+).*/\1/' | sort -u
```

Fill in the actual `<...>` values from wherever you keep them (a saved
local env file, password manager, etc.) — they're deliberately not written
down in this doc.

Simpler alternative to retyping all of these each time: keep them in a local
`prod.env` file (git-ignored, never committed) and run:

```bash
docker run -d --name edutecjob-service -p 8080:8080 \
  --network edutecjob-net \
  --env-file /path/to/prod.env \
  614817375350.dkr.ecr.ap-south-1.amazonaws.com/edutecjob-service:latest
```

## 5. Verify

```bash
docker logs -f edutecjob-service   # watch it boot, confirm no startup errors
curl -sk https://www.edutecjob.com/api/countries   # confirm the API is actually reachable through nginx
docker network inspect edutecjob-net --format '{{range .Containers}}{{.Name}} {{end}}'
# should list both edutecjob-service and payment-gateway
```

Also spot-check whatever feature you just changed still works end-to-end
through the actual frontend, not just that the container started — and
specifically try a wallet recharge at least once, since a missing
`--network edutecjob-net` won't show up until then (see note in step 4).

## Notes / known gaps

- **The `release` branch's Bitbucket pipeline is not equivalent to this
  process.** Its `docker run` only sets `SPRING_DATASOURCE_URL/USERNAME/
  PASSWORD` (wrong variable names — the app reads `DB_URL/DB_USERNAME/
  DB_PASSWORD`) and never sets `SPRING_PROFILES_ACTIVE=prod`, so if it ever
  actually ran the deploy step it likely started the container in the
  `local` profile with a non-functional datasource. Either fix
  `bitbucket-pipelines.yml` to match this doc before relying on it, or keep
  deploying manually.
- **EC2's public IP is not static.** If SSH/deploy suddenly stops connecting
  with a timeout, check the AWS Console for the current IP before assuming
  something else broke.
- `RAZORPAY_KEY_ID` is **not** needed here — that lives in the separate
  `payment-gateway` service/repo, which has its own deploy process.
