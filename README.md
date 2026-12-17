# Approval Desk

Staff submit leave and expense requests. Managers approve or reject them. Several companies share one app, and none can see another's data.

Java 17, Spring Boot 4, PostgreSQL, Redis and Angular 22. The companies, people and figures are made up.

![Requests waiting for a manager, each with Approve and Reject buttons](docs/queue.jpg)

## Run it

You need Java 17 and Node 24. The first command downloads and starts its own PostgreSQL and Redis, so there's nothing else to install.

```sh
cd api && ./mvnw spring-boot:test-run    # Windows: .\mvnw spring-boot:test-run
cd web && npm install && npm start       # in a second terminal
```

Open http://localhost:4200 and sign in. Every demo account uses the password `approve-me-123`.

| Email | Role | Company |
| --- | --- | --- |
| maya@birch.example | Manager | Birch Studio |
| priya@birch.example | Employee | Birch Studio |
| daniel@harbour.example | Manager | Harbour Logistics |

With Docker, `docker compose up --build` runs everything at http://localhost:8080. The API documentation is at http://localhost:8080/swagger-ui.html either way.

## How it works

**Companies stay apart in two places.** Hibernate adds the caller's company to every query on requests, so a query that forgets to filter still can't leak data ([CompanyIsolation](api/src/main/java/io/github/lakshdarji/approvals/config/CompanyIsolation.java)). The database also refuses a request whose people belong to another company ([schema](api/src/main/resources/db/migration/V1__schema.sql)). Asking for another company's request returns "not found", so ids reveal nothing.

**Sign-in uses signed tokens.** Spring Security checks the token and role on every call. Managers can't decide their own requests, and the API enforces that, not just the screens.

**Two managers can't both decide.** Each request has a version number. If two decisions arrive together, one wins and the other gets a clear conflict message.

**Redis keeps the dashboard fast.** The totals scan every request in a company, so they are cached until a request changes. If Redis is down, the app reads from the database instead.

| Dashboard response, 100,000 requests per company | Median | 95th percentile |
| --- | --- | --- |
| Without the cache | 143 to 158 ms | 163 to 172 ms |
| With the cache | 1 to 2 ms | 2 to 4 ms |

Two runs each of 300 calls, one at a time, on a Windows 11 laptop with everything on the same machine. To repeat it, start the API with the arguments below, then run `node scripts/measure-dashboard.mjs` in `api`. Leave out the last argument to measure with the cache.

```sh
./mvnw spring-boot:test-run "-Dspring-boot.run.arguments=--app.demo.requests-per-company=100000 --spring.cache.type=none"
```

![The overview, with figures and a bar showing how requests end up](docs/overview.jpg)

## Tests

```sh
cd api && ./mvnw test
cd web && npm test
```

The API tests go through HTTP and security to a real PostgreSQL and Redis, with nothing mocked. They cover company separation, roles, two managers deciding at once, and cache clearing.

## Left out on purpose

This is a demo, so before real use it would need:

- limits on repeated sign-in attempts
- a way to end a session early: tokens last 8 hours, and signing out only removes the token from the browser
- screens to add people and companies
- email when a request is decided
- a shorter cache lifetime, or a retry: if Redis fails just as a request changes, totals can be out of date for up to 10 minutes
