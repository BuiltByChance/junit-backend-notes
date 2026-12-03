package notes.backend;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(FixedClockExtension.class)
class JdbcTransferLedgerIT {
    private Connection observer;
    private TransferService service;

    @BeforeEach
    void openDatabase(Clock clock) throws SQLException {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:transfer_" + UUID.randomUUID());
        observer = source.getConnection();
        try (Statement setup = observer.createStatement()) {
            setup.executeUpdate("CREATE TABLE accounts (id BIGINT PRIMARY KEY, cents BIGINT NOT NULL)");
            setup.executeUpdate("INSERT INTO accounts VALUES (1, 10000), (2, 1000)");
        }
        service = new TransferService(new JdbcTransferLedger(source), clock);
    }

    @AfterEach
    void closeDatabase() throws SQLException {
        if (observer != null) {
            observer.close();
        }
    }

    @Test
    void commitsBothBalances() throws SQLException {
        service.transfer(1, 2, 250);

        assertEquals(Map.of(1L, 9750L, 2L, 1250L), balances());
    }

    @Test
    void rollsBackDebitWhenRecipientIsMissing() throws SQLException {
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> service.transfer(1, 99, 250));

        assertEquals("Recipient missing", failure.getMessage());
        assertEquals(Map.of(1L, 10000L, 2L, 1000L), balances());
    }

    private Map<Long, Long> balances() throws SQLException {
        Map<Long, Long> result = new HashMap<>();
        try (Statement query = observer.createStatement();
             ResultSet rows = query.executeQuery("SELECT id, cents FROM accounts")) {
            while (rows.next()) {
                result.put(rows.getLong("id"), rows.getLong("cents"));
            }
        }
        return result;
    }
}
