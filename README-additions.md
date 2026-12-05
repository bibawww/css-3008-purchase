## Roles and rules (Lab 5)

Roles: **EMPLOYEE** (junior) and **MANAGER** (senior). Locked action: **approve**
(`POST /api/v1/purchase-requests/{id}/approve`, DRAFT to APPROVED).

| Action | EMPLOYEE (junior) | MANAGER (senior) | No token |
| --- | --- | --- | --- |
| `POST /api/v1/auth/login` | anyone | anyone | allowed |
| Create and read purchase requests | yes | yes | 401 |
| Approve (locked action) | 403 | yes | 401 |
| `GET /api/me` | yes | yes | 401 |
| `GET /actuator/health` | anyone | anyone | allowed |
| springdoc UI and `/v3/api-docs/**` | anyone | anyone | allowed |
| Anything else | 403 | 403 | 401 |

Dev users (profile `dev` only, passwords stored as BCrypt hashes):
`employee` / `employee-dev` and `manager` / `manager-dev`.
The JWT secret is `app.jwt.secret` in `application-dev.yml` and `CSS_JWT_SECRET` in prod.
The auth page is at `http://localhost:8080/`.

## Downstream (Lab 6)

The call: `POST {app.downstream.base-url}/budget/check` with the business key.

It is a **required call before the status change**. A timeout, a connection error, 429 or 5xx
fails the action: the portal gets **503** `DOWNSTREAM` and the row stays `DRAFT`. A 4xx from the
budget system gives **422** `DOWNSTREAM_REJECTED`, row unchanged. The POST is attempted once,
never in a loop. A second approve of an already approved request returns it and does not call
the budget system again. There is no read to retry.

Signals we ship: logs (`correlationId=` in every line) and in-process metrics.
`GET /actuator/metrics` stays 404.

Dev demo: run `python3 scripts/mock-downstream.py` in a second terminal (answers 204 on port 9090).

## Docker

```text
docker build -t purchase-requests:local .
docker run --rm -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=prod \
  -e CSS_DB_URL=jdbc:postgresql://host.docker.internal:5432/css \
  -e CSS_DB_USER=css \
  -e CSS_DB_PASSWORD=css \
  -e CSS_JWT_SECRET=<32 or more characters> \
  -e APP_DOWNSTREAM_BASEURL=http://host.docker.internal:9090 \
  purchase-requests:local
```

Then `GET http://localhost:8080/actuator/health` is 200 `{"status":"UP"}` and
`GET http://localhost:8080/actuator/env` is 404.

CI: GitHub Actions runs `mvn -B -ntp verify` against Postgres 16. Green run: <paste the Actions run URL>
