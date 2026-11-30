# Coffee shop digital sales book

Mobile-first Angular interface, Spring Boot API, and Supabase PostgreSQL/Auth.
Members can sign in on a phone or laptop, select an assigned shop, record completed
purchases, and see that shop's daily sales. A platform administrator can create
and rename shops and manage memberships. Menu edits never change historical sales.
Mistakes can be voided with a reason, retaining their audit history.

**Rules:** MUR with two decimals; fixed UTC+04:00 daily boundaries; prices recorded
as entered without tax calculation. No receipts, open orders, offline sync,
payment processing, inventory, or accounting. Unsaved baskets stay on the current
page/device. Internet is required. Reloading closes an unsaved basket; the app
warns before navigating away but does not promise recovery after browser/device loss.

## Prerequisites

- Java 21+ and Maven 3.9+.
- Node 22.12+ in the Node 22 series and npm.
- A Supabase project, or PostgreSQL plus that project's Supabase Auth.
- Docker for PostgreSQL integration tests and the packaged deployment.

The repository does not contain real credentials, provision cloud accounts, or
seed a pretend production menu.

## Backend layout

The Spring Boot entry point is `org.example.App`. Backend packages under
`org.example` are organized by domain: `shop` owns membership and shop-scoped
access/locking; `menu` and `sale` own their respective workflows; `admin` and
`account` handle platform administration and account information. `security`,
`config`, and `common` contain shared infrastructure. Flyway SQL migrations remain
in `src\main\resources\db\migration`, and the Java migration stays in `db.migration`.

## Supabase setup

1. Create a Supabase project. Enable an asymmetric JWT signing key (ES256 or
   RS256) in Auth. Legacy HS256-only projects must migrate signing keys before
   using this API. The API validates signatures using the project's JWKS, issuer,
   expiration and `authenticated` audience.
2. Create the platform administrator's email/password user using the Supabase dashboard. Disable
   public signup. Configure production Auth URLs and
   email delivery/recovery settings as appropriate. This UI offers sign-in only;
   account recovery and provisioning are administrator-managed initially.
3. Keep `sales_book` **outside the exposed Data API schemas**. The frontend uses
   only Auth and the Spring API, not Supabase table endpoints. Do not expose app
   tables to `anon` or `authenticated`. Leave Supabase's managed auth schema alone.
4. Create dedicated migration and runtime PostgreSQL login roles via trusted
   database administration. Set strong passwords there, never in committed SQL.
   Give the migration role ownership of a new `sales_book` schema. Example
   privileges, executed by the database administrator after creating the roles:

   ```sql
   CREATE SCHEMA sales_book AUTHORIZATION sales_migrator;
   REVOKE ALL ON SCHEMA sales_book FROM PUBLIC, anon, authenticated;
   GRANT CONNECT ON DATABASE postgres TO sales_migrator, sales_runtime;
   GRANT USAGE ON SCHEMA sales_book TO sales_runtime;
   ALTER DEFAULT PRIVILEGES FOR ROLE sales_migrator IN SCHEMA sales_book
     REVOKE ALL ON TABLES FROM PUBLIC, anon, authenticated;
   ```

5. Copy `.env` to a local `.env` or configure the listed environment
   variables in the host's secret settings. Spring Boot does **not** automatically
   load `.env` files; export them in the shell for local Maven runs. Docker can
   load them with `--env-file .env`.
   Use the actual credentials/endpoint from Supabase's Connect panel. JDBC
   requires a `jdbc:postgresql://` URL. A persistent IPv6 backend can connect
   directly; an IPv4-only backend should use the **session** pooler, not transaction
   pooling. Custom-role pooler usernames include the project reference.
   Configure the host trust store or PostgreSQL root certificate so
   `sslmode=verify-full` validates Supabase's certificate. Do not weaken TLS to
   work around certificate errors. See [connectivity documentation](https://supabase.com/docs/guides/database/connecting-to-postgres).
6. Start the backend once to run Flyway as the migration role. Tables and
   constraints are created in `sales_book`. Then grant the runtime role only:

   ```sql
   GRANT SELECT, INSERT, UPDATE ON sales_book.shop TO sales_runtime;
   GRANT SELECT, INSERT, DELETE ON sales_book.membership TO sales_runtime;
   GRANT SELECT ON sales_book.platform_admin TO sales_runtime;
   GRANT INSERT ON sales_book.admin_audit TO sales_runtime;
   GRANT SELECT, INSERT, UPDATE ON sales_book.menu_item, sales_book.sale TO sales_runtime;
   GRANT SELECT, INSERT ON sales_book.sale_line TO sales_runtime;
   ```

   The backend enforces platform-admin authorization for shop and membership
   mutations; ordinary members cannot invoke those operations. The runtime role
   can delete membership assignments but cannot delete shops or sale records,
   modify the administrator list, alter audit records, create schemas, or access
   Supabase Auth tables. `UPDATE` on shop is also needed for row locks.
   Flyway uses separate migration credentials and the runtime schema is validated
   by Hibernate at startup.
7. **One-time administrator bootstrap:** after Flyway has run, execute the
   following using the trusted database administrator or migration role. Replace
   the placeholder with your own existing Supabase Auth user's UUID:

   ```sql
   INSERT INTO sales_book.platform_admin(user_id)
   VALUES ('REPLACE_WITH_ADMIN_AUTH_USER_UUID'::uuid);
   ```

   This is the only required bootstrap SQL for the first admin. Granting or
   revoking platform-admin status remains a trusted database-administrator
   operation; never grant `INSERT`, `UPDATE` or `DELETE` on `platform_admin` to
   the app runtime role. An admin can manage shops without a membership, but
   needs an assignment to enter a shop's sales screens. To remove an admin via
   trusted SQL, delete the matching row from `sales_book.platform_admin`. To
   recover access, bootstrap another trusted existing Auth user the same way.
8. Sign in as the admin and open **Admin**. Create a shop and add the UUID of
   each existing Supabase Auth user. The panel checks UUID format but cannot
   verify that an account exists. Create accounts separately in Supabase; it
   never requires a service-role key. An admin who should also record sales
   must add their own UUID as a shop member. Then enter the shop's real menu.

### Upgrading an existing installation

Back up the database first. Deploy the backend and frontend from the same
version: shop-scoped API requests now require the `X-Shop-Id` header, so an old
frontend is not compatible. Restart Spring Boot with the migration credentials;
Flyway V2 retains existing shop, membership, menu, sale, and void records while
allowing a user to belong to multiple shops. Apply the new runtime grants above
and bootstrap the first platform admin once. Existing members with one shop
continue to have it selected automatically; multiple-shop members select one.
Restore the backup through the documented process if an upgrade fails; do not
edit or rerun V1.

`SUPABASE_PUBLISHABLE_KEY` is intentionally public through `/api/config`;
never substitute a Supabase secret/service-role key or a database password.
Startup rejects secret keys and legacy service-role keys rather than exposing
them. Database and migration credentials remain server-side.

## Local development

With the environment variables exported:

```powershell
mvn spring-boot:run
```

In another terminal:

```powershell
Set-Location frontend
npm ci
npm start
```

Open `http://localhost:4200`. The Angular dev server proxies API calls to port
8080; keep this server bound to localhost. Do not expose development servers
publicly.

## Verification

```powershell
mvn test
Set-Location frontend
npm ci
npx playwright install chromium
npm run build
npm test
npm run test:e2e
```

Karma requires Chrome or a `CHROME_BIN` pointing to installed Chromium.
On Windows, Playwright's `chrome-headless-shell.exe` can also be used as
`CHROME_BIN` when the regular Chrome binary cannot connect to Karma.
Backend tests use an isolated H2 database in PostgreSQL compatibility mode.
The same integration cases also run against a PostgreSQL Testcontainer when
Docker is available; they are explicitly skipped without Docker. A production
release must pass the PostgreSQL cases using Docker or a dedicated native test database.

Alternatively, run the integration suite against a dedicated, disposable native
PostgreSQL database using Maven system properties:

```powershell
mvn test "-Dtest=SalesIntegrationTest,JwtValidationTest" `
  "-Dspring.datasource.url=jdbc:postgresql://localhost:5432/sales_validation" `
  "-Dspring.datasource.username=YOUR_TEST_USER" `
  "-Dspring.flyway.url=jdbc:postgresql://localhost:5432/sales_validation" `
  "-Dspring.flyway.user=YOUR_TEST_USER"
```

Set test-only passwords via `SPRING_DATASOURCE_PASSWORD` and
`SPRING_FLYWAY_PASSWORD`. **Never use production:** the integration fixture
deletes sales-book table data before each test. Native PostgreSQL verification
is an alternative to the Docker-backed database checks, not an H2 substitute.

Coverage includes exact amounts, historical snapshots, invalid inputs, shop
isolation, UTC+04:00 midnight, concurrent retry identity, and void audit.
Browser tests use controlled Auth/API fixtures to verify mobile/laptop flows,
ambiguous saves and unavailable data; they do not prove live Supabase connectivity.

## Deployment

```powershell
docker build -t coffee-sales-book .
docker run --env-file .env -p 127.0.0.1:8080:8080 coffee-sales-book
```

The multi-stage image bundles Angular assets into the Spring Boot jar and runs
as a non-root user. Put it behind a trusted HTTPS reverse proxy; forward headers
only from that proxy, not arbitrary public clients. No CORS is needed because
the UI and API share an origin. Set host-managed restart policy, resource limits,
and health monitoring against `/actuator/health`. Keep credentials in the hosting
secret store. Do not make the database public beyond the connectivity required
by the backend. Use a small bounded JDBC pool (configured as five connections).

For a non-Docker package, build Angular first (`npm ci` and `npm run build` in
`frontend`), then run `mvn package` at the root. Maven includes the generated
Angular assets in the jar. Run `java -jar target\invoice-1.0-SNAPSHOT.jar` with
the same environment variables; the root UI and API are both served on port 8080.

Each save locks the shop row briefly and stores its sale and lines atomically.
Membership removal and all shop mutations take the same shop lock before
checking/writing membership, preventing a waiting sale from proceeding after
its member was removed. Administrative actions are recorded in `admin_audit`.
The client retains its request UUID after an ambiguous error and locks basket
editing until confirmation. Server retries return the original sale; reuse for
another payload is rejected. Refresh/reopen screens to see another device's
saved sales. Switching shop requires discarding any unsaved basket after
confirmation, and is blocked while a save is unconfirmed. No live push or
cross-device draft synchronization is promised.

## Backups and rollout

Supabase Free may pause after inactivity and does not include automatic daily
backups. Evaluate paid database and reliable API hosting before using this as
the only sales record. Frontend/API hosting and email may cost extra; Supabase
is not the Java application's hosting provider.

Before the pilot, choose a backup owner and an automated schedule (at least daily),
retention policy, encrypted off-site storage, and monitoring/alerts for failures.
Use a trusted PostgreSQL client with credentials provided securely through the
environment or password file, not command history:

```powershell
pg_dump --format=custom --schema=sales_book --file=sales-book.dump
pg_restore --no-owner --no-privileges --dbname=RESTORE_TEST_DATABASE sales-book.dump
```

Configure `PGHOST`, `PGPORT`, `PGUSER`, `PGDATABASE`, and TLS appropriately before
dumping; use the direct endpoint where supported. Restore into a **separate empty
test database**, not production, with explicit test credentials. `--no-owner`
does not restore production grants: recreate restricted roles/grants separately.
Verify sale/line counts, exact daily totals and void history, then test application
reads against the restored database. Securely remove test copies under the agreed
retention policy. A database dump does not restore Supabase Auth accounts: document
owner reprovisioning and membership remapping for disaster recovery.

Live cloud provisioning, deployment, PostgreSQL checks, a successful off-site
backup restore, usability on the owner's devices, and paper-book reconciliation
are rollout gates. Run beside the paper book first and investigate every
discrepancy. None of those real-world steps are implied by a local build.

## Later

Open orders (unfinished purchases), printable receipts subject to local legal
requirements, detailed reports/exports, then offline storage and conflict-aware
synchronization are separate phases. Tax calculation also requires explicit
business rules before implementation.
