package notes.execution;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Execution(ExecutionMode.CONCURRENT)
class RateLimitConcurrencyTest {
    private static final String RATE_LIMIT = "notes.execution.rate-limit";
    private static int batchLimit = 100;

    private static boolean accepts(int batchSize) {
        return batchSize > 0 && batchSize <= batchLimit;
    }

    @Test
    @ResourceLock(value = RATE_LIMIT, mode = ResourceAccessMode.READ)
    void acceptsTheDefaultLimit() {
        assertTrue(accepts(100));
    }

    @Test
    @ResourceLock(value = RATE_LIMIT, mode = ResourceAccessMode.READ)
    void rejectsOversizedBatches() {
        assertFalse(accepts(101));
    }

    @Test
    @ResourceLock(value = RATE_LIMIT, mode = ResourceAccessMode.READ_WRITE)
    void temporarilyLimitsLargeRequests() {
        int previous = batchLimit;
        try {
            batchLimit = 20;
            assertTrue(accepts(20));
            assertFalse(accepts(21));
        } finally {
            batchLimit = previous;
        }
    }
}
