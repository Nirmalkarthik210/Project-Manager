# Project Manager 1.0.2 requirements comparison

Reviewed 19 December 2026 against [REQUIREMENTS.md](REQUIREMENTS.md). This release candidate passed local application and package checks. It has not been certified for live deployment.

## Release decision

The main remaining release test is a real installation, upgrade, removal and reinstall in a clean Windows account. Only package verification and administrative extraction ran locally. The offline installer is unsigned. Optional signing was implemented but the computer has no qualifying signing key. The separate WiX build produced ICE61 and ICE69 warnings. Use the offline family for upgrade testing. Do not mix installer families.

The user requested digital output only. No physical print job was issued. The following comparison distinguishes implemented features from tests that still require a device, account or manual interaction.

## Comparison by section

| Section | Implementation and evidence | Remaining work or limits |
|---|---|---|
| 1. Technology | Java 25, JavaFX 25, Maven wrapper, AtlantaFX, FXML, SQLite, Flyway, POI, OpenPDF, Logback and Ikonli. Full JDK 25 build passed. | Printing delegates to the Windows PDF handler. |
| 2. Objectives | Offline, single-user project ledger with invoice items, payments, receipts and reports. | Live deployment depends on lifecycle checks. |
| 3. Architecture | Typed project and payment statuses. FinancialCalculationService now handles invoice validation and common payment classification. Background tasks handle ledger writes, backups and file generation. | Workspace still coordinates report details. Some validation remains in forms and repositories. Report previews and export row capture still run on the UI thread. |
| 4. Project structure | Maven sources, resources, test-only generator, migrations, packaging scripts and guides. | No additional supplier or inventory module was introduced. |
| 5. Interface | Theme switching, responsive containers, compact sidebar, icons, saved geometry and keyboard controls. Both themes exercised in form tests. | Verify contrast, keyboard-only use, display scaling and multiple monitors. |
| 6. Layout | Workspace shell plus five FXML layouts covering all seven main destinations. RecordsPage is shared by three operations pages. | The approved header exception is described below. Some detail layouts remain Java-built. |
| 7. Dashboard | Eight cards, three charts, date presets, shortcuts, recent activity and payment state. Tests cover project and period filters and searching beyond the first 20 entries. | No end-to-end screen paint latency measurement. |
| 8. Projects | CRUD, status, archive, dates, project details, budget warnings and exports. Tests cover ledger edits, form creation and the five tabs. | Manually review all optional fields and exported project list layout. |
| 9. Expenses | Entry, edits, payment history, partial and final payments, filters, badges, attachments and overpayment rejection. | Verify native picker workflow on the target desktop. |
| 10. Materials | Editable suggestions deduplicate whitespace and case variants. Saved custom units reappear. Totals use rounded lines. Rate mismatch and stored sum checks run on backup and restore. | Custom units are derived from existing lines unless configured in Settings. |
| 11. Income | Typed receipts, methods, contract flags, warning and credit handling, CRUD and attachments. | Confirm external viewers for each image format. |
| 12. Reports | Ten reports with contextual filters, date rules and digital exports. Nine standard reports have column-total readback tests in both formats. | Full combinations of every selector were not exhaustively tested. |
| 13. Supplier report | Detailed and weighted summary views, unit separation, collapsible subtotals, 10 suppliers per page, invoice navigation and full-result exports. Tested 200 suppliers and both preview modes. | Manually inspect long text on different displays. |
| 14. Financial rules | BigDecimal, integer minor units, HALF_UP rounding, scale lock, inclusive dates, zero budgets, client credits and payment limits. Mandatory figures passed. | No financial discrepancy observed in tested scenarios. |
| 15. Database | SQLite WAL, foreign keys, transaction guards, three Flyway migrations, prepared statements and pre-upgrade snapshot. | Test interrupted migration on a disposable Windows machine. |
| 16. Storage | Per-user paths, earlier ledger compatibility, isolated override, relative attachment paths and generated filenames. PDF restore was byte-identical. | Test external-drive disconnection. |
| 17. Settings | Setup, company details and logo, currency, scale, dates, themes, default project and reference lists. | Verify initial setup and logo picker on a clean desktop. |
| 18. Backup | Snapshot ZIP, schema and content checks, safety backup, startup recovery, manual history, optional daily or weekly retention. Failed swaps and interruption states simulated. | Test power loss or forced process interruption on a disposable system. Automatic backups require enabling. |
| 19. Exports | Styled XLSX, date and numeric cells, formula-safe text, embedded PDF font, rupee formatting, subtotals, page numbering and repeated headers. Sample PDF passed to Windows viewer. | No physical printing requested. Digital checks do not prove every printer or regional configuration. |
| 20. Validation | Searchable project and transaction selectors, editable suggestions, required fields, save and discard guards, shortcuts and pagination. | Validate full keyboard traversal and screen-reader behavior manually. |
| 21. Reliability | Rolling logs with configurable retention, transaction rollback, error handling and backup and recovery events. | Check external failures and operational logs before deployment. |
| 22. Testing | 31 tests passed, zero failures, errors or skips. JavaFX forms, SQLite restore, export readback and large dataset tests ran with disposable data. | Local verification only. No hosted Windows CI run. |
| 23. Packaging | Temurin 25 jlink and jpackage, bundled runtime, portable ZIP, offline setup and separate WiX EXE. All 271 files matched. | Real installer lifecycle, WiX warnings and publisher signing remain open. |
| 24. Documentation | README, database, development, user and Windows guides updated. | Revisit after lifecycle testing. |
| 25. Plan | [PLAN.md](PLAN.md) records implemented phases and remaining verification. | Delivery is still open. |
| 26. Final instructions | Development-only DemoData, empty production defaults, earlier data preserved, executable, checksums and instructions supplied. | No automatic replacement of existing business data. |

## Test evidence

| Acceptance metric | Before settlement | After settlement |
|---|---:|---:|
| Income | 300,000 | 300,000 |
| Expenses | 100,000 | 100,000 |
| Paid | 80,000 | 100,000 |
| Outstanding | 20,000 | 0 |
| Cash flow | 220,000 | 200,000 |
| Client balance | 700,000 | 700,000 |
| Budget remaining | 700,000 | 700,000 |
| Material purchases | 55,000 | 55,000 |

The JavaFX workflow rejected a 20,001 payment, accepted 20,000 and checked dashboard totals after reopening and restoring. The attachment and restore steps used the application services. A separate packaged launch check opened a disposable ledger in 1.0.1 and twice in 1.0.2. All 12 tables matched and SQLite integrity and foreign-key checks passed.

The final local 40,000-entry run measured 326 ms for SQLite loading, 237 ms for verified backup and 171 ms for inspection and restore. Three JavaFX navigation rounds measured 33-49 ms for expenses, 92-156 ms for suppliers and 36-45 ms for the dashboard through CSS and layout. These are local observations, not performance guarantees.

See [FinancialWorkflow.java](src/test/java/com/projectmanager/FinancialWorkflow.java), [LargeLedgerTest.java](src/test/java/com/projectmanager/LargeLedgerTest.java), [ReportsTest.java](src/test/java/com/projectmanager/ReportsTest.java), [RecoveryTest.java](src/test/java/com/projectmanager/RecoveryTest.java) and [Windows verification instructions](docs/WINDOWS.md).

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
