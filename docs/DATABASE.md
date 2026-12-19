# Database reference

The default ledger is `%LOCALAPPDATA%\ProjectManager\database\project.db`. The JVM property `projectmanager.data` overrides the parent data directory. SQLite uses WAL, enforces foreign keys and waits up to five seconds for locks. The application holds a workspace lock while open. Use Backup & Restore to obtain a consistent database and its files.

## Tables and relationships

Existing installations keep their original data directory if the new database is absent. Settings → About displays the active database. New archives use `database/project.db`. Restore accepts the previous archive name and format as well, subject to schema, integrity and precision checks.

| Table | Purpose and relationships |
|---|---|
| projects | Unique project code, client and site details, dates, contract, budget, status and independent archive flag |
| expenses | Project and expense category references, supplier, invoice number, date, amount, due date and notes |
| expense_items | Child lines of an expense. Each stores a material, quantity, unit, rate and rounded amount |
| expense_payments | Payments against an expense, each with a date, method, amount, reference and notes |
| income | Project receipts, income type, payment method and the historical contract classification |
| attachments | Exactly one expense or income owner, unique relative path and original filename |
| expense_categories, income_types, payment_methods, material_units | Configurable lists with archived entries. Material units are copied as text onto invoice lines |
| settings | Key and value pairs for company, precision, display and backup preferences |
| flyway_schema_history | Applied migration versions and checksums, maintained by Flyway |

Projects referenced by transactions cannot be deleted. Removing an expense cascades to its lines, payments and attachment metadata. Removing income cascades to attachment metadata. The attachment service manages the corresponding file copies, so avoid direct SQL deletion.

## Financial rules

Saving an invoice checks its stored line amounts against the invoice total. Backup creation extracts and checks the temporary archive before publishing it or rotating older copies. Allow free space in the workspace for the database snapshot and one uncompressed copy of the backup.

During restore, `restore.pending` identifies the directory holding the original database and attachments. The app removes this marker after the replacement passes validation. If the app stops mid-restore, the next startup takes the workspace lock and rolls back the swap before opening SQLite. Leave the marker and `previous-*` folders intact during recovery. Displaced files may remain there after rollback for inspection.

Money is stored as integer minor units with one scale per database. A scale of two stores 123.45 as 12345. The scale is locked while projects exist. Quantities and rates use decimal text. Each line is quantity times rate rounded half up at the configured scale. Invoice totals sum rounded lines. The weighted rate divides total line cost by total quantity for the same supplier, material and unit.

Income, invoiced costs and payments use their respective transaction dates within the inclusive period. Cash flow equals receipts less actual expense payments. Outstanding costs include invoices through the end date less payments through that date. Payment triggers reject overpayment and invoice reductions below payments already made.

Client balance equals contract value less contract-related receipts through the end date. Negative balances appear as credit per project before aggregation. Budget remaining equals estimated budget less cumulative invoiced expenses. Utilization is undefined for zero budgets.

## Migrations

The scripts in `src/main/resources/db/migration` create the schema, insert defaults and add indexes and payment guards. Add a new numbered migration for each schema change. Never edit an applied migration. Startup takes a SQLite snapshot in backups before upgrading a populated database and then runs Flyway. This pre-upgrade database copy excludes external files. Create a complete ZIP backup first.

Test new migrations against both a fresh directory and a copy of the previous version. Compare totals, attachments and payment limits after reopening. Restore requires a matching schema. When projects exist, scale must also match. An empty workspace can adopt the archived scale without converting amounts. Backup and restore check ledger dates, payment chronology and payment totals. To upgrade older data, restore with the matching application version first, close it, then let the newer version migrate a copy.
