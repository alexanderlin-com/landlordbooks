# LandlordBooks

Open-source (MIT), locally hosted bookkeeping for small landlords. It runs on the
user's own machine and is used in a browser at localhost. No cloud, no
accounts, no network services.

## Stack
- Java 25 and Spring Boot 4.2, built with Maven through `./mvnw`. The Spring Boot
  parent in `pom.xml` pins library versions. The wrapper pins Maven and checks its SHA-256.
- Server-rendered Thymeleaf pages. No SPA.
- SQLite through xerial sqlite-jdbc, in WAL mode. Data access is Spring JDBC
  (`JdbcClient`); no JPA.
- Flyway owns the schema: `src/main/resources/db/migration/`.

## Commands
- Test: `./mvnw test`
- Run with fake demo data: `./mvnw spring-boot:run -Dspring-boot.run.profiles=demo`
- Run with the real database: `./mvnw spring-boot:run`
- The app listens on http://127.0.0.1:8080. The log prints the database path at startup.

## Ledger rules (non-negotiable)
- Double-entry: every journal entry has at least two lines, and its lines sum
  to zero. Enforced in code (`NewJournalEntry`, `LedgerService`) and covered by tests.
- Posted entries and their lines are never updated or deleted. A correction is
  a reversing entry. Database triggers also block updates and deletes.
- Money is stored as integer cents (`long`). `BigDecimal` is used only for
  parsing and formatting. Never `float` or `double`.
- Every journal line can be tagged with a property.

## Data rules
- Never commit real data. `.gitignore` excludes `*.db`, `*.db-wal`, `*.db-shm`,
  `data/`, `backups/`, `exports/` and `.env`.
- Nothing user-specific in code. Properties and the chart of accounts are seed
  data loaded at runtime.
- Tests and the `demo` profile use fake data only. The demo profile uses its own
  database file, `landlordbooks-demo.db`.
- The live database lives in the OS app-data directory, never in a sync folder.
- Cross-platform: build paths with `java.nio.file.Path`. No hardcoded
  separators or drive letters.

## Database
- Every table is `STRICT`. `foreign_keys` is on for every connection (`DatabaseConfig`).
- Never edit a committed migration. Add a new one.
- Migrations seed system reference data (account types) only, never user data.

## Security
- The server binds to `127.0.0.1` only.
- Pin every dependency version. No new dependency without saying why.
- Known gap: no CSRF protection or Host-header check yet.

## How we work
- Small steps: propose, wait for approval, then implement.
- For each schema or design decision, explain the why and the tradeoff in a
  sentence or two.
