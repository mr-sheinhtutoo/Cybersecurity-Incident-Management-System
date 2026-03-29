# Cybersecurity Incident Management System (SOC CLI)

A Java CLI Security Operations Center simulator for DB201.

The system is menu-driven, modular, and object-oriented, covering incident operations, reporting, audit trails, and local JSON persistence.

## Overview

This project supports:

- Access flow with login and analyst self-signup
- Incident lifecycle operations (create, assign, escalate, close, reopen, false-positive)
- Search and filtering by SOC-relevant criteria
- Summary and operational reports with CSV export
- Full audit logging of sensitive actions
- Local JSON database persistence with backup/restore/import/export/validation/recovery

## Tech Stack

- Language: Java
- Interface: Console / CLI
- Data storage: Local JSON file (`soc_data.json`) through `LocalJsonDatabaseStorage`

## Project Structure

```text
src/
  soc/
    Main.java
    Menu.java
    FakeDatabase.java
    LocalJsonDatabaseStorage.java
    enums/
      Severity.java
      Priority.java
      Status.java
      Role.java
    models/
      Incident.java
      User.java
      Note.java
      AuditLog.java
    services/
      IncidentService.java
      UserService.java
      ReportService.java
      SearchService.java
      AuditService.java
```

## Features

### Authentication and Access

- Login for existing users
- Self-signup flow for analyst accounts
- Admin role for privileged user management
- Last-login visibility in access flow

### Incident Operations

- Create, update, delete incidents
- Assign and reassign analysts
- Escalate to priority P1
- Change status manually
- Close, reopen, and mark false positive
- Add notes and tags
- Link related incidents

### Search and Reporting

- Search by ID, severity, analyst, status, tag, and date
- Filters for open, critical, and escalated incidents
- Dashboard with key SOC metrics
- Reports: summary, by severity, by analyst, critical, and daily
- CSV export for reports and audit logs

### Database Operations

- Save current state to `soc_data.json`
- Create/list/delete backups in `backups/`
- Restore from selected backup or latest backup
- Import/export JSON database files
- Validate current database or any JSON file
- Recover from latest backup

### Command Mode

Available in Incident Management:

- `incident list`
- `incident show <id>`
- `incident create`
- `incident assign <id> <analyst>`
- `incident close <id>`
- `incident reopen <id>`
- `incident escalate <id>`
- `incident false-positive <id>`
- `incident status <id> <STATUS>`
- `db save`
- `db backup <label>`
- `db backups`
- `db restore <backup-file>`
- `db restore-latest`
- `db delete-backup <backup-file>`
- `db export <file-path>`
- `db import <file-path>`
- `db validate`
- `db validate-file <file-path>`
- `db recover`
- `db status`
- `report export critical`
- `report export daily <yyyy-MM-dd>`
- `audit export all`
- `audit export actor <username>`
- `audit export action <keyword>`
- `audit export date <yyyy-MM-dd>`

## SOC Workflow

### Access Workflow

1. Start application
2. Login or sign up
3. Enter SOC dashboard
4. Use modules
5. Logout or exit

### Incident Workflow

1. Create incident
2. Set severity and priority
3. Assign analyst
4. Investigate with notes/tags
5. Escalate if needed
6. Close/reopen/false-positive
7. Review audit log entries

### Evidence Workflow

1. Open Reports or Audit Logs
2. Filter required data
3. Export CSV evidence files
4. Backup database JSON snapshot

## Demo Accounts

- `admin / admin123` (ADMIN)
- `john / soc123` (ANALYST)
- `mike / soc123` (ANALYST)

## Local Runtime Files

Generated during execution:

- `soc_data.json`
- `backups/*.json`
- `exports/*.csv`
- compiled classes in `out/`

These files are for runtime and should not be committed to source control.

## Setup

### Prerequisites

- Java JDK 17 or newer
- PowerShell (Windows) or any shell with equivalent Java commands

### Build

From project root:

```powershell
javac -d out (Get-ChildItem -Recurse -Filter *.java .\src | ForEach-Object { $_.FullName })
```

### Run

```powershell
java -cp out soc.Main
```

## GitHub Upload Setup

1. Ensure `.gitignore` is present (already included in this project setup)
2. Compile and run once to verify build
3. Initialize and push repository:

```powershell
git init
git add .
git commit -m "Initial commit: SOC CLI Incident Management System"
git branch -M main
git remote add origin <your-repo-url>
git push -u origin main
```

## DB201 Notes

- Separation of concerns: menu/controller vs service vs models
- SOC-style lifecycle with realistic operations
- Local persistence and backup tooling for operational continuity
