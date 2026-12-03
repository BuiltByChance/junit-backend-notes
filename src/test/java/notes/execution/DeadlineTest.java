package notes.execution;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.opentest4j.AssertionFailedError;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class DeadlineTest {
    private final ThreadLocal<String> tenant = new ThreadLocal<>();
    private static final Duration LIMIT = Duration.ofSeconds(5);

    @BeforeEach
    void enterTenant() {
        tenant.set("warehouse-eu");
    }

    @AfterEach
    void leaveTenant() {
        tenant.remove();
    }

    @Test
    void ordinaryTimeoutPreservesTenant() {
        String current = assertTimeout(LIMIT, tenant::get);
        assertEquals("warehouse-eu", current);
    }

    @Test
    void preemptiveTimeoutUsesAnotherThread() {
        String current = assertTimeoutPreemptively(LIMIT, tenant::get);
        assertNull(current);
    }

    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SAME_THREAD)
    void methodDeadlinePreservesTenant() {
        assertEquals("warehouse-eu", tenant.get());
    }

    @Test
    void missingAcknowledgementExceedsDeadline() {
        CountDownLatch acknowledgement = new CountDownLatch(1);
        assertThrows(AssertionFailedError.class, () ->
                assertTimeoutPreemptively(Duration.ofMillis(100), () -> {
                    acknowledgement.await();
                }));
    }
}
