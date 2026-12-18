CREATE TABLE settings(key TEXT PRIMARY KEY, value TEXT NOT NULL) STRICT;
CREATE TABLE expense_categories (
    id INTEGER PRIMARY KEY, name TEXT NOT NULL COLLATE NOCASE UNIQUE,
    archived INTEGER NOT NULL DEFAULT 0 CHECK(archived IN (0,1))
) STRICT;
CREATE TABLE income_types (
    id INTEGER PRIMARY KEY, name TEXT NOT NULL COLLATE NOCASE UNIQUE,
    archived INTEGER NOT NULL DEFAULT 0 CHECK(archived IN (0,1)), contract INTEGER NOT NULL DEFAULT 1 CHECK(contract IN (0,1))
) STRICT;
CREATE TABLE payment_methods (
    id INTEGER PRIMARY KEY, name TEXT NOT NULL COLLATE NOCASE UNIQUE,
    archived INTEGER NOT NULL DEFAULT 0 CHECK(archived IN (0,1))
) STRICT;
CREATE TABLE material_units (
    id INTEGER PRIMARY KEY, name TEXT NOT NULL COLLATE NOCASE UNIQUE,
    archived INTEGER NOT NULL DEFAULT 0 CHECK(archived IN (0,1))
) STRICT;
CREATE TABLE projects (
    id INTEGER PRIMARY KEY, code TEXT NOT NULL COLLATE NOCASE UNIQUE CHECK(trim(code)<>''),
    name TEXT NOT NULL CHECK(trim(name)<>''), client TEXT NOT NULL CHECK(trim(client)<>''),
    phone TEXT, address TEXT, site TEXT, description TEXT,
    contract INTEGER NOT NULL CHECK(contract>=0), budget INTEGER NOT NULL CHECK(budget>=0),
    start_date TEXT, expected_date TEXT, completed_date TEXT,
    status TEXT NOT NULL CHECK(status IN ('Planned','In Progress','On Hold','Completed','Cancelled')),
    archived INTEGER NOT NULL DEFAULT 0 CHECK(archived IN (0,1)), notes TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP, updated_at TEXT DEFAULT CURRENT_TIMESTAMP,
    CHECK(expected_date>=start_date AND completed_date>=start_date)
) STRICT;
CREATE TABLE expenses (
    id INTEGER PRIMARY KEY, project_id INTEGER NOT NULL REFERENCES projects,
    date TEXT NOT NULL, category_id INTEGER NOT NULL REFERENCES expense_categories,
    supplier TEXT NOT NULL DEFAULT '', invoice TEXT NOT NULL DEFAULT '', description TEXT,
    amount INTEGER NOT NULL CHECK(amount>0), due_date TEXT, notes TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP, updated_at TEXT DEFAULT CURRENT_TIMESTAMP
) STRICT;
CREATE TABLE expense_items (
    id INTEGER PRIMARY KEY, expense_id INTEGER NOT NULL REFERENCES expenses ON DELETE CASCADE,
    material TEXT NOT NULL CHECK(trim(material)<>''), unit TEXT NOT NULL CHECK(trim(unit)<>''),
    quantity TEXT NOT NULL CHECK(CAST(quantity AS REAL)>0),
    rate TEXT NOT NULL CHECK(CAST(rate AS REAL)>0), amount INTEGER NOT NULL CHECK(amount>0)
) STRICT;
CREATE TABLE expense_payments (
    id INTEGER PRIMARY KEY, expense_id INTEGER NOT NULL REFERENCES expenses ON DELETE CASCADE,
    date TEXT NOT NULL, amount INTEGER NOT NULL CHECK(amount>0),
    method_id INTEGER NOT NULL REFERENCES payment_methods, reference TEXT, notes TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP, updated_at TEXT DEFAULT CURRENT_TIMESTAMP
) STRICT;
CREATE TABLE income (
    id INTEGER PRIMARY KEY, project_id INTEGER NOT NULL REFERENCES projects,
    date TEXT NOT NULL, type_id INTEGER NOT NULL REFERENCES income_types,
    contract INTEGER NOT NULL CHECK(contract IN (0,1)), amount INTEGER NOT NULL CHECK(amount>0),
    method_id INTEGER NOT NULL REFERENCES payment_methods, reference TEXT, description TEXT, notes TEXT,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP, updated_at TEXT DEFAULT CURRENT_TIMESTAMP
) STRICT;
CREATE TABLE attachments (
    id INTEGER PRIMARY KEY, expense_id INTEGER REFERENCES expenses ON DELETE CASCADE,
    income_id INTEGER REFERENCES income ON DELETE CASCADE, path TEXT NOT NULL UNIQUE,
    original_name TEXT NOT NULL, CHECK((expense_id IS NULL)<>(income_id IS NULL))
) STRICT;
