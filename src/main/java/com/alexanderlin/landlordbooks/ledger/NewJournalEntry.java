package com.alexanderlin.landlordbooks.ledger;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** A journal entry before it is posted. It can't be built unless it balances. */
public record NewJournalEntry(LocalDate date, String memo, String reference, List<JournalLine> lines) {

    public NewJournalEntry {
        Objects.requireNonNull(date, "date");
        lines = List.copyOf(lines);
        if (lines.size() < 2) {
            throw new LedgerException("A journal entry needs at least two lines.");
        }
        long sum = 0;
        for (JournalLine line : lines) {
            sum = Math.addExact(sum, line.amountCents());
        }
        if (sum != 0) {
            throw new LedgerException("Debits and credits are off by " + Money.format(Math.abs(sum)) + ".");
        }
    }
}
