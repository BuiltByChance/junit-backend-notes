package notes.basics;

import static notes.basics.RetryPolicy.Verb.GET;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import notes.basics.RetryPolicy.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RetryExecutionStylesTest {
    private RetryPolicy policy;
    private List<Boolean> decisions;

    @BeforeEach
    void prepare() {
        policy = new RetryPolicy(3);
        decisions = new ArrayList<>();
    }

    @ParameterizedTest
    @CsvSource({"1, true", "3, false"})
    void eachRowGetsAFreshDecisionLog(int attempt, boolean expected) {
        decisions.add(policy.mayRetry(new Request(GET, null), 503, attempt));
        assertEquals(List.of(expected), decisions);
    }

    @RepeatedTest(3)
    void eachRunGetsAFreshDecisionLog(RepetitionInfo repetition) {
        Request request = new Request(GET, null);
        for (int attempt = 1; attempt <= 3; attempt++) {
            decisions.add(policy.mayRetry(request, 503, attempt));
        }
        assertEquals(List.of(true, true, false), decisions,
                () -> "重复轮次 " + repetition.getCurrentRepetition());
    }

    @TestFactory
    Stream<DynamicTest> upstreamStatusContracts() {
        record StatusRule(int status, boolean expected) {}
        List<StatusRule> rules = List.of(
                new StatusRule(429, true), new StatusRule(503, true), new StatusRule(404, false));
        RetryPolicy factoryPolicy = policy;
        return rules.stream().map(rule -> dynamicTest("GET 返回 " + rule.status(), () -> {
            assertSame(factoryPolicy, policy);
            assertEquals(rule.expected(), policy.mayRetry(new Request(GET, null), rule.status(), 1));
        }));
    }
}
