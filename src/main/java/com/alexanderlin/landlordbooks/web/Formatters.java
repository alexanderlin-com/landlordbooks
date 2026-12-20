package com.alexanderlin.landlordbooks.web;

import com.alexanderlin.landlordbooks.ledger.Money;
import org.springframework.stereotype.Component;

/** Formatting helpers for templates, used as {@code @fmt}. */
@Component("fmt")
public class Formatters {

    public String money(long cents) {
        return Money.format(cents);
    }

    public String moneyOrDash(long cents) {
        return cents == 0 ? "—" : Money.format(cents);
    }

    public String moneyOrBlank(long cents) {
        return cents == 0 ? "" : Money.format(cents);
    }
}
