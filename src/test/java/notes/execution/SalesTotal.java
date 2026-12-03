package notes.execution;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;

record SalesTotal(int orders, long revenueInCents) {
    String toCsvRow() {
        return orders + "," + revenueInCents;
    }

    void export(Path file) throws IOException {
        Files.write(file, List.of("orders,revenue_in_cents", toCsvRow()), UTF_8);
    }
}
