package notes.migration;

import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TimeoutSettingTest {
    private final Properties config = new Properties();

    @BeforeEach
    void configureTimeout() {
        config.setProperty("request.timeout", "PT2S");
    }

    @Test
    void readsConfiguredDuration() {
        assertEquals(Duration.ofSeconds(2), Duration.parse(config.getProperty("request.timeout")),
                "request.timeout must use an ISO-8601 duration");
    }

    @Test
    void rejectsBareNumber() {
        config.setProperty("request.timeout", "2");
        String raw = config.getProperty("request.timeout");
        DateTimeParseException error = assertThrows(DateTimeParseException.class,
                () -> Duration.parse(raw));
        assertEquals("2", error.getParsedString());
    }
}
