-- Initial schema: double-entry ledger tagged by property.
-- Money is integer cents. A positive amount_cents is a debit, a negative one a credit.

CREATE TABLE account_types (
  code        TEXT    NOT NULL PRIMARY KEY,
  name        TEXT    NOT NULL,
  normal_sign INTEGER NOT NULL CHECK (normal_sign IN (1, -1)),
  statement   TEXT    NOT NULL CHECK (statement IN ('BALANCE_SHEET', 'PROFIT_AND_LOSS')),
  sort_order  INTEGER NOT NULL
) STRICT;

-- System reference data: the same for every user.
INSERT INTO account_types (code, name, normal_sign, statement, sort_order) VALUES
  ('ASSET',     'Asset',      1, 'BALANCE_SHEET',   1),
  ('LIABILITY', 'Liability', -1, 'BALANCE_SHEET',   2),
  ('EQUITY',    'Equity',    -1, 'BALANCE_SHEET',   3),
  ('INCOME',    'Income',    -1, 'PROFIT_AND_LOSS', 4),
  ('EXPENSE',   'Expense',    1, 'PROFIT_AND_LOSS', 5);

CREATE TABLE properties (
  id        INTEGER PRIMARY KEY,
  name      TEXT    NOT NULL UNIQUE,
  address   TEXT,
  is_active INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1))
) STRICT;

CREATE TABLE accounts (
  id           INTEGER PRIMARY KEY,
  number       TEXT    UNIQUE,
  name         TEXT    NOT NULL UNIQUE,
  account_type TEXT    NOT NULL REFERENCES account_types (code),
  is_active    INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1))
) STRICT;

CREATE TABLE journal_entries (
  id                INTEGER PRIMARY KEY,
  entry_date        TEXT    NOT NULL
                    CHECK (entry_date GLOB '[0-9][0-9][0-9][0-9]-[0-1][0-9]-[0-3][0-9]'),
  memo              TEXT,
  reference         TEXT,
  reverses_entry_id INTEGER UNIQUE REFERENCES journal_entries (id),
  posted_at         TEXT    NOT NULL
) STRICT;

CREATE TABLE journal_lines (
  id           INTEGER PRIMARY KEY,
  entry_id     INTEGER NOT NULL REFERENCES journal_entries (id),
  line_no      INTEGER NOT NULL,
  account_id   INTEGER NOT NULL REFERENCES accounts (id),
  property_id  INTEGER REFERENCES properties (id),
  amount_cents INTEGER NOT NULL CHECK (amount_cents <> 0),
  UNIQUE (entry_id, line_no)
) STRICT;

CREATE INDEX ix_journal_lines_account  ON journal_lines (account_id);
CREATE INDEX ix_journal_lines_property ON journal_lines (property_id);
CREATE INDEX ix_journal_entries_date   ON journal_entries (entry_date);

-- Posted entries are immutable. Corrections are reversing entries.
CREATE TRIGGER journal_entries_no_update BEFORE UPDATE ON journal_entries
BEGIN
  SELECT RAISE(ABORT, 'posted journal entries are immutable');
END;

CREATE TRIGGER journal_entries_no_delete BEFORE DELETE ON journal_entries
BEGIN
  SELECT RAISE(ABORT, 'posted journal entries are immutable');
END;

CREATE TRIGGER journal_lines_no_update BEFORE UPDATE ON journal_lines
BEGIN
  SELECT RAISE(ABORT, 'posted journal lines are immutable');
END;

CREATE TRIGGER journal_lines_no_delete BEFORE DELETE ON journal_lines
BEGIN
  SELECT RAISE(ABORT, 'posted journal lines are immutable');
END;
