# Development guide

Use JDK 25 and the Maven wrapper from the repository root. Run `.\mvnw.cmd -B verify` in a Windows desktop session and `.\mvnw.cmd javafx:run` for interactive work. For manual tests, set the JVM property `-Dprojectmanager.data=D:\ProjectManagerTest` in the IntelliJ run configuration. Use a new disposable directory.

## Code map

| Location | Responsibility |
|---|---|
| Main and ProjectManagerApp | Data paths, logging, application lock, startup and JavaFX lifecycle |
| database | SQLite connection setup, pre-upgrade snapshot and Flyway |
| repository | Ledger transactions, immutable snapshots and settings persistence |
| service | Decimal calculations, attachment copies, backup creation and staged restore |
| controller | Workspace navigation, forms, settings, chart rendering, pagination and edit guards |
| report | Filtered report rows, totals, company profile and Excel and PDF writers |
| src/main/resources | Workspace and page FXML, CSS, icons, logging and SQL migrations |
| packaging | Offline Windows Installer creation and payload verification |

## Page boundaries

Workspace owns navigation, shared project and date filters, background work and report actions. PageLoader mounts the dashboard, report catalog, settings and backup layouts. RecordsPage shares the list layout across Projects, Expenses and Income. Project details, forms and report detail tables are still built in Java. Add a new page controller and FXML in the corresponding packages and exercise navigation in WorkspaceTest.

## Temporary demo ledger

With JDK 25 on PATH, run the following from the repository root after extracting the 1.0.2 portable folder to the indicated location. DemoData is a test-only entry point. It requires a new directory and leaves installed data alone.

```powershell
.\mvnw.cmd -B test-compile
$demo = Join-Path $PWD ("target\demo-" + [guid]::NewGuid())
$cp = 'target\test-classes;dist\RC-1.0.2\ProjectManager\app\*'
java -cp $cp com.projectmanager.DemoData $demo
java "-Dprojectmanager.data=$demo" -cp $cp com.projectmanager.Main
```

## Make changes

1. Locate the requirement and add a focused regression test. Use a temporary database for persistence tests.
2. For a schema change follow [Database migrations](DATABASE.md#migrations). Update snapshot readers and all insert and update paths together.
3. Put calculations in FinancialCalculationService. Use BigDecimal for financial values. Perform database and file writes through the background task path. Capture form values before leaving the JavaFX thread.
4. Wire controls in Workspace or the relevant form. Check keyboard access, cancellation, disabled states, both themes and small windows.
5. Verify the full suite, then check the [Windows build](WINDOWS.md) when changing dependencies, resources or launch behavior.

## Add a report

Add a FinancialReports.Type with title, description, icon and date semantics. Build its rows and primary total from the supplied snapshot and selected projects. Use typed dates and decimal cells. Update Workspace.reportPage for contextual selectors and special layouts. Ensure rate and quantity columns are excluded from monetary sums.

Test a period with activity before and after its boundaries, a partial payment, an empty result and at least two projects. Compare the preview against both exports. Use TablePages.rows for complete filtered results. The supplier report has separate detail and summary views, so test both if material calculations change.
