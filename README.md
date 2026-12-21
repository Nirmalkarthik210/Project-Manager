# Project Manager

Offline, single-user Windows construction ledger. Version 1.0.4 is an unsigned Windows x64 release. Review [the requirements audit](REQUIREMENTS_AUDIT.md) before live use.

Project Manager uses Java 25, JavaFX, AtlantaFX, SQLite, Flyway, Apache POI, OpenPDF, Logback and Maven. See the [user guide](docs/USER_GUIDE.md), [database reference](docs/DATABASE.md), [development guide](docs/DEVELOPMENT.md) and [Windows packaging guide](docs/WINDOWS.md).

## Sign in

On the first launch after installation or upgrade, set a password of at least 15 characters for the single account `admin`. Complete setup yourself before sharing access. Close the application to sign out.

The salted password hash lives in `config/admin.key` under the workspace directory. A missing file starts setup again. The login does not encrypt data or protect against someone who can edit workspace files. Restrict access to the Windows profile, backups and exports.

## Development

Install a full JDK 25, set JAVA_HOME to that JDK and open pom.xml as a Maven project in IntelliJ IDEA. Select JDK 25 for both the project and Maven runner. Allow Maven Central access for the first dependency download. The GUI test needs a desktop session.

From PowerShell in the repository root run

```powershell
.\mvnw.cmd -B verify
.\mvnw.cmd javafx:run
```

The development entry point is com.projectmanager.Main. To use isolated data in IntelliJ add a VM option such as `-Dprojectmanager.data=D:\ProjectManagerTest`. New installations use `%LOCALAPPDATA%\ProjectManager\database\project.db`. If an earlier ledger exists and the new database is absent, Project Manager continues using that ledger in place. Check Settings → About for the active location. Logs are in the sibling logs directory. Never point tests at live data.

## Initial workflow

Projects, Expenses and Income have the business header. Dashboard has inline project, period and custom date controls. Choose All time to clear dates. Weeks begin Monday and financial year presets use the saved starting month. Ctrl+F focuses recent transaction search. Inside a report, choose Filters or press Ctrl+F. Use Reset filters to clear the shared selection. Settings and Backup & Restore work independently of these filters.

The monthly chart shows up to twelve months through the selected end month or the current month. Switch to Expense breakdown or Project comparison for the full selected period.

Reports use saved company details. PDFs include the company logo. Choose Print or press Ctrl+P and confirm to request printing through the default PDF application. If direct printing is unavailable, use the viewer’s print command. After export, choose Open file beside the save confirmation. Excel controls regional separators for numeric cells.

1. Add a project from Dashboard. Enter a unique project code, name, client, contract and budget.
2. Use Income to enter a client payment. Other Income leaves the contract balance unchanged.
3. Select Expenses and add an expense. Materials requires a supplier, invoice number and at least one line. Enter quantity, unit and rate. The invoice total is calculated from rounded lines.
4. Select an invoice on Expenses and choose Record payment. The balance shown in the payment dialog includes all payments, even those outside the table date filter.
5. Select a row in Expenses or Income and choose Edit or Delete. For corrections to paid amounts, open Payment history and select the individual payment. Invoice edits preserve payments. Deleting the entire invoice also deletes its material lines and payments.
6. Open Reports and choose a report card. Set the project and date range, then use the available filters. Client balances and outstanding expenses use the end date only. Cash flow counts payments by payment date. Income vs expenses compares receipts with invoiced expenses.
7. Choose Supplier-wise materials for detailed lines or weighted averages per supplier, material and unit. Double-click a detail row to edit its invoice. Excel and PDF exports include all filtered rows, even when a supplier is collapsed. Use the supplier filter to export one supplier.

Amounts use two decimal places by default. Dates are inclusive. Income and expenses use transaction dates. Cash flow uses actual payment dates. Balances include prior activity through the selected end date. Search on Dashboard filters recent activity only.

## Project layout

- src/main/java/com/projectmanager contains startup, controllers, database setup, JDBC repository, financial calculations and Excel export.
- src/main/resources contains FXML, CSS, Logback and versioned SQL migrations.
- src/test/java contains financial, Excel, persistence and window tests.
- .github/workflows/windows.yml runs Maven verification on a Windows runner when pushed to GitHub.

## Windows development build

See [GitHub releases](https://github.com/Nirmalkarthik210/Project-Manager/releases) for published builds. The 1.0.4 installer bundle is named `ProjectManager-1.0.4-Windows-x64.zip` and includes the user guide. Windows may show an unknown publisher warning for unsigned builds.

For portable use, extract `dist\Unsigned-1.0.4\ProjectManager-1.0.4-portable.zip` and run ProjectManager.exe inside the extracted ProjectManager folder. Keep the app and runtime folders beside it. This local test build uses Temurin JDK 25 jlink and jpackage with a bundled Java 25 runtime. It stores data separately under the Windows user profile. Back up existing data before testing.

Use Collapse to switch to icon navigation. Hover over an icon to read its label. Closing the main window saves sidebar state, size, position and maximization locally. Tables with over 100 rows have Previous and Next controls. Sorting, totals and exports cover all matching records.

On Dashboard, Projects, Expenses and Income, use Ctrl+N for a project, Ctrl+E for an expense and Ctrl+I for income. Ctrl+S saves an open entry form or the current settings section. Esc cancels an entry dialog. When asked to discard changes, choose Cancel to keep editing.

## Setup and backups

On first launch with an empty workspace, enter your company, currency, decimal places, date format and backup folder. Choose precision before adding a project. Changing the currency label does not convert amounts. Settings saves company information, logo, theme, number format, financial year start and default project. Use Categories to add, rename, archive or reactivate options.

Choose Backup & Restore to create a ZIP on a separate drive. To enable automatic backups, select a folder, check the startup option, choose Daily or Weekly and save. The app checks the schedule on launch. It keeps the latest 30 automatic copies by default and leaves manual copies alone. History lists files in the selected folder. Check the destination again after restoring to another computer.

Restore requires a matching schema. An empty workspace can adopt the backup's currency precision after confirmation. If projects exist, precision must match. Use a separate empty workspace for a different precision. Restore validates and stages files before asking for confirmation. A safety ZIP is saved in the local backups directory before replacement. Keep only application-managed files in database and attachments, as restore replaces both directories.

For a production build with a full Windows JDK 25 set JAVA_HOME and run `build-windows.bat`. To also request the setup executable, install a compatible WiX toolset such as WiX 3.14 with candle and light on PATH and run `build-windows.bat installer`. Each build prints its own output path under target. These production packaging commands remain unverified.

See [PLAN.md](PLAN.md) for remaining scope.

## Troubleshooting

- If startup fails, close other instances and check `%LOCALAPPDATA%\ProjectManager\logs\application.log`. Keep the database and any WAL files together.
- If Maven reports an unsupported release, compare `java -version` and `.\mvnw.cmd -v` with the JDK selected in IntelliJ. Use JDK 25 for both compilation and Maven.
- If a restore is rejected, check schema version, currency precision and the presence of the linked files. Preserve the source archive and try a known good backup in an isolated directory.
- If Windows setup fails, see the log path shown by the installer. The portable folder can run independently of Windows Installer.

## Transaction attachments

Save the expense or income record, select its row and choose **Attachments**. Use **Add** to copy a PDF, JPG, JPEG or PNG into the application folder. Select a saved copy to open, replace or remove it. Removing a transaction also removes its managed copies. Your original files stay in place. Backups include the saved copies.

