package com.alexanderlin.landlordbooks.ledger;

/** A ledger rule was broken. The message is safe to show the user. */
public class LedgerException extends RuntimeException {

    public LedgerException(String message) {
        super(message);
    }
}
