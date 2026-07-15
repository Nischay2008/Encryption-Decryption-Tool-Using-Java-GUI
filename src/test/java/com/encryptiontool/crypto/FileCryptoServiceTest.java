package com.encryptiontool.crypto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileCryptoServiceTest {
    @TempDir Path tempDirectory;
    private final FileCryptoService service = new FileCryptoService();

    @Test
    void roundTripRestoresOriginalBytes() throws Exception {
        Path source = tempDirectory.resolve("report.txt");
        Path encrypted = tempDirectory.resolve("report.txt.enc");
        Path restored = tempDirectory.resolve("report-restored.txt");
        byte[] original = "Confidential project report".getBytes(StandardCharsets.UTF_8);
        Files.write(source, original);

        service.encrypt(source, encrypted, "correct horse battery staple".toCharArray());
        service.decrypt(encrypted, restored, "correct horse battery staple".toCharArray());

        assertArrayEquals(original, Files.readAllBytes(restored));
    }

    @Test
    void wrongPasswordDoesNotLeaveOutputFile() throws Exception {
        Path source = tempDirectory.resolve("source.txt");
        Path encrypted = tempDirectory.resolve("source.enc");
        Path attemptedOutput = tempDirectory.resolve("attempt.txt");
        Files.writeString(source, "secret");
        service.encrypt(source, encrypted, "password-one".toCharArray());

        assertThrows(CryptoException.class,
                () -> service.decrypt(encrypted, attemptedOutput, "password-two".toCharArray()));

        org.junit.jupiter.api.Assertions.assertFalse(Files.exists(attemptedOutput));
    }
}
