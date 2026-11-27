# Java Incident Manager

Desktop help-desk application for reporting, assigning and tracking IT incidents, built with **Java 21**, **JavaFX** and **MariaDB/MySQL** using a layered architecture (View → Controller → Service → DAO).

Users report incidents, an administrator assigns them to technicians, and technicians resolve them. Every state change is recorded in an audit history.

## Features

- **Role-based access:** `ADMIN`, `TECNICO` (technician) and `USUARIO` (end user), enforced in the service layer, not only in the UI.
- **Incident lifecycle** with a validated state machine:
  `PENDIENTE → EN_PROCESO → RESUELTO → CERRADO`, plus a direct close from `EN_PROCESO`.
- **Audit trail:** every transition is stored in `historial_estados` with who made it and when. Resolution time is also recorded.
- **Comments** on incidents. The resolution is saved as a comment.
- **Reports:** count cards, a pie chart by priority, a bar chart by state and a list of recent incidents, scoped to the viewer's role.
- **Security:**
  - Passwords hashed with BCrypt (cost 12).
  - Accounts lock after 5 failed logins, and the response time is the same whether or not the email exists.
  - All queries use prepared statements.
  - Credentials come from environment variables.
  - The last administrator cannot be removed.
- **Self-initialising database:** the schema is created from `db/schema.sql` on first run, and older databases are migrated automatically.

## Tech stack

| Area | Technology |
|---|---|
| Language | Java 21 |
| UI | JavaFX 23 |
| Database | MariaDB 10.5+ / MySQL 8 (JDBC + HikariCP) |
| Security | jBCrypt |
| Build and tests | Maven, JUnit 5 |

## Getting started

```bash
export DB_USER="incidentes" DB_PASS="change-me" ADMIN_INITIAL_PASSWORD="Admin123@"

# Arch or Debian/Ubuntu: installs JDK, Maven and MariaDB, creates the DB and the user, then runs the app
./scripts/setup.sh

# ...or, with an existing database:
export DB_URL="jdbc:mysql://localhost:3306/sistema_incidentes?serverTimezone=UTC"
mvn clean javafx:run
```

Log in as `admin@sistema.in` with the password you set in `ADMIN_INITIAL_PASSWORD`.

Run the tests (no database needed, since the DAOs are replaced by in-memory fakes):

```bash
mvn test
```

The full user guide, in Spanish, is in [docs/MANUAL_USUARIO.md](docs/MANUAL_USUARIO.md).

## Project structure

```
src/main/java/com/incidentmanager/
├── Main.java            JavaFX entry point
├── view/                Login, dashboard, incidents and reports screens
├── controller/          Session handling and input validation
├── service/             Business rules: permissions, state machine, audit trail
├── dao/  dao/impl/      DAO interfaces and their JDBC implementations
├── model/  model/enums/ Entities and enums (state, priority, role)
├── exception/           Domain exceptions
└── util/                Connection pool, schema loader and migrations, validators
src/main/resources/db/schema.sql   Single source of truth for the schema
src/test/java/...                  JUnit 5 tests with in-memory DAOs
```

## Roadmap

Planned improvements are listed in [ROADMAP.md](ROADMAP.md) (in Spanish). They include SLAs by priority, PDF and Excel export, resolution metrics, and a REST API with a web frontend.

## Credits

This project started as a university team project at UCSM (May 2026) and is now maintained by Santiago.

| Member | Contribution |
|---|---|
| **Santiago Cusirramos** ([@SantiagoCusirramos](https://github.com/SantiagoCusirramos)) | Domain models, DAO interfaces, initial SQL schema, README and user manual. Current maintainer |
| **Ángel Salas Zapata** ([@AngelSalasZapata](https://github.com/AngelSalasZapata)) | Admin user management, permission adjustments in the views, login and database connection fixes, first version of the manual |
| **Fabián Huamani** ([@genarovvv](https://github.com/genarovvv)) | Security hardening of the services (BCrypt, login lockout, authorization), setup scripts and build configuration |

The full commit history is preserved, so `git log --follow <file>` shows who wrote what.
