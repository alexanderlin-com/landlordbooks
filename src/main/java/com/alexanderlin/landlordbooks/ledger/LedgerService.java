package com.alexanderlin.landlordbooks.ledger;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The only way entries get into the ledger. Entries are inserted, never updated or deleted. */
@Service
public class LedgerService {

    private record Original(String memo, String reference, Long reversesEntryId) {
    }

    private final JdbcClient jdbc;

    public LedgerService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public long post(NewJournalEntry entry) {
        return insert(entry, null);
    }

    /** Posts a new entry that cancels {@code entryId}. The original stays unchanged. */
    @Transactional
    public long reverse(long entryId, LocalDate date) {
        Original original = jdbc.sql("SELECT memo, reference, reverses_entry_id FROM journal_entries WHERE id = ?")
                .param(entryId)
                .query((rs, n) -> new Original(rs.getString("memo"), rs.getString("reference"),
                        Jdbc.nullableLong(rs, "reverses_entry_id")))
                .optional()
                .orElseThrow(() -> new LedgerException("Entry #" + entryId + " doesn't exist."));
        if (original.reversesEntryId() != null) {
            throw new LedgerException("A reversing entry can't be reversed.");
        }
        int alreadyReversed = jdbc.sql("SELECT COUNT(*) FROM journal_entries WHERE reverses_entry_id = ?")
                .param(entryId)
                .query(Integer.class)
                .single();
        if (alreadyReversed > 0) {
            throw new LedgerException("Entry #" + entryId + " is already reversed.");
        }

        List<JournalLine> negated = jdbc.sql("""
                        SELECT account_id, property_id, amount_cents
                        FROM journal_lines WHERE entry_id = ? ORDER BY line_no""")
                .param(entryId)
                .query((rs, n) -> new JournalLine(rs.getLong("account_id"),
                        Jdbc.nullableLong(rs, "property_id"), -rs.getLong("amount_cents")))
                .list();
        String memo = "Reversal of #" + entryId + (original.memo() == null ? "" : ": " + original.memo());
        return insert(new NewJournalEntry(date, memo, original.reference(), negated), entryId);
    }

    private long insert(NewJournalEntry entry, Long reversesEntryId) {
        long id = jdbc.sql("""
                        INSERT INTO journal_entries (entry_date, memo, reference, reverses_entry_id, posted_at)
                        VALUES (?, ?, ?, ?, ?)
                        RETURNING id""")
                .params(entry.date().toString(), blankToNull(entry.memo()), blankToNull(entry.reference()),
                        reversesEntryId, Instant.now().toString())
                .query(Long.class)
                .single();

        int lineNo = 1;
        for (JournalLine line : entry.lines()) {
            jdbc.sql("""
                            INSERT INTO journal_lines (entry_id, line_no, account_id, property_id, amount_cents)
                            VALUES (?, ?, ?, ?, ?)""")
                    .params(id, lineNo++, line.accountId(), line.propertyId(), line.amountCents())
                    .update();
        }

        // Belt and braces: check what actually landed in the database before committing.
        long sum = jdbc.sql("SELECT COALESCE(SUM(amount_cents), 0) FROM journal_lines WHERE entry_id = ?")
                .param(id)
                .query(Long.class)
                .single();
        if (sum != 0) {
            throw new IllegalStateException("Entry " + id + " does not sum to zero after insert");
        }
        return id;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
