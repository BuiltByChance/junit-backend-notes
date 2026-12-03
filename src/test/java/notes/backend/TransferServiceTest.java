package notes.backend;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(FixedClockExtension.class)
class TransferServiceTest {
    private final List<TransferService.Instruction> posted = new ArrayList<>();

    @Test
    void postsOnceAndDatesReceipt(Clock clock) {
        TransferService service = new TransferService(posted::add, clock);
        TransferService.Instruction expected = new TransferService.Instruction(1, 2, 250);

        TransferService.Receipt receipt = service.transfer(1, 2, 250);

        assertAll(
                () -> assertEquals(List.of(expected), posted),
                () -> assertEquals(expected, receipt.instruction()),
                () -> assertEquals(Instant.parse("2025-01-01T00:00:00Z"), receipt.bookedAt()));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejectsNonPositiveAmountBeforePosting(long cents, Clock clock) {
        TransferService service = new TransferService(posted::add, clock);

        assertThrows(IllegalArgumentException.class, () -> service.transfer(1, 2, cents));
        assertTrue(posted.isEmpty());
    }

    @Test
    void rejectsSameAccountBeforePosting(Clock clock) {
        TransferService service = new TransferService(posted::add, clock);

        assertThrows(IllegalArgumentException.class, () -> service.transfer(1, 1, 250));
        assertTrue(posted.isEmpty());
    }
}
