package notes.basics;

import static notes.basics.RetryPolicy.Verb.GET;
import static notes.basics.RetryPolicy.Verb.POST;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;
import notes.basics.RetryPolicy.Request;
import notes.basics.RetryPolicy.Verb;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RetryPolicyDataTest {
    private final RetryPolicy policy = new RetryPolicy(3);

    @ParameterizedTest(name = "[{index}] HTTP {0} 允许重试读取")
    @ValueSource(ints = {429, 503})
    void retriesTransientReadFailure(int status) {
        assertTrue(policy.mayRetry(new Request(GET, null), status, 1));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsWriteWithoutUsableKey(String key) {
        assertFalse(policy.mayRetry(new Request(POST, key), 503, 1));
    }

    @ParameterizedTest
    @EnumSource(value = Verb.class, names = {"GET", "HEAD"})
    void safeReadsNeedNoKey(Verb verb) {
        assertTrue(policy.mayRetry(new Request(verb, null), 503, 1));
    }

    @ParameterizedTest(name = "[{index}] HTTP {0}，已试 {1} 次，允许重试 = {2}")
    @CsvSource({"503, 2, true", "503, 3, false", "500, 1, false", "200, 1, false"})
    void respectsStatusAndBudget(int status, int completedAttempts, boolean expected) {
        assertEquals(expected, policy.mayRetry(new Request(GET, null), status, completedAttempts));
    }

    static Stream<Arguments> writeCases() {
        return Stream.of(
                Arguments.of(new Request(POST, "payment-9"), 503, 1, true),
                Arguments.of(new Request(POST, null), 429, 1, false),
                Arguments.of(new Request(POST, "payment-9"), 503, 3, false));
    }

    @ParameterizedTest
    @MethodSource("writeCases")
    void appliesWritePolicy(Request request, int status, int completedAttempts, boolean expected) {
        assertEquals(expected, policy.mayRetry(request, status, completedAttempts));
    }
}
