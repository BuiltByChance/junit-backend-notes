package notes.execution;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("report")
class ReportExportTest {
    @Test
    @Tag("fast")
    void encodesRevenueInCents() {
        assertEquals("2,1999", new SalesTotal(2, 1999).toCsvRow());
    }

    @Test
    @Tag("file")
    void writesDailyReport(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("daily.csv");
        new SalesTotal(2, 1999).export(file);

        assertEquals(List.of("orders,revenue_in_cents", "2,1999"), Files.readAllLines(file, UTF_8));
    }
}
