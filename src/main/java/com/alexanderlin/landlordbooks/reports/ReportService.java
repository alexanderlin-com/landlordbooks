package com.alexanderlin.landlordbooks.reports;

import com.alexanderlin.landlordbooks.ledger.Jdbc;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only queries for the reports and the forms. */
@Service
@Transactional(readOnly = true)
public class ReportService {

    public record PropertyOption(long id, String name) {
    }

    public record AccountOption(long id, String label) {
    }

    public record Row(String account, List<Long> amounts) {
    }

    public record Section(String title, List<Row> rows, List<Long> totals) {
    }

    public record ProfitAndLoss(LocalDate from, LocalDate to, List<String> columns, Section income,
                                Section expenses, List<Long> netIncome) {
        public List<Section> sections() {
            return List.of(income, expenses);
        }
    }

    public record BsRow(String account, long balance) {
    }

    public record BsSection(String title, List<BsRow> rows, long total) {
    }

    public record BalanceSheet(LocalDate asOf, BsSection assets, BsSection liabilities, BsSection equity) {
        public List<BsSection> sections() {
            return List.of(assets, liabilities, equity);
        }

        public long liabilitiesAndEquity() {
            return liabilities.total() + equity.total();
        }

        public boolean balanced() {
            return assets.total() == liabilitiesAndEquity();
        }
    }

    public record LineView(String account, String property, long debit, long credit) {
    }

    public record EntryView(long id, String date, String memo, String reference, Long reversesEntryId,
                            Long reversedById, List<LineView> lines) {
        public boolean reversible() {
            return reversesEntryId == null && reversedById == null;
        }
    }

    private record PlAccount(long id, String name, String type, int sign) {
    }

    private final JdbcClient jdbc;

    public ReportService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<PropertyOption> properties() {
        return jdbc.sql("SELECT id, name FROM properties ORDER BY name")
                .query((rs, n) -> new PropertyOption(rs.getLong("id"), rs.getString("name")))
                .list();
    }

    public List<AccountOption> accounts() {
        return jdbc.sql("""
                        SELECT a.id, COALESCE(a.number || ' ', '') || a.name AS label
                        FROM accounts a
                        JOIN account_types t ON t.code = a.account_type
                        WHERE a.is_active = 1
                        ORDER BY t.sort_order, a.number, a.name""")
                .query((rs, n) -> new AccountOption(rs.getLong("id"), rs.getString("label")))
                .list();
    }

    /** Income and expenses in a date range, one column per property, plus Unassigned and Total. */
    public ProfitAndLoss profitAndLoss(LocalDate from, LocalDate to) {
        List<PlAccount> accounts = jdbc.sql("""
                        SELECT a.id, a.name, a.account_type, t.normal_sign
                        FROM accounts a
                        JOIN account_types t ON t.code = a.account_type
                        WHERE t.statement = 'PROFIT_AND_LOSS'
                        ORDER BY t.sort_order, a.number, a.name""")
                .query((rs, n) -> new PlAccount(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4)))
                .list();

        // account id -> (property id or null) -> raw signed sum
        Map<Long, Map<Long, Long>> raw = new HashMap<>();
        jdbc.sql("""
                        SELECT l.account_id, l.property_id, SUM(l.amount_cents) AS total
                        FROM journal_lines l
                        JOIN journal_entries e ON e.id = l.entry_id
                        JOIN accounts a        ON a.id = l.account_id
                        JOIN account_types t   ON t.code = a.account_type
                        WHERE t.statement = 'PROFIT_AND_LOSS'
                          AND e.entry_date BETWEEN ? AND ?
                        GROUP BY l.account_id, l.property_id""")
                .params(from.toString(), to.toString())
                .query((RowCallbackHandler) rs -> raw
                        .computeIfAbsent(rs.getLong("account_id"), k -> new HashMap<>())
                        .put(Jdbc.nullableLong(rs, "property_id"), rs.getLong("total")));

        Map<Long, String> columns = new LinkedHashMap<>();
        properties().forEach(p -> columns.put(p.id(), p.name()));
        if (raw.values().stream().anyMatch(byProperty -> byProperty.containsKey(null))) {
            columns.put(null, "Unassigned");
        }
        List<Long> keys = new ArrayList<>(columns.keySet());
        List<String> names = new ArrayList<>(columns.values());
        names.add("Total");

        Section income = section("Income", "INCOME", accounts, raw, keys);
        Section expenses = section("Expenses", "EXPENSE", accounts, raw, keys);
        List<Long> net = new ArrayList<>();
        for (int i = 0; i < income.totals().size(); i++) {
            net.add(income.totals().get(i) - expenses.totals().get(i));
        }
        return new ProfitAndLoss(from, to, names, income, expenses, net);
    }

    private static Section section(String title, String type, List<PlAccount> accounts,
                                   Map<Long, Map<Long, Long>> raw, List<Long> keys) {
        long[] totals = new long[keys.size() + 1];
        List<Row> rows = new ArrayList<>();
        for (PlAccount account : accounts) {
            if (!account.type().equals(type)) {
                continue;
            }
            Map<Long, Long> byProperty = raw.getOrDefault(account.id(), Map.of());
            List<Long> amounts = new ArrayList<>();
            long rowTotal = 0;
            for (int i = 0; i < keys.size(); i++) {
                long value = byProperty.getOrDefault(keys.get(i), 0L) * account.sign();
                amounts.add(value);
                totals[i] += value;
                rowTotal += value;
            }
            amounts.add(rowTotal);
            totals[keys.size()] += rowTotal;
            rows.add(new Row(account.name(), amounts));
        }
        List<Long> totalList = new ArrayList<>();
        for (long t : totals) {
            totalList.add(t);
        }
        return new Section(title, rows, totalList);
    }

    /** Balances on a date. Net income to date is a computed equity line, so no closing entries are needed. */
    public BalanceSheet balanceSheet(LocalDate asOf) {
        record Balance(String account, String type, long balance) {
        }
        List<Balance> balances = jdbc.sql("""
                        SELECT a.name, a.account_type, COALESCE(b.total, 0) * t.normal_sign AS balance
                        FROM accounts a
                        JOIN account_types t ON t.code = a.account_type
                        LEFT JOIN (
                          SELECT l.account_id, SUM(l.amount_cents) AS total
                          FROM journal_lines l
                          JOIN journal_entries e ON e.id = l.entry_id
                          WHERE e.entry_date <= ?
                          GROUP BY l.account_id
                        ) b ON b.account_id = a.id
                        WHERE t.statement = 'BALANCE_SHEET'
                        ORDER BY t.sort_order, a.number, a.name""")
                .param(asOf.toString())
                .query((rs, n) -> new Balance(rs.getString(1), rs.getString(2), rs.getLong(3)))
                .list();

        long netIncome = jdbc.sql("""
                        SELECT COALESCE(-SUM(l.amount_cents), 0)
                        FROM journal_lines l
                        JOIN journal_entries e ON e.id = l.entry_id
                        JOIN accounts a        ON a.id = l.account_id
                        JOIN account_types t   ON t.code = a.account_type
                        WHERE t.statement = 'PROFIT_AND_LOSS' AND e.entry_date <= ?""")
                .param(asOf.toString())
                .query(Long.class)
                .single();

        Map<String, List<BsRow>> rows = new HashMap<>();
        for (Balance b : balances) {
            rows.computeIfAbsent(b.type(), k -> new ArrayList<>()).add(new BsRow(b.account(), b.balance()));
        }
        List<BsRow> equityRows = new ArrayList<>(rows.getOrDefault("EQUITY", List.of()));
        equityRows.add(new BsRow("Net income to date (computed)", netIncome));
        return new BalanceSheet(asOf,
                bsSection("Assets", rows.getOrDefault("ASSET", List.of())),
                bsSection("Liabilities", rows.getOrDefault("LIABILITY", List.of())),
                bsSection("Equity", equityRows));
    }

    private static BsSection bsSection(String title, List<BsRow> rows) {
        return new BsSection(title, rows, rows.stream().mapToLong(BsRow::balance).sum());
    }

    /** Newest entries first, each with its lines. The self-join finds the entry that reversed it. */
    public List<EntryView> journal(int limit) {
        Map<Long, List<LineView>> lines = new HashMap<>();
        jdbc.sql("""
                        SELECT l.entry_id, a.name AS account, p.name AS property, l.amount_cents
                        FROM journal_lines l
                        JOIN accounts a ON a.id = l.account_id
                        LEFT JOIN properties p ON p.id = l.property_id
                        WHERE l.entry_id IN (
                          SELECT id FROM journal_entries ORDER BY entry_date DESC, id DESC LIMIT ?)
                        ORDER BY l.entry_id, l.line_no""")
                .param(limit)
                .query((RowCallbackHandler) rs -> {
                    long cents = rs.getLong("amount_cents");
                    lines.computeIfAbsent(rs.getLong("entry_id"), k -> new ArrayList<>())
                            .add(new LineView(rs.getString("account"), rs.getString("property"),
                                    Math.max(cents, 0), Math.max(-cents, 0)));
                });

        return jdbc.sql("""
                        SELECT e.id, e.entry_date, e.memo, e.reference, e.reverses_entry_id, r.id AS reversed_by
                        FROM journal_entries e
                        LEFT JOIN journal_entries r ON r.reverses_entry_id = e.id
                        ORDER BY e.entry_date DESC, e.id DESC
                        LIMIT ?""")
                .param(limit)
                .query((rs, n) -> new EntryView(rs.getLong("id"), rs.getString("entry_date"),
                        rs.getString("memo"), rs.getString("reference"),
                        Jdbc.nullableLong(rs, "reverses_entry_id"), Jdbc.nullableLong(rs, "reversed_by"),
                        lines.getOrDefault(rs.getLong("id"), List.of())))
                .list();
    }

    /** A whole-book check: every entry must sum to zero. */
    public String integrity() {
        long entries = jdbc.sql("SELECT COUNT(*) FROM journal_entries").query(Long.class).single();
        long lineCount = jdbc.sql("SELECT COUNT(*) FROM journal_lines").query(Long.class).single();
        long unbalanced = jdbc.sql("""
                        SELECT COUNT(*) FROM (
                          SELECT entry_id FROM journal_lines
                          GROUP BY entry_id HAVING SUM(amount_cents) <> 0)""")
                .query(Long.class)
                .single();
        return unbalanced == 0
                ? "%d entries and %d lines. Every entry sums to zero.".formatted(entries, lineCount)
                : "%d entries don't sum to zero. That's a bug.".formatted(unbalanced);
    }
}
