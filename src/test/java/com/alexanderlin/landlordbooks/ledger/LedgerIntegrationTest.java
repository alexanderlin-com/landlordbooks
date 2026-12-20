package com.alexanderlin.landlordbooks.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.alexanderlin.landlordbooks.reports.ReportService;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Runs against a real SQLite file in a temp folder, with Flyway applying the real migrations. */
@SpringBootTest
class LedgerIntegrationTest {

    @DynamicPropertySource
    static void tempDatabase(DynamicPropertyRegistry registry) throws IOException {
        String dir = Files.createTempDirectory("landlordbooks-test").toString();
        registry.add("landlordbooks.data-dir", () -> dir);
    }

    @Autowired
    LedgerService ledger;

    @Autowired
    ReportService reports;

    @Autowired
    JdbcClient jdbc;

    long property;
    long checking;
    long rent;

    @BeforeEach
    void fakeChartOfAccounts() {
        String suffix = UUID.randomUUID().toString();
        property = insert("INSERT INTO properties (name) VALUES (?) RETURNING id", "Test house " + suffix);
        checking = insert("INSERT INTO accounts (name, account_type) VALUES (?, 'ASSET') RETURNING id",
                "Checking " + suffix);
        rent = insert("INSERT INTO accounts (name, account_type) VALUES (?, 'INCOME') RETURNING id",
                "Rent " + suffix);
    }

    @Test
    void postedEntryIsStoredAndSumsToZero() {
        long id = postRent(120_000);
        List<Long> amounts = jdbc.sql("SELECT amount_cents FROM journal_lines WHERE entry_id = ? ORDER BY line_no")
                .param(id).query(Long.class).list();
        assertThat(amounts).containsExactly(120_000L, -120_000L);
    }

    @Test
    void postedEntryCannotBeUpdated() {
        long id = postRent(1_000);
        assertThatThrownBy(() -> jdbc.sql("UPDATE journal_entries SET memo = 'changed' WHERE id = ?")
                .param(id).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("immutable");
    }

    @Test
    void postedLinesCannotBeDeleted() {
        long id = postRent(1_000);
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM journal_lines WHERE entry_id = ?").param(id).update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("immutable");
    }

    @Test
    void reversalNegatesTheLinesAndCanOnlyHappenOnce() {
        long id = postRent(50_000);
        long reversal = ledger.reverse(id, LocalDate.of(2026, 3, 2));

        List<Long> amounts = jdbc.sql("SELECT amount_cents FROM journal_lines WHERE entry_id = ? ORDER BY line_no")
                .param(reversal).query(Long.class).list();
        assertThat(amounts).containsExactly(-50_000L, 50_000L);
        assertThatThrownBy(() -> ledger.reverse(id, LocalDate.of(2026, 3, 3)))
                .isInstanceOf(LedgerException.class).hasMessageContaining("already reversed");
        assertThatThrownBy(() -> ledger.reverse(reversal, LocalDate.of(2026, 3, 3)))
                .isInstanceOf(LedgerException.class);
    }

    @Test
    void foreignKeysAreEnforcedAndTheWholeEntryRollsBack() {
        long before = count();
        assertThatThrownBy(() -> ledger.post(new NewJournalEntry(LocalDate.of(2026, 3, 1), "bad", null,
                List.of(new JournalLine(checking, null, 100), new JournalLine(999_999, null, -100)))))
                .isInstanceOf(DataAccessException.class);
        assertThat(count()).isEqualTo(before);
    }

    @Test
    void strictTablesRejectTheWrongType() {
        assertThatThrownBy(() -> jdbc.sql("INSERT INTO properties (name, is_active) VALUES ('x', 'yes')").update())
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void balanceSheetBalances() {
        postRent(75_000);
        assertThat(reports.balanceSheet(LocalDate.of(2026, 12, 31)).balanced()).isTrue();
        assertThat(reports.integrity()).contains("Every entry sums to zero");
    }

    private long postRent(long cents) {
        return ledger.post(new NewJournalEntry(LocalDate.of(2026, 3, 1), "Rent", null, List.of(
                new JournalLine(checking, null, cents), new JournalLine(rent, property, -cents))));
    }

    private long insert(String sql, String name) {
        return jdbc.sql(sql).param(name).query(Long.class).single();
    }

    private long count() {
        return jdbc.sql("SELECT COUNT(*) FROM journal_entries").query(Long.class).single();
    }
}
