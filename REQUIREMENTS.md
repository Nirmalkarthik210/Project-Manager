Act as a senior Java software architect and desktop application

developer.



Develop a complete, production-ready Windows desktop application

called "Project Manager" for managing construction projects,

expenses, income, payments, and financial reports.



The application is intended for a construction contractor who needs

a simple, reliable, and professional financial management system.



I have experience in Java, so keep the code clean, understandable,

maintainable, and easy to extend.



The application must work completely offline, store data locally,

and be distributable as a Windows executable (.exe) with a bundled

Java runtime.



Do not build a web application.



============================================================

1\. TECHNOLOGY STACK

============================================================



Use the following technologies:



Core:

\- Java 25 LTS

\- JavaFX 25

\- Maven

\- FXML for UI layouts

\- JavaFX CSS for custom styling

\- AtlantaFX for modern UI themes

\- Ikonli for icons

\- Scene Builder compatible FXML files



Database:

\- SQLite

\- Xerial SQLite JDBC Driver

\- Plain JDBC using the Repository/DAO pattern

\- Flyway with SQLite support for database migrations



Reports:

\- Apache POI for Excel (.xlsx) exports

\- OpenPDF for PDF reports

\- JavaFX Charts for dashboard visualizations

\- JavaFX PrinterJob where appropriate for printing



Utilities:

\- SLF4J and Logback for logging

\- JUnit 5 for unit and integration testing

\- Jackson for JSON configuration and backup metadata if required



Packaging:

\- jpackage for Windows executable and installer generation

\- jlink for generating a bundled Java runtime



Development:

\- IntelliJ IDEA compatible Maven project

\- Maven Wrapper (mvnw and mvnw.cmd)

\- Git-compatible project structure



Use stable, mutually compatible dependency versions.

Verify dependency availability and compatibility before using them.

Pin dependency versions in pom.xml.



Do not use:

\- Spring Boot

\- Hibernate

\- JPA

\- External database servers

\- REST APIs

\- Microservices

\- Electron

\- Browser-based UI

\- Cloud services



Keep the application lightweight and avoid unnecessary frameworks.



============================================================

2\. APPLICATION OBJECTIVES

============================================================



The application should allow users to:



\- Manage multiple construction projects.

\- Record project expenses.

\- Record client payments and other income.

\- Track paid, partially paid, and unpaid expenses.

\- Track outstanding client payments.

\- Monitor project budgets.

\- View financial summaries.

\- Generate supplier-wise material reports.

\- Generate project-wise financial reports.

\- Export reports to Excel and PDF.

\- Attach invoices and receipts.

\- Back up and restore all application data.

\- Use the application without an internet connection.



The application is initially designed for a single user.



Do not implement authentication, user roles, or login screens

unless requested later.



============================================================

3\. APPLICATION ARCHITECTURE

============================================================



Use a clean, layered architecture with clear separation of concerns.



Presentation Layer:

\- JavaFX

\- FXML

\- CSS

\- Controllers

\- Reusable UI components



Service Layer:

\- Business logic

\- Financial calculations

\- Input validation

\- Transaction management

\- Report generation



Repository Layer:

\- JDBC database operations

\- Prepared statements

\- CRUD operations

\- Report queries



Database Layer:

\- SQLite

\- Schema management

\- Database migrations

\- Database connections



Follow these rules:



\- Controllers must not contain SQL queries.

\- Controllers should contain minimal business logic.

\- Services must not depend directly on JavaFX UI components.

\- Repositories should only handle data access.

\- Keep financial calculations centralized.

\- Use constructor-based dependency injection where practical.

\- Avoid unnecessary global mutable state.

\- Use Java records for immutable DTOs where appropriate.

\- Use enums for internal fixed statuses.

\- Use LocalDate for business dates.

\- Use BigDecimal for monetary and quantity calculations.

\- Use try-with-resources for JDBC resource management.

\- Use database transactions for related operations.

\- Never block the JavaFX Application Thread with long-running work.

\- Use JavaFX Task or Service for database-intensive operations,

&#x20; report generation, backups, and file operations.



The architecture should allow SQLite to be replaced with another

database in the future without rewriting the UI or business logic.



============================================================

4\. PROJECT STRUCTURE

============================================================



Use the following Maven project structure or a closely related

structure:



project-manager/

│

├── pom.xml

├── mvnw

├── mvnw.cmd

├── .mvn/

├── .gitignore

├── README.md

│

├── src/

│   ├── main/

│   │   ├── java/

│   │   │   └── com/constructionmanager/

│   │   │       ├── Main.java

│   │   │       ├── ProjectManagerApp.java

│   │   │       │

│   │   │       ├── config/

│   │   │       ├── controller/

│   │   │       ├── model/

│   │   │       ├── dto/

│   │   │       ├── enums/

│   │   │       ├── repository/

│   │   │       ├── service/

│   │   │       ├── database/

│   │   │       ├── report/

│   │   │       ├── validation/

│   │   │       ├── exception/

│   │   │       └── util/

│   │   │

│   │   └── resources/

│   │       ├── fxml/

│   │       ├── css/

│   │       ├── icons/

│   │       ├── images/

│   │       ├── fonts/

│   │       ├── db/migration/

│   │       └── logback.xml

│   │

│   └── test/

│       └── java/

│

├── packaging/

│   ├── windows/

│   ├── build-windows.bat

│   └── app-icon.ico

│

└── docs/

&#x20;   ├── INSTALLATION.md

&#x20;   ├── USER\_GUIDE.md

&#x20;   ├── DATABASE.md

&#x20;   └── DEVELOPMENT.md



Use meaningful package names, class names, and method names.



Do not implement the entire application in a single Java file.



============================================================

5\. USER INTERFACE AND DESIGN

============================================================



Create a premium, modern, professional desktop interface inspired

by modern accounting and financial management applications.



The application should not look like a traditional outdated Java

desktop application.



Use AtlantaFX as the base theme with custom JavaFX CSS.



Design guidelines:



\- Dark navy sidebar.

\- Light gray application background.

\- White content cards.

\- Modern blue primary buttons.

\- Green for income and positive amounts.

\- Red for expenses and negative amounts.

\- Orange for warnings and pending payments.

\- Rounded corners.

\- Subtle shadows and borders.

\- Consistent vector icons using Ikonli.

\- Segoe UI typography with appropriate fallbacks.

\- Comfortable padding and spacing.

\- Clear visual hierarchy.

\- Professional data tables.

\- Consistent form layouts.

\- Minimal visual clutter.

\- No unnecessary animations.



Suggested color palette:



Sidebar:             #0F172A

Sidebar active:      #2563EB

Primary blue:        #2563EB

Background:          #F1F5F9

Cards:               #FFFFFF

Primary text:        #0F172A

Secondary text:      #64748B

Success:             #16A34A

Danger:              #DC2626

Warning:             #D97706

Borders:             #E2E8F0



Support:



\- Resizable application window.

\- Maximized mode.

\- Minimum resolution of 1366 x 768.

\- Windows display scaling.

\- Responsive layouts using JavaFX layout containers.

\- Light and dark theme switching.

\- Keyboard navigation.

\- Tooltips.

\- Accessible color contrast.



Avoid fixed absolute positioning.



Use BorderPane, VBox, HBox, GridPane, StackPane, SplitPane,

and other appropriate JavaFX layout containers.



============================================================

6\. MAIN APPLICATION LAYOUT

============================================================



Create a persistent left sidebar with the following navigation:



\- Dashboard

\- Projects

\- Expenses

\- Income

\- Reports

\- Settings

\- Backup \& Restore



The sidebar should contain:



\- Application logo.

\- Application name.

\- Navigation icons.

\- Active page indicator.

\- Collapsible sidebar option.

\- Application version at the bottom.



The top header should contain:



\- Current page title.

\- Project selection dropdown.

\- Current date.

\- Add Expense button.

\- Add Income button.



The project selection dropdown should contain:



\- All Projects

\- Individual projects



Changing the selected project should update relevant dashboard

information, expense lists, income lists, and reports.



Use a single main application window.



Load individual pages into the main content area using FXML.



Use modal dialogs or side panels for adding and editing records.



IMPORTANT:



Do not create separate navigation modules for:



\- Suppliers

\- Materials

\- Inventory

\- Stock Management

\- Clients

\- Employees

\- Supplier Payments



Keep these functions integrated into the existing pages where

required.



============================================================

7\. DASHBOARD

============================================================



Create a financial dashboard with dynamically calculated data.



Summary cards:



1\. Total Projects

2\. Active Projects

3\. Total Contract Value

4\. Total Income Received

5\. Total Expenses

6\. Net Cash Flow

7\. Outstanding Client Balance

8\. Unpaid Expenses



Each card should contain:



\- Meaningful icon.

\- Label.

\- Formatted financial value or count.

\- Relevant status or supporting information.



Dashboard charts:



A. Monthly Income vs Expenses



\- Grouped bar chart.

\- Last 12 months by default.

\- Separate colors for income and expenses.

\- Tooltips showing exact values.



B. Expense Breakdown



\- Donut chart.

\- Category-wise expense distribution.

\- Percentage and monetary values.

\- Implement using JavaFX PieChart with an appropriate center

&#x20; overlay or a custom reusable chart component.



C. Project Financial Overview



\- Project-wise income and expense comparison.

\- Allow the user to view individual project performance.



Recent Transactions Table:



\- Date

\- Project

\- Transaction Type

\- Category

\- Description

\- Amount

\- Payment Status



Quick actions:



\- Add Project

\- Add Expense

\- Add Income

\- View Reports



Date filters:



\- Today

\- This Week

\- This Month

\- Last Month

\- This Financial Year

\- Last Financial Year

\- All Time

\- Custom Date Range



Clearly distinguish between period-based values and cumulative

balances.



Refresh the dashboard after any relevant transaction is created,

edited, or deleted.



Display meaningful empty states when there is no data.



============================================================

8\. PROJECT MANAGEMENT

============================================================



Create a Projects page using JavaFX TableView.



Provide the following operations:



\- Add Project

\- Edit Project

\- View Project

\- Mark as Completed

\- Put on Hold

\- Archive Project

\- Restore Archived Project

\- Delete Project



Allow deletion only when the project has no linked financial

transactions.



Project fields:



\- Project ID (automatically generated)

\- Project Code

\- Project Name

\- Client Name

\- Client Phone Number

\- Client Address

\- Site Location

\- Project Description

\- Contract Value

\- Estimated Budget

\- Start Date

\- Expected Completion Date

\- Actual Completion Date

\- Project Status

\- Notes

\- Created At

\- Updated At



Project status options:



\- Planned

\- In Progress

\- On Hold

\- Completed

\- Cancelled



Keep the archived flag separate from the project status.



Projects table columns:



\- Project Code

\- Project Name

\- Client Name

\- Contract Value

\- Income Received

\- Total Expenses

\- Client Balance

\- Budget Remaining

\- Status

\- Actions



Provide:



\- Search

\- Sorting

\- Status filtering

\- Archived project filtering

\- Excel export

\- PDF export



Project Details Page:



Display a detailed project view with tabs:



1\. Overview

2\. Expenses

3\. Income

4\. Material Purchases Report

5\. Outstanding Payments



Overview should display:



\- Project information

\- Contract value

\- Estimated budget

\- Income received

\- Total expenses

\- Expenses paid

\- Outstanding expenses

\- Client balance

\- Budget remaining

\- Net cash flow

\- Budget utilization progress bar



Display a warning when the project exceeds its estimated budget.



Allow users to add income and expenses directly from the project

details page with the project automatically selected.



============================================================

9\. EXPENSE MANAGEMENT

============================================================



Create an Expenses page for recording all construction-related

expenses.



The Add Expense form should contain:



\- Expense ID (automatically generated)

\- Expense Date

\- Project

\- Expense Category

\- Description

\- Supplier / Payee Name

\- Invoice / Bill Number

\- Total Amount

\- Amount Paid

\- Balance Due

\- Payment Method

\- Payment Status

\- Due Date

\- Notes

\- Receipt / Invoice Attachment



Default expense categories:



\- Materials

\- Labor

\- Subcontractor

\- Equipment Rental

\- Machinery

\- Transportation

\- Fuel

\- Electrical

\- Plumbing

\- Site Expenses

\- Office Expenses

\- Permits and Approvals

\- Miscellaneous



Allow users to manage expense categories through Settings.



Payment methods:



\- Cash

\- Bank Transfer

\- Cheque

\- Card

\- Other



Payment statuses:



\- Paid

\- Partially Paid

\- Unpaid



Automatically calculate:



Balance Due = Total Amount - Amount Paid



Payment status rules:



\- Paid when amount paid equals total amount.

\- Partially Paid when amount paid is greater than zero and

&#x20; less than total amount.

\- Unpaid when amount paid is zero.



Support multiple payments against a single expense.



When an expense is initially created with an amount paid,

automatically create its initial payment record.



Each payment should contain:



\- Payment ID

\- Expense ID

\- Payment Date

\- Amount

\- Payment Method

\- Reference Number

\- Notes



Provide a Record Payment action for outstanding expenses.



Provide a payment history dialog where users can view, edit,

or remove payments with appropriate validation and confirmation.



Prevent payments exceeding the outstanding balance.



Expenses Table:



\- Date

\- Project

\- Category

\- Supplier / Payee

\- Invoice Number

\- Description

\- Total Amount

\- Paid Amount

\- Balance Due

\- Payment Status

\- Actions



Use colored status badges:



\- Green for Paid.

\- Orange for Partially Paid.

\- Red for Unpaid.



Provide:



\- Search

\- Sorting

\- Date range filtering

\- Project filtering

\- Category filtering

\- Supplier filtering

\- Payment status filtering

\- Edit expense

\- Delete expense with confirmation

\- View attachments

\- Record payment

\- View payment history

\- Export Excel

\- Export PDF



Show filtered financial totals at the bottom of the table:



\- Total Expenses

\- Total Paid

\- Total Outstanding



============================================================

10\. MATERIAL PURCHASES THROUGH EXPENSES

============================================================



IMPORTANT REQUIREMENT:



Do not create a separate material management module.

Do not create a separate supplier management module.

Do not create an inventory management system.



Material purchases must be recorded directly inside the existing

Add Expense and Edit Expense forms.



When the user selects the Materials expense category, dynamically

display a material line-item entry section.



Material invoice header:



\- Project

\- Purchase Date

\- Supplier Name

\- Invoice Number



Material line-item table:



\- Material Name

\- Quantity

\- Unit

\- Unit Rate

\- Line Amount

\- Remove Row action



Provide an Add Item button.



Allow multiple material items on the same invoice.



Example:



Supplier: ABC Building Supplies

Invoice: INV-001



Material      Quantity    Unit       Rate      Amount

Cement        100         Bags       350       35,000

Sand          10          Tons       2,000     20,000

Bricks        1,000       Pieces     8          8,000



Invoice Total: 63,000



Calculate automatically:



Line Amount = Quantity x Unit Rate



Invoice Total = Sum of all Line Amounts



Update totals immediately when the user changes quantities,

rates, or material items.



The total expense amount should be read-only and automatically

calculated for material invoices.



Default measurement units:



\- Bags

\- Kg

\- Tons

\- Pieces

\- Numbers

\- Litres

\- Meters

\- Square Feet

\- Square Meters

\- Cubic Feet

\- Cubic Meters

\- Loads

\- Boxes

\- Bundles

\- Other



Allow custom units.



Implement autocomplete suggestions based on previously entered:



\- Supplier names

\- Material names

\- Units



Use editable ComboBox controls or reusable autocomplete controls.



Users must be able to enter new supplier names and material names

directly without opening another form.



Normalize leading and trailing spaces, repeated whitespace,

and case differences for reporting and autocomplete.



Preserve the original readable display name.



Use a stable internal category identifier to activate material

entry behavior, even if the Materials category is renamed.



Store material items in a separate expense\_items table linked

to the main expenses table.



Save the invoice, material items, and initial payment in a single

database transaction.



Never count the parent invoice and its individual line items

as separate expenses.



============================================================

11\. INCOME MANAGEMENT

============================================================



Create an Income page to manage payments received.



Income entry fields:



\- Income ID (automatically generated)

\- Date

\- Project

\- Client Name (automatically populated)

\- Income Type

\- Amount Received

\- Payment Method

\- Transaction Reference Number

\- Description

\- Notes

\- Attachment



Income types:



\- Advance Payment

\- Progress Payment

\- Stage Payment

\- Final Payment

\- Retention Release

\- Additional Work Payment

\- Other Income



Allow income types to specify whether they contribute towards

the project's contract balance.



Income Table:



\- Date

\- Project

\- Client

\- Income Type

\- Description

\- Payment Method

\- Reference Number

\- Amount

\- Actions



Provide:



\- Add Income

\- Edit Income

\- Delete Income

\- View Attachment

\- Search

\- Date filtering

\- Project filtering

\- Income type filtering

\- Payment method filtering

\- Excel export

\- PDF export



Display total income for filtered records.



Warn users when contract-related payments exceed the remaining

contract value.



Allow intentional overpayments after confirmation.



Display overpayments clearly as client credits instead of hiding

negative balances.



============================================================

12\. REPORTS MODULE

============================================================



Create a centralized Reports page.



Display available reports in a clean grid of cards with icons,

report names, and short descriptions.



Include the following reports:



1\. Project Financial Summary

2\. Income Report

3\. Expense Report

4\. Income vs Expenses Report

5\. Category-wise Expense Report

6\. Supplier-wise Material Report

7\. Outstanding Expense Report

8\. Client Outstanding Balance Report

9\. Monthly Financial Summary

10\. Cash Flow Report



Each report should support relevant filters:



\- Project

\- From Date

\- To Date

\- Expense Category

\- Supplier

\- Material

\- Payment Status

\- Payment Method



Show only the filters relevant to the selected report.



Each report should include:



\- Report title

\- Company details

\- Selected filter information

\- Generated date

\- Detailed records

\- Subtotals

\- Grand totals

\- Export to Excel

\- Export to PDF

\- Print

\- Reset Filters



Reports must always be generated from actual database records.



Create reusable report services and report data models so that

the screen preview, Excel export, and PDF export use the same

underlying financial calculations.



============================================================

13\. SUPPLIER-WISE MATERIAL REPORT

============================================================



This is a particularly important feature.



Create a Supplier-wise Material Report inside the Reports page.



Generate the report automatically using material expense invoices

and their associated expense\_items records.



Do not require additional supplier or material data entry.



Do not introduce a separate supplier management module.



Report filters:



\- All Projects / Individual Project

\- From Date

\- To Date

\- All Suppliers / Individual Supplier

\- All Materials / Individual Material



Provide two viewing modes:



A. DETAILED VIEW



Group material purchase records by supplier.



Display columns:



\- Date

\- Project

\- Supplier Name

\- Invoice Number

\- Material Name

\- Quantity

\- Unit

\- Unit Rate

\- Total Amount



Example:



Supplier: ABC Building Supplies



Date        Material   Qty    Unit   Rate    Amount

01/01/2026  Cement     100    Bags   350     35,000

03/01/2026  Sand       10     Tons   2,000   20,000

05/01/2026  Cement     50     Bags   360     18,000



Supplier Subtotal: 73,000



Supplier: XYZ Steel



Date        Material   Qty    Unit   Rate    Amount

06/01/2026  Steel      2      Tons   50,000  100,000



Supplier Subtotal: 100,000



Grand Total: 173,000



Use a JavaFX TreeTableView or another appropriate grouped table

component to allow expanding and collapsing supplier records.



B. SUMMARY VIEW



Group material purchases by:



\- Supplier

\- Material Name

\- Unit



Display:



\- Supplier Name

\- Material Name

\- Total Quantity

\- Unit

\- Weighted Average Unit Rate

\- Total Purchase Amount



Example:



Supplier    Material   Quantity   Unit   Avg Rate   Amount

ABC         Cement     150        Bags   353.33     53,000

ABC         Sand       10         Tons   2,000      20,000

XYZ         Steel      2          Tons   50,000     100,000



Grand Total: 173,000



Calculate weighted average rate using:



Weighted Average Rate =

Sum of Line Amounts / Sum of Quantities



Requirements:



\- Display supplier-wise subtotals.

\- Display the overall grand total.

\- Support expandable supplier groups.

\- Search supplier and material names.

\- Double-click a detailed record to open its original expense.

\- Keep different measurement units separate.

\- Never combine unrelated material quantities.

\- Use weighted average rates, not simple averages.

\- Include paid and unpaid material purchases.

\- Avoid duplicate invoice totals.

\- Apply the selected filters consistently.

\- Export detailed and summary views to Excel and PDF.

\- Include professional printable formatting.



Ensure the total of all material line items agrees with the

corresponding material expense invoices.



============================================================

14\. FINANCIAL CALCULATION RULES

============================================================



Create a centralized FinancialCalculationService.



Use it consistently across dashboard cards, project details,

reports, and exported documents.



Financial definitions:



Total Income =

Sum of all income received



Total Expenses =

Sum of recorded expense invoice amounts



Total Expenses Paid =

Sum of actual expense payments



Outstanding Expenses =

Total Expenses - Total Expenses Paid



Net Cash Flow =

Total Income Received - Total Expenses Paid



Outstanding Client Balance =

Contract Value - Contract-Related Income Received



Budget Remaining =

Estimated Budget - Total Expenses



Budget Utilization Percentage =

(Total Expenses / Estimated Budget) x 100



Current Contract Margin =

Contract Value - Expenses Recorded to Date



Estimated Project Profit =

Contract Value - Estimated Budget



Important rules:



\- Unpaid expenses must be included in total expenses.

\- Unpaid expenses must not reduce cash flow until paid.

\- Paying an existing invoice must not create another expense.

\- Income unrelated to a contract must not reduce client balance.

\- Cash flow reports must use payment dates.

\- Expense reports must use expense invoice dates.

\- Outstanding balance reports must use cumulative data up to

&#x20; the selected reporting date.

\- Material invoices must never be double-counted.

\- Handle zero budgets without division errors.

\- Clearly identify estimated margins and actual cash flow.

\- Do not label cash flow as accounting profit.



Monetary precision:



\- Use BigDecimal for all business calculations.

\- Never use double or float for monetary calculations.

\- Store monetary values in SQLite as INTEGER minor units.

\- Use a consistent configurable currency scale.

\- Store quantities and unit rates with sufficient precision.

\- Use explicit rounding rules such as HALF\_UP.

\- Round line totals to the configured currency precision.

\- Apply rounding consistently throughout the application.

\- Avoid constructing BigDecimal directly from double values.

\- Prevent changing the currency scale of existing financial

&#x20; records without a safe conversion process.



============================================================

15\. DATABASE DESIGN

============================================================



Use SQLite with the Xerial JDBC driver.



Suggested tables:



1\. projects

2\. expenses

3\. expense\_items

4\. expense\_payments

5\. income

6\. expense\_categories

7\. income\_types

8\. payment\_methods

9\. material\_units

10\. attachments

11\. settings



Use Flyway migrations for schema versioning.



Suggested migration files:



V1\_\_create\_initial\_schema.sql

V2\_\_insert\_default\_categories.sql

V3\_\_create\_indexes.sql



Database requirements:



\- Use INTEGER primary keys.

\- Use foreign key constraints.

\- Enable PRAGMA foreign\_keys = ON for every connection.

\- Configure an appropriate busy timeout.

\- Use WAL mode where supported and appropriate.

\- Use prepared statements.

\- Create indexes for frequently filtered columns.

\- Use ISO 8601 formatted dates.

\- Maintain created\_at and updated\_at timestamps.

\- Use transactions for multi-table operations.

\- Implement safe database migrations.

\- Create a safety backup before schema upgrades.



Important relationships:



projects

&#x20;   ├── expenses

&#x20;   │     ├── expense\_items

&#x20;   │     ├── expense\_payments

&#x20;   │     └── attachments

&#x20;   │

&#x20;   └── income

&#x20;         └── attachments



Avoid storing redundant calculated values such as:



\- Total project income

\- Total project expenses

\- Outstanding client balance

\- Budget remaining

\- Expense payment status

\- Expense outstanding balance



Calculate these from the original transaction records.



Use efficient aggregation queries and avoid joining multiple

one-to-many relationships in a way that duplicates financial sums.



Use SQLite constraints to strengthen data integrity where practical.



Never reset, recreate, or overwrite an existing database during

normal application startup.



============================================================

16\. LOCAL DATA STORAGE

============================================================



Store all application data separately from the executable.



On Windows use:



%LOCALAPPDATA%\\ConstructionManager\\



Directory structure:



ConstructionManager/

&#x20;   database/

&#x20;       construction.db

&#x20;   attachments/

&#x20;       expenses/

&#x20;       income/

&#x20;       company/

&#x20;   backups/

&#x20;   exports/

&#x20;   logs/

&#x20;   config/



Create an AppPaths utility using java.nio.file.Path and Files.



Automatically create missing directories on first launch.



Allow a development data directory override through a Java system

property for testing and development.



Support suitable Linux and macOS development paths where needed.



Never store permanent user data inside:



\- Program Files

\- The application JAR

\- The Java runtime directory

\- Temporary packaging directories

\- The source code directory



Copy selected receipt and invoice attachments into the application's

attachment folder using unique filenames.



Store relative attachment paths in the database.



Preserve original filenames as metadata.



Allow users to:



\- Add attachments

\- Open attachments

\- Remove attachments

\- Replace attachments



Support common file formats:



\- PDF

\- JPG

\- JPEG

\- PNG



Ensure deleting or replacing attachments does not accidentally

remove files associated with other records.



Updating or reinstalling the application must preserve existing

business data.



============================================================

17\. SETTINGS

============================================================



Provide a Settings page organized into sections or tabs.



A. Company Information



\- Company Name

\- Company Logo

\- Address

\- Phone Number

\- Email Address

\- Tax Registration Number



B. Application Preferences



\- Currency

\- Currency Symbol

\- Date Format

\- Number Format

\- Decimal Places

\- Financial Year Starting Month

\- Default Project

\- Light / Dark Theme



C. Category Management



\- Add Expense Category

\- Edit Expense Category

\- Archive Expense Category

\- Manage Income Types

\- Manage Payment Methods

\- Manage Material Units



D. Backup Preferences



\- Enable Automatic Backup

\- Select Backup Folder

\- Backup Frequency

\- Number of Backups to Retain



E. About Application



\- Application Name

\- Application Version

\- Java Version

\- Database Location

\- Open Data Folder button



Create a simple first-launch setup wizard for:



\- Company Name

\- Currency

\- Date Format

\- Backup Location



Do not hardcode any country's currency, tax rules, or company

information.



============================================================

18\. BACKUP AND RESTORE

============================================================



Create a dedicated Backup \& Restore page.



Features:



\- Create Backup

\- Restore Backup

\- Open Backup Folder

\- Change Backup Location

\- Enable Automatic Backup

\- View Last Backup Date

\- View Backup History



Create timestamped ZIP backup files.



Example:



ProjectManager\_Backup\_2026-01-10\_143000.zip



Backup contents:



\- Consistent SQLite database snapshot

\- Expense attachments

\- Income attachments

\- Company logo

\- Application settings

\- Backup metadata

\- Database schema version



Use a SQLite-supported consistent snapshot mechanism such as the

Xerial SQLite backup API or VACUUM INTO.



Do not simply copy an actively written SQLite database file,

especially when WAL mode is enabled.



Use java.util.zip for ZIP creation and extraction.



Automatic backup behavior:



\- Create one automatic backup per day when the application opens.

\- Retain the latest 30 automatic backups by default.

\- Allow configuration of the retention period.

\- Never automatically delete manual backups.

\- Support selecting an external drive or another writable folder.



Restore process:



1\. Select backup ZIP.

2\. Validate ZIP structure.

3\. Validate backup metadata.

4\. Check database integrity.

5\. Validate schema compatibility.

6\. Display backup details.

7\. Request confirmation.

8\. Create a safety backup of current data.

9\. Close active database connections.

10\. Restore database and attachments safely.

11\. Reopen database connections.

12\. Refresh the application.



Prevent ZIP path traversal attacks.



Restore into a temporary staging directory before replacing

existing data.



Ensure the original data can be recovered if restoration fails.



Clearly inform the user that backups stored on the same physical

drive may also be lost during hardware failure.



============================================================

19\. EXCEL AND PDF EXPORTS

============================================================



Use Apache POI for Excel exports.



Excel requirements:



\- .xlsx format

\- Company name

\- Report title

\- Selected date range

\- Styled headers

\- Proper monetary formatting

\- Numeric cells for amounts

\- Appropriate date cells

\- Auto-sized or appropriately sized columns

\- Frozen header rows

\- Filterable columns

\- Subtotals

\- Grand totals

\- Protection against spreadsheet formula injection



Use OpenPDF for PDF exports.



PDF requirements:



\- A4 paper size

\- Company logo

\- Company information

\- Report heading

\- Selected filters

\- Generation date

\- Repeating table headers

\- Page numbers

\- Proper monetary formatting

\- Subtotals

\- Grand totals

\- Professional formatting

\- Landscape orientation for wide tables

\- Embedded fonts supporting configured currency symbols

\- No clipped or overlapping text



Use JavaFX FileChooser to select export locations.



Allow opening exported files using the operating system's default

application.



All exports must respect the currently selected filters.



The displayed report, Excel report, and PDF report must have

identical financial totals.



============================================================

20\. VALIDATION AND USER EXPERIENCE

============================================================



Implement:



\- Searchable dropdowns

\- DatePicker controls

\- Automatic financial calculations

\- User-friendly validation messages

\- Required field indicators

\- Confirmation dialogs

\- Success notifications

\- Loading indicators

\- Error notifications

\- Helpful empty states

\- Keyboard navigation

\- Sortable tables

\- Efficient pagination for large datasets

\- Remember last window size and position

\- Warning before discarding unsaved changes



Keyboard shortcuts:



Ctrl + N    Add Project

Ctrl + E    Add Expense

Ctrl + I    Add Income

Ctrl + S    Save

Ctrl + F    Search

Ctrl + P    Print

Esc         Close Dialog



Prevent:



\- Invalid amounts.

\- Negative financial values where inappropriate.

\- Negative or zero material quantities.

\- Duplicate accidental submissions.

\- Payments exceeding expense balances.

\- Missing required project information.

\- Invalid project dates.

\- Missing material item information.

\- Editing an expense below the amount already paid.

\- Deletion of categories linked to financial records.



Warn users about duplicate invoice numbers for the same supplier.



Allow legitimate duplicate invoice numbers after confirmation

where appropriate.



Provide readable error messages instead of displaying raw Java

exceptions or SQL errors to the user.



============================================================

21\. LOGGING AND ERROR HANDLING

============================================================



Use SLF4J with Logback.



Store logs in:



%LOCALAPPDATA%\\ConstructionManager\\logs\\



Implement:



\- Rolling log files.

\- Configurable retention.

\- Database error logging.

\- Application startup logging.

\- Backup and restore logging.

\- Export error logging.

\- Global uncaught exception handling.



Avoid logging sensitive financial data or attachment contents.



When an unexpected error occurs:



\- Roll back incomplete database transactions.

\- Display a user-friendly error dialog.

\- Preserve existing records.

\- Log the technical details for troubleshooting.



============================================================

22\. TESTING

============================================================



Use JUnit 5 for automated tests.



Use separate temporary SQLite databases for integration testing.



Never run automated tests against the user's production database.



Test the following:



\- Database creation.

\- Database migrations.

\- Project CRUD operations.

\- Expense CRUD operations.

\- Income CRUD operations.

\- Material line-item calculations.

\- Multiple material items on one invoice.

\- Partial expense payments.

\- Multiple payments against one expense.

\- Outstanding expense calculations.

\- Project budget calculations.

\- Client balance calculations.

\- Financial date filters.

\- Supplier-wise material aggregation.

\- Weighted average material rates.

\- Different material measurement units.

\- Editing and deleting transactions.

\- Excel generation.

\- PDF generation.

\- Backup creation.

\- Backup restoration.

\- Invalid and corrupted backup handling.

\- Application data persistence.



Mandatory acceptance test:



Create a project with:



Contract Value:         1,000,000

Estimated Budget:         800,000



Record income:



Advance Payment:          300,000



Record a material invoice:



Supplier: ABC Traders



Cement: 100 bags x 350 = 35,000

Sand:   10 tons x 2,000 = 20,000



Material Invoice Total:    55,000

Material Amount Paid:      35,000



Record labor expense:



Labor Expense:             45,000

Labor Amount Paid:         45,000



Expected results:



Total Income:              300,000

Total Expenses:            100,000

Total Expenses Paid:        80,000

Outstanding Expenses:       20,000

Net Cash Flow:             220,000

Outstanding Client Balance:700,000

Budget Remaining:          700,000

Budget Utilization:          12.5%

Material Report Total:      55,000



Record the remaining material payment of 20,000.



Expected updated results:



Total Expenses:            100,000

Total Expenses Paid:       100,000

Outstanding Expenses:            0

Net Cash Flow:             200,000

Material Report Total:      55,000



Verify that paying the remaining balance does not create another

expense or duplicate material records.



Close and reopen the application and verify that all financial

records are preserved.



Create a backup and restore it into a fresh test data directory.



Verify that all records, attachments, and financial totals match.



============================================================

23\. WINDOWS EXE PACKAGING

============================================================



Use Java's official jpackage and jlink tools.



The application must be distributable to Windows computers that

do not have Java installed.



Provide two distribution options:



1\. Portable Application Folder



ProjectManager/

&#x20;   ProjectManager.exe

&#x20;   app/

&#x20;   runtime/



2\. Windows Installer



ProjectManager-1.0.0.exe



Requirements:



\- Bundle the required Java runtime.

\- Include JavaFX runtime dependencies.

\- Include SQLite native libraries.

\- Include required Maven dependencies.

\- Include application icons.

\- Include CSS, FXML, fonts, and resources.

\- No command prompt window on launch.

\- Desktop shortcut option.

\- Start Menu shortcut.

\- Windows uninstall support.

\- Application version information.

\- Preserve user database during upgrades.

\- Preserve user database during normal uninstall.



Create:



\- build-windows.bat

\- Maven packaging configuration

\- jlink configuration

\- jpackage configuration

\- Windows application icon

\- Windows build documentation



Document any required compatible WiX Toolset installation for

building the Windows installer.



If using non-modular third-party libraries, use an appropriate

packaging approach that allows application dependencies to run

on the classpath with a custom Java runtime.



Do not assume every dependency supports Java modules.



Verify that the packaged runtime includes all Java and JavaFX

modules required by SQLite, logging, reporting, printing, and

application functionality.



Provide commands for:



\- Running the application in development.

\- Running automated tests.

\- Creating a production build.

\- Generating a portable application.

\- Generating the Windows installer.



If development is performed on Linux or macOS, provide a GitHub

Actions workflow using a Windows runner to generate the Windows

distribution.



Do not claim that a Windows executable has been built or tested

unless it has actually been produced and verified.



============================================================

24\. DOCUMENTATION

============================================================



Provide a complete README.md containing:



\- Application overview

\- Technology stack

\- Prerequisites

\- IntelliJ IDEA setup

\- Maven setup

\- Running the application

\- Running tests

\- Building the application

\- Windows packaging instructions

\- Database storage location

\- Backup and restore instructions

\- Troubleshooting



Provide additional documentation:



docs/DATABASE.md

\- Database schema.

\- Table relationships.

\- Financial calculation rules.

\- Migration instructions.



docs/USER\_GUIDE.md

\- Creating projects.

\- Recording expenses.

\- Recording material purchases.

\- Recording income.

\- Recording partial payments.

\- Generating supplier-wise material reports.

\- Exporting reports.

\- Creating and restoring backups.



docs/DEVELOPMENT.md

\- Application architecture.

\- Package responsibilities.

\- Adding new features.

\- Adding new reports.

\- Updating database schema.



============================================================

25\. IMPLEMENTATION PLAN

============================================================



Review all requirements before starting development.



Create a PLAN.md file containing the implementation phases and

a checklist of tasks.



Then proceed with development in the following order.



PHASE 1 - Project Foundation



\- Maven project setup

\- JavaFX configuration

\- Dependency configuration

\- Application startup

\- SQLite integration

\- Database migrations

\- Application data directories

\- Logging

\- Main window

\- Navigation

\- CSS theme



PHASE 2 - Core Financial Features



\- Project management

\- Expense management

\- Material invoice entry

\- Expense payment history

\- Income management

\- Financial calculation services

\- Input validation



PHASE 3 - Dashboard and Reports



\- Financial dashboard

\- Charts

\- Project details

\- Financial reports

\- Supplier-wise material report

\- Report filters

\- Report previews



PHASE 4 - Supporting Features



\- Excel exports

\- PDF exports

\- Printing

\- Attachment management

\- Settings

\- Company information

\- Backup and restore



PHASE 5 - Testing and Refinement



\- Unit tests

\- Integration tests

\- Financial accuracy verification

\- Database integrity verification

\- UI refinement

\- Error handling

\- Performance optimization

\- Data persistence verification



PHASE 6 - Packaging and Delivery



\- Maven production build

\- jlink runtime generation

\- jpackage configuration

\- Windows executable packaging

\- Windows installer

\- GitHub Actions workflow

\- Documentation



Update PLAN.md as each task is completed.



Continue through all phases without waiting for approval after

each phase unless a genuine blocker requires my input.



============================================================

26\. FINAL DEVELOPMENT INSTRUCTIONS

============================================================



Follow these instructions throughout development:



1\. Build a complete working application, not just a prototype.



2\. Do not stop after generating the UI or project structure.



3\. Every visible button must be functional.



4\. Every financial calculation must use actual database records.



5\. Do not use hardcoded dashboard totals.



6\. Do not include placeholder implementations or unfinished

&#x20;  methods in the final application.



7\. Do not introduce unnecessary modules or features.



8\. Keep the application simple for non-technical users.



9\. Keep the source code readable for a Java developer.



10\. Prefer maintainable solutions over unnecessary complexity.



11\. Do not introduce Lombok or code-generation frameworks unless

&#x20;   there is a demonstrated need.



12\. Run Maven compilation and tests regularly during development.



13\. Fix compilation errors and test failures as they arise.



14\. Verify that all FXML files load correctly.



15\. Verify that the application starts successfully.



16\. Include optional demo data using a separate development-only

&#x20;   script or profile.



17\. Production installations must start with an empty database

&#x20;   containing only default settings and reference categories.



18\. Never delete or reset existing business data during updates.



19\. Never introduce a separate supplier, material, or inventory

&#x20;   management module.



20\. Maintain the supplier-wise material report as part of the

&#x20;   existing Reports section.



Prioritize the following in order:



1\. Financial accuracy

2\. Data integrity and safety

3\. Reliability

4\. Simplicity

5\. User experience

6\. Professional visual design

7\. Code maintainability

8\. Performance



When development is complete, provide:



\- Summary of implemented features.

\- Project directory structure.

\- Instructions to open the project in IntelliJ IDEA.

\- Commands to run the application.

\- Test results.

\- Database storage location.

\- Backup instructions.

\- Windows build instructions.

\- Location of generated executable and installer, if built.

\- Any remaining limitations or unverified functionality.



Begin implementation now.

