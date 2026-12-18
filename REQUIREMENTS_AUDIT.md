# Project Manager requirements audit

Reviewed 18 December 2026 against [REQUIREMENTS.md](REQUIREMENTS.md). The review covers the source, Maven tests and selected JavaFX screens. It does not certify production readiness.

## Header correction (§6)

The updated instruction limits the section 6 business header to Projects, Expenses and Income. Standalone page titles remain for orientation. This is a deliberate refinement of the original shared layout.

| Page | Business header | Available controls |
|---|---|---|
| Projects, Expenses, Income | Shown | Date, project picker, Add Expense, Add Income, search, dates and reset |
| Dashboard | Hidden | Project, period, custom dates, search and shortcuts for new projects, expenses, income and reports. |
| Reports catalog | Hidden | Find a report |
| All ten report views | Hidden | Filters for project, dates and search, plus report-specific selectors. Cumulative reports use the end date only. |
| Settings, Backup & Restore | Hidden | Utility controls only. Invalid financial dates do not block these pages. |

WorkspaceTest checks visibility and layout participation across all seven pages and opens every report. The project and date selections are shared across financial views. Ctrl+N, Ctrl+E and Ctrl+I work on Dashboard and operations pages. Ctrl+F focuses Dashboard transaction search or catalog search and opens the filter dialog in report details.

Dashboard quick actions are separate from the business header.

## Implementation update

All ten reports now have dedicated views, project and date filtering and Excel and PDF export. The supplier report includes expandable groups, subtotals, supplier and material selectors, and invoice editing by double-click. Filters vary by report. Company details, generation time and printing through the default PDF application are available.

The dashboard and project list now separate credits from amounts due. Income warnings use the configured contract flag, and editing the same income type preserves its historical classification. Backup creation rejects managed directories. Restore stops if it finds ZIP files there. Cancelled restores and refresh failures have distinct messages.

## Remaining checks before live use

- Verify interrupted restore recovery and failed swaps, incompatible schemas, archive traversal, missing attachments and automatic retention.
- Reconcile stored material lines against invoice totals after edits and restore. Currency precision is locked while projects exist.
- Complete the interactive acceptance workflow with real linked attachments and compare all report totals after reopening and restoring.
- Run performance checks for large transaction histories and many supplier groups.

## Other gaps by section

| Sections | Remaining work |
|---|---|
| 1–4 Architecture | Split the single workspace into page FXML and controllers. Move business rules out of forms and the JDBC repository. Add typed project and payment statuses. |
| 5–6, 20 Interface | Added collapsible navigation, saved window geometry, navigation tooltips, in-memory paging, loading indicator, unsaved-change warnings and Ctrl+S. Verify scaling, multi-monitor behavior, keyboard access and both themes. |
| 7 Dashboard | Three charts, tooltips, card icons, supporting labels, payment status and quick actions implemented. Verify compact layouts and large project counts. |
| 8 Projects | Project fields, date validation, status and archive filters, filtered Excel and PDF exports, five detail tabs, budget utilization and warnings are implemented. Detail entry uses the selected project in the business header. Verify the expanded form, transaction entry and exported files interactively. |
| 9–11 Transactions | Added due dates, notes, income payment methods, status badges, filters and attachments. Search uses displayed transaction fields. Verify file selection and opening with desktop viewers, improve autocomplete and reuse custom units. |
| 12–13 Reports | Verify filtered totals for every report, large supplier groups and actual printing on Windows. |
| 14 Financial rules | Core money calculations use BigDecimal and integer minor units with a precision lock. Add reconciliation of stored invoice lines and broader zero-budget and date-boundary tests. |
| 15–17 Storage and settings | Setup, logo, company profile, display preferences, default project, saved theme and list management implemented. Verify first launch, logo selection and date formats interactively. |
| 18 Backup | Saved destination, opt-in daily or weekly startup backup, retention, folder history and last backup date implemented. Verify external-drive failures and recovery on Windows. |
| 19 Exports | Company details, PDF logo, supplier and project subtotals, printing and opening files implemented. Check regional currency symbols, long values and preview parity for every report. |
| 21–22 Reliability | Test large datasets and avoid repeated full-ledger scans on the UI thread. |
| 23–26 Delivery | Branded portable build launched with a temporary database. Verify full JDK 25 jlink runtime, WiX installer, shortcuts, upgrade and uninstall preservation. Complete documentation and optional development-only demo data. Windows CI remains unverified. |

## Evidence

- UI and filtering are in src/main/java/com/constructionmanager/controller/Workspace.java and Forms.java, with the shared layout in src/main/resources/fxml/workspace.fxml.
- Data and calculations are in repository/Ledger.java, service/FinancialCalculationService.java and the SQL migrations.
- Recovery and exports are in service/Backups.java, report/ExcelReport.java and report/PdfExport.java.
- Tests are under src/test/java/com/constructionmanager. The build script is build-windows.bat.

