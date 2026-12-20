package com.alexanderlin.landlordbooks.demo;

import com.alexanderlin.landlordbooks.ledger.JournalLine;
import com.alexanderlin.landlordbooks.ledger.LedgerService;
import com.alexanderlin.landlordbooks.ledger.NewJournalEntry;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Loads fake properties, accounts and two months of entries into an empty demo database.
 * Runs only under the "demo" profile, which uses its own database file.
 */
@Component
@Profile("demo")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private final JdbcClient jdbc;
    private final LedgerService ledger;
    private final TransactionTemplate tx;

    public DemoDataLoader(JdbcClient jdbc, LedgerService ledger, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.ledger = ledger;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        int existing = jdbc.sql("SELECT COUNT(*) FROM properties").query(Integer.class).single();
        if (existing > 0) {
            log.info("Demo data already loaded");
            return;
        }
        tx.executeWithoutResult(status -> load());
        log.info("Loaded demo data");
    }

    private void load() {
        long maple = property("Maple St duplex");
        long oak = property("Oak Ave house");
        long cedar = property("Cedar Ct fourplex");
        long elm = property("Elm St cottage");

        long checking = account("1000", "Operating checking", "ASSET");
        long depositBank = account("1010", "Security deposit account", "ASSET");
        long buildings = account("1500", "Rental property at cost", "ASSET");
        long depositsHeld = account("2000", "Tenant security deposits held", "LIABILITY");
        long mortgages = account("2100", "Mortgages payable", "LIABILITY");
        long equity = account("3000", "Owner equity", "EQUITY");
        long rentIncome = account("4000", "Rental income", "INCOME");
        long reimbursements = account("4100", "Tenant reimbursements", "INCOME");
        long interest = account("5000", "Mortgage interest", "EXPENSE");
        long repairs = account("5100", "Repairs and maintenance", "EXPENSE");
        long tax = account("5200", "Property tax", "EXPENSE");
        long insurance = account("5300", "Insurance", "EXPENSE");
        long utilities = account("5400", "Utilities", "EXPENSE");

        post("2026-11-01", "Opening balances", null,
                line(checking, null, 4_200_000), line(depositBank, null, 600_000),
                line(buildings, maple, 26_000_000), line(buildings, oak, 21_000_000),
                line(buildings, cedar, 32_000_000), line(buildings, elm, 11_000_000),
                line(mortgages, maple, -18_000_000), line(mortgages, oak, -15_000_000),
                line(mortgages, cedar, -23_000_000), line(mortgages, elm, -6_000_000),
                line(depositsHeld, null, -600_000), line(equity, null, -32_200_000));

        Map<Long, Long> rent = Map.of(maple, 290_000L, oak, 210_000L, cedar, 500_000L, elm, 135_000L);
        Map<Long, long[]> mortgage = Map.of(maple, new long[] {42_000, 90_000}, oak, new long[] {28_750, 81_250},
                cedar, new long[] {34_792, 110_208}, elm, new long[] {17_000, 35_000});
        List<Long> props = List.of(maple, oak, cedar, elm);

        for (String[] month : new String[][] {{"11", "November"}, {"12", "December"}}) {
            for (long p : props) {
                post("2026-" + month[0] + "-01", month[1] + " rent", null,
                        line(checking, null, rent.get(p)), line(rentIncome, p, -rent.get(p)));
            }
            for (long p : props) {
                long[] split = mortgage.get(p);
                post("2026-" + month[0] + "-05", month[1] + " mortgage payment", "Autopay",
                        line(mortgages, p, split[0]), line(interest, p, split[1]),
                        line(checking, null, -(split[0] + split[1])));
            }
            if (month[0].equals("11")) {
                long wrong = post("2026-11-08", "Gutter cleaning", "Chk 1043",
                        line(repairs, maple, 25_000), line(checking, null, -25_000));
                ledger.reverse(wrong, LocalDate.parse("2026-11-09"));
                post("2026-11-09", "Gutter cleaning", "Chk 1043",
                        line(repairs, oak, 25_000), line(checking, null, -25_000));
                post("2026-11-15", "Annual insurance premium", "Chk 1047",
                        line(insurance, cedar, 186_000), line(checking, null, -186_000));
            } else {
                post("2026-12-01", "Property tax, first half", "Chk 1049",
                        line(tax, maple, 234_000), line(checking, null, -234_000));
                post("2026-12-03", "Plumbing repair, kitchen sink", "Chk 1051",
                        line(repairs, oak, 48_500), line(checking, null, -48_500));
                post("2026-12-10", "Tenant reimbursement for drain repair", null,
                        line(checking, null, 12_000), line(reimbursements, oak, -12_000));
                post("2026-12-12", "Security deposit, new tenant in unit 3", null,
                        line(depositBank, null, 125_000), line(depositsHeld, cedar, -125_000));
            }
            post("2026-" + month[0] + "-20", month[1] + " water bill", "Autopay",
                    line(utilities, elm, 8_640), line(checking, null, -8_640));
        }
    }

    private long property(String name) {
        return jdbc.sql("INSERT INTO properties (name) VALUES (?) RETURNING id").param(name)
                .query(Long.class).single();
    }

    private long account(String number, String name, String type) {
        return jdbc.sql("INSERT INTO accounts (number, name, account_type) VALUES (?, ?, ?) RETURNING id")
                .params(number, name, type).query(Long.class).single();
    }

    private long post(String date, String memo, String reference, JournalLine... lines) {
        return ledger.post(new NewJournalEntry(LocalDate.parse(date), memo, reference, List.of(lines)));
    }

    private static JournalLine line(long account, Long property, long cents) {
        return new JournalLine(account, property, cents);
    }
}
