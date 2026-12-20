package com.alexanderlin.landlordbooks.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MoneyTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1234.56   | 123456",
            "1,234.56  | 123456",
            "$5        | 500",
            "0.1       | 10",
            "0.10      | 10",
            "' 12.00 ' | 1200"})
    void parsesToExactCents(String text, long cents) {
        assertThat(Money.parseCents(text)).isEqualTo(cents);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.234", "abc", "", "  "})
    void rejectsBadAmounts(String text) {
        assertThatThrownBy(() -> Money.parseCents(text)).isInstanceOf(LedgerException.class);
    }

    @Test
    void formatsCents() {
        assertThat(Money.format(123456)).isEqualTo("$1,234.56");
        assertThat(Money.format(-5)).isEqualTo("-$0.05");
        assertThat(Money.format(0)).isEqualTo("$0.00");
    }
}
