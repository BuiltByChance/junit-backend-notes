package notes.backend;

import java.time.Clock;
import java.time.Instant;

public final class TransferService {
    public record Instruction(long sender, long recipient, long cents) {
        public Instruction {
            if (cents <= 0) {
                throw new IllegalArgumentException("Amount must be positive");
            }
            if (sender == recipient) {
                throw new IllegalArgumentException("Accounts must differ");
            }
        }
    }

    public record Receipt(Instruction instruction, Instant bookedAt) {}

    @FunctionalInterface
    public interface Ledger {
        void post(Instruction instruction);
    }

    private final Ledger ledger;
    private final Clock clock;

    public TransferService(Ledger ledger, Clock clock) {
        this.ledger = ledger;
        this.clock = clock;
    }

    public Receipt transfer(long sender, long recipient, long cents) {
        Instruction instruction = new Instruction(sender, recipient, cents);
        ledger.post(instruction);
        return new Receipt(instruction, clock.instant());
    }
}
