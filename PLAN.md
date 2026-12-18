# Project Manager

See [REQUIREMENTS_AUDIT.md](REQUIREMENTS_AUDIT.md) for outstanding requirements and risks before live use.

- [ ] 1. Foundation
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
- [ ] 3. Dashboard and reports
  - [x] Write project summaries, monthly comparison chart, custom dates and recent transactions
  - [x] Write supplier detail and weighted summary views
  - [x] Add all ten report views, contextual filters, supplier groups and subtotals, invoice navigation and multi-column export totals
  - [x] Separate credits from client balances, use configured contract flags and preserve historical classifications
  - [x] Dashboard charts, financial year presets, payment statuses, company report headers and printing
  - [x] Table pagination with full-result sorting and export
  - [ ] Interactive print verification
- [ ] 4. Supporting features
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
  - [ ] Verify full interactive GUI acceptance scenario and performance
- [ ] 6. Delivery
  - [x] Initial README and Windows verification workflow
  - [x] Build and launch a local portable Windows image with the Java 25 JetBrains Runtime
  - [x] User, database, development and Windows packaging guides
  - [x] Offline EXE with embedded MSI, file-by-file verification and shortcut selection checks
  - [ ] Demo profile, full JDK 25 jlink and WiX build, installation, upgrade and uninstall on clean Windows

## Build status

The unsigned test installer is dist/ProjectManager-1.0.0.exe. All 509 embedded files matched the portable image. Windows Installer administrative extraction stopped with access denied at InstallFinalize. Actual installation and removal remain unverified. See [Windows packaging](docs/WINDOWS.md).

Offline Maven verify passed all 21 tests, including existing ledger compatibility, pagination, navigation, discard prompts, Ctrl+S, chart switching and branded exports. The updated portable image in dist/ProjectManager launched against an isolated database and applied three migrations. The archive is dist/ProjectManager-1.0.0-portable-20261218.zip. Full JDK 25 packaging, WiX setup and Windows CI remain unverified.


