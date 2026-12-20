package com.alexanderlin.landlordbooks.ledger;

import java.math.BigDecimal;
import java.util.Locale;

/** Money is a {@code long} of cents. BigDecimal is used only to parse and format. */
public final class Money {

    private Money() {
    }

    public static long parseCents(String text) {
        if (text == null || text.isBlank()) {
            throw new LedgerException("Enter an amount.");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(text.strip().replace(",", "").replace("$", ""));
        } catch (NumberFormatException e) {
            throw new LedgerException("Amounts look like 1234.56.");
        }
        if (value.scale() > 2) {
            throw new LedgerException("Amounts have at most two decimal places.");
        }
        try {
            return value.movePointRight(2).longValueExact();
        } catch (ArithmeticException e) {
            throw new LedgerException("That amount is too large.");
        }
    }

    public static String format(long cents) {
        BigDecimal value = BigDecimal.valueOf(cents, 2);
        return (cents < 0 ? "-$" : "$") + String.format(Locale.US, "%,.2f", value.abs());
    }
}
