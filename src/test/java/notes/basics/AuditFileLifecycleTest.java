package notes.basics;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuditFileLifecycleTest {
    private RandomAccessFile audit;

    @BeforeAll
    void openAuditFile(@TempDir Path directory) throws IOException {
        audit = new RandomAccessFile(directory.resolve("audit.bin").toFile(), "rw");
    }

    @BeforeEach
    void startEmpty() throws IOException {
        assertAll(() -> assertEquals(0L, audit.length()),
                () -> assertEquals(0L, audit.getFilePointer()));
    }

    @Test
    void oneRecordOccupiesEightBytes() throws IOException {
        audit.writeLong(42L);
        assertEquals(Long.BYTES, audit.length());
    }

    @Test
    void recordsCanBeReadInWriteOrder() throws IOException {
        audit.writeLong(72L);
        audit.writeLong(18L);
        audit.seek(0);
        assertEquals(72L, audit.readLong());
        assertEquals(18L, audit.readLong());
    }

    @AfterEach
    void truncateAuditFile() throws IOException {
        audit.setLength(0);
    }

    @AfterAll
    void closeAuditFile() throws IOException {
        audit.close();
    }
}
