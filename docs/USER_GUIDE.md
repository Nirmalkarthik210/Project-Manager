# Project Manager user guide

## Sign in

Back up existing records before upgrading. The first time you open version 1.0.4, create and confirm a password of at least 15 characters for the built-in **admin** account. Store it in a password manager. Close the application to sign out.

The password protects access through the app. Keep your Windows account, data directory, exports and backup files private. The database is unencrypted, and removing the local credential file allows setup to run again.

## Set up a project

Choose currency precision before creating the first project. Enter the company details and backup location. In Settings, review the financial year start, default project and income types that count toward the contract.

Choose **Add project** on Dashboard. Enter a unique code, name, client, contract amount and budget. Enter optional contact information and dates. Save with Ctrl+S. Open Projects, select the row and choose **View details** to see the budget and related records. Archiving keeps the records available for historical reports.

## Find records

Focus a project or filter dropdown and type part of a name. Select a suggestion or press Enter for the first match. Escape clears the search. Editable supplier, material and unit fields also accept new names. Custom units from saved invoices are available on later entries. The suggestions ignore case and extra spaces.

## Record costs and payments

1. Choose **Add expense**, check the project and date, and select a category. Enter supplier, invoice number, description and due date where applicable.
2. For Materials, enter supplier and invoice number. Add one line per material with quantity, unit and rate. Check the calculated total before saving. For other categories enter the amount directly.
3. Enter the amount already paid and select a payment method. Use zero for an unpaid invoice. Save the invoice.
4. For a later settlement, select the expense and choose **Record payment**. Enter the payment date, amount, method and reference. Use **Payment history** to correct individual payments. Deleting an expense also removes its payments and material lines.

For example, 10 bags at 350 cost 3,500. A payment of 1,000 leaves 2,500 outstanding. A later payment of 500 reduces the balance to 2,000. The invoice still contributes 3,500 to project expenses.

## Record income and documents

Choose **Add income**, check the project, and enter the date, income type, amount, payment method and reference. Contract receipts reduce the client balance. Review the warning before recording an intentional overpayment. Other income can increase cash flow without reducing the contract.

For a saved expense or income entry, select its row and choose **Attachments**. Add a PDF, JPEG or PNG. Open, replace or remove the saved copy from this dialog. Keep the original documents separately.

## Review and export

Choose **Reports → Supplier-wise materials**. Set the project and date range under Filters, then select the supplier and material. Expand a supplier for invoice lines or choose **Show summary** for weighted rates by material and unit. Double-click a detail row to correct its invoice.

Export to Excel or PDF to include all matching records, including collapsed groups and other pages. Use **Open file** after saving. For printing, press Ctrl+P in the report and review the confirmation. Reset filters before comparing all projects. Outstanding balances include earlier activity through the selected end date.

## Protect and recover the ledger

In **Backup & Restore**, choose a writable folder on a separate drive and save the settings. Create a manual backup before upgrades or major corrections. Optional automatic backups run at startup, daily or weekly. Retention applies to automatic copies created by this installation.

To restore, preserve the current ledger with a separate backup. Select the ZIP, check the date and project count, and confirm only if you want to replace the current database and attachments. A safety backup is created before replacement. Reopen a project, check its balances and open a linked file. Confirm the backup folder is still accessible.
