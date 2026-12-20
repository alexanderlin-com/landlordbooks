package com.alexanderlin.landlordbooks.web;

import com.alexanderlin.landlordbooks.ledger.JournalLine;
import com.alexanderlin.landlordbooks.ledger.LedgerException;
import com.alexanderlin.landlordbooks.ledger.LedgerService;
import com.alexanderlin.landlordbooks.ledger.Money;
import com.alexanderlin.landlordbooks.ledger.NewJournalEntry;
import com.alexanderlin.landlordbooks.reports.ReportService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class HomeController {

    private final LedgerService ledger;
    private final ReportService reports;
    private final Environment env;

    public HomeController(LedgerService ledger, ReportService reports, Environment env) {
        this.ledger = ledger;
        this.reports = reports;
        this.env = env;
    }

    @GetMapping("/")
    public String home(@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
                       Model model) {
        LocalDate today = LocalDate.now();
        LocalDate start = from != null ? from : today.withDayOfYear(1);
        LocalDate end = to != null ? to : today.withMonth(12).withDayOfMonth(31);
        model.addAttribute("today", today);
        model.addAttribute("demo", env.matchesProfiles("demo"));
        model.addAttribute("properties", reports.properties());
        model.addAttribute("accounts", reports.accounts());
        model.addAttribute("pl", reports.profitAndLoss(start, end));
        model.addAttribute("bs", reports.balanceSheet(today));
        model.addAttribute("journal", reports.journal(100));
        model.addAttribute("integrity", reports.integrity());
        return "index";
    }

    @PostMapping("/entries")
    public String post(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate date,
                       @RequestParam(required = false) Long propertyId,
                       @RequestParam long debitAccountId,
                       @RequestParam long creditAccountId,
                       @RequestParam String amount,
                       @RequestParam(required = false) String memo,
                       @RequestParam(required = false) String reference,
                       RedirectAttributes redirect) {
        try {
            if (debitAccountId == creditAccountId) {
                throw new LedgerException("Pick two different accounts.");
            }
            long cents = Money.parseCents(amount);
            if (cents <= 0) {
                throw new LedgerException("Enter an amount above zero.");
            }
            long id = ledger.post(new NewJournalEntry(date, memo, reference, List.of(
                    new JournalLine(debitAccountId, propertyId, cents),
                    new JournalLine(creditAccountId, propertyId, -cents))));
            redirect.addFlashAttribute("message", "Posted entry #" + id + ".");
        } catch (LedgerException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            redirect.addFlashAttribute("error", "The database refused that entry. Nothing was saved.");
        }
        return "redirect:/";
    }

    @PostMapping("/entries/{id}/reverse")
    public String reverse(@PathVariable long id, RedirectAttributes redirect) {
        try {
            long reversal = ledger.reverse(id, LocalDate.now());
            redirect.addFlashAttribute("message",
                    "Posted reversing entry #" + reversal + ". Entry #" + id + " is unchanged.");
        } catch (LedgerException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/";
    }
}
