CREATE INDEX expenses_project ON expenses(project_id,date);
CREATE INDEX invoice_lookup ON expenses(supplier,invoice);
CREATE INDEX income_project ON income(project_id,date);
CREATE INDEX items_invoice ON expense_items(expense_id);
CREATE INDEX payments_invoice ON expense_payments(expense_id,date);
CREATE TRIGGER payment_limit_INSERT BEFORE INSERT ON expense_payments
WHEN NEW.amount > (SELECT amount FROM expenses WHERE id=NEW.expense_id)
 - (SELECT coalesce(sum(amount),0) FROM expense_payments WHERE expense_id=NEW.expense_id)
BEGIN
    SELECT RAISE(ABORT,'Payment exceeds balance');
END;
CREATE TRIGGER payment_limit_UPDATE BEFORE UPDATE ON expense_payments
WHEN NEW.amount > (SELECT amount FROM expenses WHERE id=NEW.expense_id)
 - (SELECT coalesce(sum(amount),0) FROM expense_payments WHERE expense_id=NEW.expense_id AND id<>OLD.id)
BEGIN
    SELECT RAISE(ABORT,'Payment exceeds balance');
END;
CREATE TRIGGER invoice_limit BEFORE UPDATE OF amount ON expenses
WHEN NEW.amount < (SELECT coalesce(sum(amount),0) FROM expense_payments WHERE expense_id=OLD.id)
BEGIN
    SELECT RAISE(ABORT,'Invoice below payments');
END;
