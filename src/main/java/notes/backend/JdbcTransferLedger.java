package notes.backend;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;

public final class JdbcTransferLedger implements TransferService.Ledger {
    private final DataSource accounts;

    public JdbcTransferLedger(DataSource accounts) {
        this.accounts = accounts;
    }

    @Override
    public void post(TransferService.Instruction instruction) {
        try (Connection connection = accounts.getConnection()) {
            connection.setAutoCommit(false);
            try {
                debit(connection, instruction);
                credit(connection, instruction);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Could not post transfer", failure);
        }
    }

    private static void debit(Connection connection, TransferService.Instruction instruction)
            throws SQLException {
        String sql = "UPDATE accounts SET cents = cents - ? WHERE id = ? AND cents >= ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, instruction.cents());
            statement.setLong(2, instruction.sender());
            statement.setLong(3, instruction.cents());
            if (statement.executeUpdate() != 1) {
                throw new IllegalArgumentException("Sender missing or balance too low");
            }
        }
    }

    private static void credit(Connection connection, TransferService.Instruction instruction)
            throws SQLException {
        String sql = "UPDATE accounts SET cents = cents + ? WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, instruction.cents());
            statement.setLong(2, instruction.recipient());
            if (statement.executeUpdate() != 1) {
                throw new IllegalArgumentException("Recipient missing");
            }
        }
    }
}
