# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

Versions up to 1.0.0 were reconstructed from the commit history after the fact.
Story IDs (ACC-1, SAL-2, ...) refer to `ERP_Requirements_Team_Kaizen.pdf`.

## [Unreleased]

## [1.4.1] - 2026-11-30

### Fixed

- Users were logged out whenever the server couldn't be reached when they opened or reloaded the app, for example while it restarted during a deploy. Only a rejected session (an expired or invalid login, or a disabled or deleted user) logs the user out now. If the server doesn't answer or returns an error, the app shows "Can't reach the server. Trying again…", keeps the login and checks again every 3 seconds.

## [1.4.0] - 2026-11-30

### Added

- Every user can change their own password (ACC-7). "Change password" in the user menu (top right) asks for the current password and the new one twice. Until now only the CEO could set passwords, from the Users page.
- `PUT /api/auth/password` with `currentPassword` and `newPassword`, for any signed-in user. It returns 204 on success. A wrong current password, a new password shorter than 8 characters, or one equal to the current password is rejected with 400. A 400 is used rather than 401 so that a wrong current password doesn't sign the user out.
- Each change is recorded in the audit log as "Password changed" under that user. Neither password is stored in the log.

## [1.2.0] - 2026-11-30

### Added

- Due date on sales invoices, 30 days after the invoice date unless another date is chosen. It cannot be before the invoice date. Existing invoices use the same 30-day default (SAL-9).
- Overdue badge on unpaid invoices past their due date, and an Overdue filter in the invoice list (SAL-9).
- Receivables aging report under Sales > Reporting: what each customer owes today, split into not due, 1-30, 31-60, 61-90 and over 90 days late. Advances and overpayments are shown as credit, and the net amount is what is owed after credit. Includes Excel export and Print / PDF (SAL-9).

### Changed

- Reporting in the Sales app is now a menu with Sales analysis and Receivables aging.

## [1.1.1] - 2026-11-30

### Fixed

- Purchase orders and sales invoices showed "Partially paid" after a return or credit note even when nothing had been paid. The payment status now counts only real payments: such a document stays "Not paid" until a payment is registered. A document settled by payments and returns together still shows as paid, and one whose goods were all returned still shows "Returned" or "Credited".

## [1.1.0] - 2026-11-30

### Added

- Purchase returns to the vendor (PUR-6). A received purchase order gets a "Return goods" action: pick quantities and a reason, and a numbered return (`DN-00001`) is recorded. A return can't exceed what was received minus earlier returns, and can't be dated before the receipt.
- Returned goods leave stock as a new "Vendor return" stock movement at the product's average cost. The vendor credits the purchase cost, so the order's amount due drops by that value; any difference between the two goes to Inventory Loss / Adjustment.
- Each return posts one balanced journal entry of the new "Vendor return" kind: debit Accounts Payable for that vendor, credit Inventory. The period lock and the audit log apply to it.
- Vendor returns list in the Purchase app, with search, grouping and Excel/PDF export, and a Returns tab and counter on each purchase order.
- `POST /api/purchase/orders/{id}/returns` and `GET /api/purchase/returns`.
- "Returned" payment status for an order whose goods were all sent back.

### Changed

- Purchase order responses include `returned` on the order and `returnedQuantity` and `returnable` on each line. The amount due is now total − paid − returned.

## [1.0.0] - 2026-11-23

First production release.

### Added

- CI workflow: every pull request into `main` must pass the backend build and tests (`mvn verify`) and the frontend lint and build.
- CD: every merge into `main` publishes Docker images to GitHub Container Registry, tagged `latest` and with the commit SHA, then deploys that commit to the production server over SSH and health-checks it.
- GitHub issue forms for user stories, bug reports and technical tasks, with module/epic and priority fields matching the requirements document. Blank issues are disabled.
- Pull request template with linked issue, test notes and the Definition of Done checklist.
- `CODEOWNERS` file assigning reviewers for backend, frontend and DevOps paths.

### Changed

- The web container's port is bound to `127.0.0.1` only, so it is reachable only through the host's reverse proxy.

### Removed

- IntelliJ IDEA project files (`.idea/`) are no longer tracked.

## [0.3.1] - 2026-10-26

### Fixed

- API requests proxied by nginx were rejected by the backend's CORS check; the proxy now clears the `Origin` header.
- `setup.sh` is now executable.
- Stale `peer` flags removed from the frontend lock file.

## [0.3.0] - 2026-10-25

### Added

- Audit module that records changes from every module, with an audit log page in Settings visible to the CEO only (REP-5).
- Integration tests for login and role access, partners, inventory and the audit trail (REP-1).
- Expenses module: expense and income categories mapped to ledger accounts, expense and other-income records paid in cash or by bank, cancellation with a reversing entry, and a by-category period report (EXP-1..4).
- Accounts 4100 Other Income and 6100-6900 expense accounts; missing standard accounts are created at start-up.
- Employees module: employee records, a salary sub-ledger of accruals, bonuses, payments, advances and deductions with a running balance, monthly payroll run, and period statements with opening and closing balances (EMP-1..5).
- Accounts 2100 Salaries Payable and 6500 Salary Expense.
- Purchase report by date, vendor and product, with breakdowns by vendor, product or month (PUR-5).
- Profit and loss, balance sheet and cash flow statements with date filters and period presets (FIN-1, FIN-2, FIN-3).
- Accounting dashboard figures for cash, bank, revenue, expenses and profit with a month/year toggle (REP-3).
- Excel (.xlsx) export and Print / PDF for reports, ledgers, the trial balance and the main lists (REP-4).

## [0.2.0] - 2026-10-25

### Added

- Docker setup (`Dockerfile`, `docker-compose.yml`, frontend nginx image) and a `setup.sh` script.
- UI kit with control panel, list view, form sheet, dialogs and toasts.
- App shell with an app launcher and per-app menus, and a Contacts app for customers and suppliers.
- Low-stock alerts, reorder levels and stock receipts (INV-5).
- Sales credit notes (SAL-6).
- Accounting period close and lock (ACC-6).
- Purchasing module: supplier records, purchase orders, goods receipt that increases stock and posts the supplier liability, and supplier payments (PUR-1..4).
- Accounting dashboard.
- README with setup and usage instructions.

### Changed

- Journal entries reworked into list and form views, with reversal from the form (ACC-5).
- Company and partner ledgers, trial balance and the invoice form reworked (ACC-3, SAL-2).
- Sales payments, customers and the sales report reworked.
- Login and user management pages restyled (ACC-4).

### Fixed

- Jira helper script.

## [0.1.0] - 2026-10-12

### Added

- Spring Boot backend with a modular domain / application / infrastructure / presentation layout, and a React + TypeScript + Tailwind frontend.
- JWT login with CEO, Manager and Accountant roles, and user management for the CEO (ACC-4).
- Partners (customers and suppliers).
- Accounting: chart of accounts, journal entries that reject unbalanced postings, reversal entries, company and partner ledgers, and a trial balance (ACC-1, ACC-2, ACC-3, ACC-5).
- Inventory: products, stock quantity and value at weighted-average cost, stock movement history and manual adjustments with a reason (INV-1..4).
- Sales: customer records and balances, invoices that reduce stock and post revenue and cost, customer payments by cash or bank, and a sales report (SAL-1..5).
- Composition layer that posts invoices, payments and stock adjustments to the ledger.
- Architecture tests that enforce module boundaries, and a lint rule that blocks cross-module frontend imports.
- Requirements document, sprint plan and Jira helper script.

[Unreleased]: https://github.com/ollayorbek0833/kaizen/compare/v1.4.1...HEAD
[1.4.1]: https://github.com/ollayorbek0833/kaizen/compare/v1.4.0...v1.4.1
[1.4.0]: https://github.com/ollayorbek0833/kaizen/compare/v1.3.0...v1.4.0
[1.2.0]: https://github.com/ollayorbek0833/kaizen/compare/v1.1.1...v1.2.0
[1.1.1]: https://github.com/ollayorbek0833/kaizen/compare/v1.1.0...v1.1.1
[1.1.0]: https://github.com/ollayorbek0833/kaizen/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/ollayorbek0833/kaizen/compare/v0.3.1...v1.0.0
[0.3.1]: https://github.com/ollayorbek0833/kaizen/compare/v0.3.0...v0.3.1
[0.3.0]: https://github.com/ollayorbek0833/kaizen/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/ollayorbek0833/kaizen/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/ollayorbek0833/kaizen/releases/tag/v0.1.0
