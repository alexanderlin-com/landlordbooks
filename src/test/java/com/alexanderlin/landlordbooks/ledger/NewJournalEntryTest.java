package com.alexanderlin.landlordbooks.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class NewJournalEntryTest {

    private static final LocalDate DAY = LocalDate.of(2026, 1, 15);

    @Test
    void balancedEntryIsAccepted() {
        var entry = new NewJournalEntry(DAY, "Rent", null,
                List.of(new JournalLine(1, 7L, 150_000), new JournalLine(2, 7L, -150_000)));
        assertThat(entry.lines()).hasSize(2);
    }

    @Test
    void unbalancedEntryIsRejected() {
        assertThatThrownBy(() -> new NewJournalEntry(DAY, "Rent", null,
                List.of(new JournalLine(1, null, 150_000), new JournalLine(2, null, -149_999))))
                .isInstanceOf(LedgerException.class)
                .hasMessage("Debits and credits are off by $0.01.");
    }

    @Test
    void singleLineIsRejected() {
        assertThatThrownBy(() -> new NewJournalEntry(DAY, null, null, List.of(new JournalLine(1, null, 100))))
                .isInstanceOf(LedgerException.class);
    }

    @Test
    void zeroLineIsRejected() {
        assertThatThrownBy(() -> new JournalLine(1, null, 0)).isInstanceOf(LedgerException.class);
    }

    @Test
    void linesAreCopiedSoTheEntryCannotChangeLater() {
        var lines = new java.util.ArrayList<>(List.of(new JournalLine(1, null, 5), new JournalLine(2, null, -5)));
        var entry = new NewJournalEntry(DAY, null, null, lines);
        lines.add(new JournalLine(3, null, 99));
        assertThat(entry.lines()).hasSize(2);
    }
}
