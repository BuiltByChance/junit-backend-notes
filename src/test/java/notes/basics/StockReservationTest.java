package notes.basics;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("库存预留")
class StockReservationTest {
    private final StockLedger stock = new StockLedger(3);

    @Test
    @DisplayName("预留两件后，回执标明订单、数量和余量")
    void reservationReportsRemainingStock() {
        String orderId = "order-17";

        StockLedger.Reservation receipt = stock.reserve(orderId, 2);

        assertAll("预留回执",
                () -> assertEquals(orderId, receipt.orderId()),
                () -> assertEquals(2, receipt.quantity()),
                () -> assertEquals(1, receipt.remaining()));
    }

    @Test
    void recordsOrdersInArrivalOrder() {
        stock.reserve("order-B", 1);
        stock.reserve("order-A", 1);

        assertIterableEquals(List.of("order-B", "order-A"), stock.recordedOrders());
    }

    @Test
    void rejectsZeroQuantity() {
        assertThrowsExactly(IllegalArgumentException.class, () -> stock.reserve("order-0", 0));
        assertEquals(3, stock.available());
    }

    @Nested
    @DisplayName("已经预留最后三件")
    class WhenSoldOut {
        @BeforeEach
        void takeLastUnits() {
            stock.reserve("first", 3);
        }

        @Test
        void rejectsAdditionalOrderWithoutWritingIt() {
            StockLedger.InsufficientStock error = assertThrows(StockLedger.InsufficientStock.class,
                    () -> stock.reserve("second", 1));

            assertAll("缺货后的结果",
                    () -> assertEquals(0, error.available()),
                    () -> assertEquals(0, stock.available()),
                    () -> assertIterableEquals(List.of("first"), stock.recordedOrders()));
        }
    }
}
