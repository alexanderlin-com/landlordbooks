package com.alexanderlin.landlordbooks.ledger;

/**
 * One line of a journal entry.
 *
 * @param propertyId  the property this line is tagged with, or null
 * @param amountCents positive for a debit, negative for a credit; never zero
 */
public record JournalLine(long accountId, Long propertyId, long amountCents) {

    public JournalLine {
        if (amountCents == 0) {
            throw new LedgerException("A journal line can't be zero.");
        }
    }
}
