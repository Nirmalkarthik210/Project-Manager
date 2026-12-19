# Project Manager

See [REQUIREMENTS_AUDIT.md](REQUIREMENTS_AUDIT.md) for outstanding requirements and risks before live use.

- [x] 1. Foundation
  - [x] Add Maven configuration and wrapper, local paths, rolling logging and SQL migrations
  - [x] Write JavaFX startup, FXML window, navigation and light theme
  - [x] Resolve pinned dependencies, verify startup and add dark mode
  - [x] Restrict business header to Projects, Expenses and Income. Use local filters on Dashboard and report details. Bypass date validation on utility pages.
  - [x] Saved application preferences and financial year presets
  - [x] Collapsible navigation, saved window geometry, loading indicator, Ctrl+S and discard warnings
- [ ] 2. Core finances
  - [x] Write project creation, editing and archiving, income and invoice entry, material lines and payment history
  - [x] Implement decimal calculations, period flows, cumulative balances and payment limits
  - [x] Edit and delete transaction records, correct payments and restrict project deletion
  - [x] Save and edit client contact details, site, description, notes and dates. Validate completion dates against the start date.
  - [x] Add project status and archive filters, Excel and PDF exports, five detail tabs, budget utilization and warnings
  - [ ] Verify the expanded project form and exported project files interactively
- [x] 3. Dashboard and reports
  - [x] Write project summaries, monthly comparison chart, custom dates and recent transactions
  - [x] Write supplier detail and weighted summary views
  - [x] Add all ten report views, contextual filters, supplier groups and subtotals, invoice navigation and multi-column export totals
  - [x] Separate credits from client balances, use configured contract flags and preserve historical classifications
  - [x] Dashboard charts, financial year presets, payment statuses, company report headers and printing
  - [x] Table pagination with full-result sorting and export
  - [x] Digital output checks for Excel and PDF. Physical printing excluded by user request.
- [x] 4. Supporting features
  - [x] Excel export for expenses, income and supplier tables
  - [x] PDF table exports, manual backup, staged restore, pre-restore safety copy
  - [x] Reject backup destinations inside managed directories and guard existing ZIP archives during restore
  - [x] Expense due dates, invoice, income and payment notes, transaction filters, payment badges and income payment methods
  - [x] Add, open, replace and remove saved transaction attachments and test linked backup recovery
  - [x] First-launch setup, company logo, application preferences, list management and precision lock
  - [x] Startup backups, retention, folder history and saved destination
  - [x] Company branding, project subtotals and opening exported files
- [ ] 5. Verification
  - [x] Run FinanceTest and ExportTest with JDK 25 and cached JUnit 5 libraries (4 passed)
  - [x] Independently run SQL migrations, constraints, activity query and reopen checks on temporary SQLite
  - [x] Run LedgerTest and WorkspaceTest including backup recovery and invalid ZIP rejection
  - [x] Inspect rendered dashboard and expenses at 1200 × 650 and a populated material invoice dialog
  - [x] Exercise the financial workflow through JavaFX dialogs and measure navigation with 40,000 entries
  - [ ] Verify native pickers and multi-monitor scaling on Windows
- [ ] 6. Delivery
  - [x] README and local Windows verification scripts
  - [x] Build and launch a local portable Windows image with the Java 25 JetBrains Runtime
  - [x] User, database, development and Windows packaging guides
  - [x] Offline EXE with embedded MSI, file-by-file verification and shortcut selection checks
  - [x] Development-only demo generator and full JDK 25 jlink, jpackage and WiX builds
  - [ ] Install, upgrade, remove and reinstall on clean Windows

## Build status

19 December 2026. The latest build is in dist/RC-1.0.2. Maven verify passed all 31 tests using Temurin JDK 25.0.5.1. The portable ZIP and administratively extracted MSI each matched all 271 files. A 1.0.1 to 1.0.2 launch test preserved all 12 tables. See [Windows packaging](docs/WINDOWS.md) for lifecycle tests and [the current comparison](REQUIREMENTS_AUDIT.md) for remaining gaps.
