package notes.execution;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ExportConditionsTest {
    @Test
    @Disabled("教学示例：旧版表头契约已暂停，启用时可看见字段名差异")
    void legacyHeaderUsesYuan(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("daily.csv");
        new SalesTotal(1, 300).export(file);
        assertEquals("orders,revenue_in_yuan", Files.readAllLines(file, UTF_8).get(0));
    }

    @Test
    @EnabledIfSystemProperty(named = "notes.export.format", matches = "csv")
    void csvIncludesColumnNames(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("daily.csv");
        new SalesTotal(1, 300).export(file);
        assertEquals("orders,revenue_in_cents", Files.readAllLines(file, UTF_8).get(0));
    }

    @Test
    void importedFixtureHasOneOrder(@TempDir Path directory) throws IOException {
        Path fixture = directory.resolve("import.csv");
        if (Boolean.getBoolean("notes.export.fixture")) {
            Files.write(fixture, List.of("orders,revenue_in_cents", "1,300"), UTF_8);
        }

        assumeTrue(Files.isRegularFile(fixture), "此轮没有提供导入样本");
        List<String> lines = Files.readAllLines(fixture, UTF_8);
        assertEquals("1,300", lines.get(1));
    }
}
