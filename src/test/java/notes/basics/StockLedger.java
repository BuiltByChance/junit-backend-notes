package notes.basics;

import java.util.ArrayList;
import java.util.List;

final class StockLedger {
    record Reservation(String orderId, int quantity, int remaining) {}

    static class InsufficientStock extends IllegalStateException {
        private final int available;

        InsufficientStock(int available) {
            super("Insufficient stock");
            this.available = available;
        }

        int available() {
            return available;
        }
    }

    private int available;
    private final List<String> recordedOrders = new ArrayList<>();

    StockLedger(int available) {
        this.available = available;
    }

    Reservation reserve(String orderId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        if (quantity > available) {
            throw new InsufficientStock(available);
        }
        available -= quantity;
        recordedOrders.add(orderId);
        return new Reservation(orderId, quantity, available);
    }

    int available() {
        return available;
    }

    List<String> recordedOrders() {
        return List.copyOf(recordedOrders);
    }
}
