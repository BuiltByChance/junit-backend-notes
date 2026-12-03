package notes.migration;

import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.Properties;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class LegacyTimeoutSettingTest {
    private final Properties config = new Properties();

    @Before
    public void configureTimeout() {
        config.setProperty("request.timeout", "PT2S");
    }

    @Test
    public void readsConfiguredDuration() {
        assertEquals("request.timeout must use an ISO-8601 duration", Duration.ofSeconds(2),
                Duration.parse(config.getProperty("request.timeout")));
    }

    @Test(expected = DateTimeParseException.class)
    public void rejectsBareNumber() {
        config.setProperty("request.timeout", "2");
        Duration.parse(config.getProperty("request.timeout"));
    }
}
