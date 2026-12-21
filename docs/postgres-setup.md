# Local PostgreSQL Setup Guide (Windows)

This guide sets up PostgreSQL 18.6 for **Krikbuzz Live** local development without hardcoding passwords in the repository.

## 1. Verify PostgreSQL Service

Ensure the PostgreSQL 18 service is running in Windows (`services.msc` -> `postgresql-x64-18` or via PowerShell):

```powershell
Get-Service -Name "*postgres*"
```

## 2. Create the Local Database

Connect to PostgreSQL using `psql` (you will be prompted for your `postgres` user password):

```powershell
psql -U postgres -h localhost -p 5432
```

Inside `psql`, create the database:

```sql
CREATE DATABASE krikbuzz_live;
\q
```

*(Optional)* If you prefer a dedicated non-superuser role for the app:

```sql
CREATE USER krikbuzz_user WITH PASSWORD 'your_chosen_local_password';
GRANT ALL PRIVILEGES ON DATABASE krikbuzz_live TO krikbuzz_user;
```

## 3. Configure Environment Variables

1. Copy `.env.example` to `.env` in the repository root.
2. Update `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` in `.env` with your local PostgreSQL credentials.
3. Load `.env` into your PowerShell 5.1 session before running the backend:

```powershell
Get-Content .env | Where-Object { $_ -and $_ -notmatch '^#' } | ForEach-Object {
  $name, $value = $_ -split '=', 2
  [System.Environment]::SetEnvironmentVariable($name.Trim(), $value.Trim(), 'Process')
}
```

4. Start the backend from `backend\`:

```powershell
.\mvnw.cmd spring-boot:run
```

Flyway will automatically apply `src/main/resources/db/migration/V1__foundation_init.sql` on startup.
