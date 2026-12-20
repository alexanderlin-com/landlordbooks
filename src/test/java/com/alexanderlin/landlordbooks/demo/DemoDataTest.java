package com.alexanderlin.landlordbooks.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.alexanderlin.landlordbooks.reports.ReportService;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ActiveProfiles("demo")
class DemoDataTest {

    @DynamicPropertySource
    static void tempDatabase(DynamicPropertyRegistry registry) throws IOException {
        String dir = Files.createTempDirectory("landlordbooks-demo-test").toString();
        registry.add("landlordbooks.data-dir", () -> dir);
    }

    @Autowired
    ReportService reports;

    @Test
    void demoBooksMatchTheHandCount() {
        var pl = reports.profitAndLoss(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 31));
        assertThat(pl.netIncome().getLast()).isEqualTo(1_138_304L); // $11,383.04
        assertThat(reports.balanceSheet(LocalDate.of(2026, 12, 31)).balanced()).isTrue();
        assertThat(reports.integrity()).contains("Every entry sums to zero");
    }
}
