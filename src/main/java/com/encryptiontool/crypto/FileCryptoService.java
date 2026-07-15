package com.encryptiontool.crypto;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

/** Encrypts and decrypts files using an authenticated, self-describing binary format. */
public final class FileCryptoService {
    private static final byte[] MAGIC = {'E', 'D', 'T', '1'};
    private static final byte FORMAT_VERSION = 1;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int KEY_BITS = 256;
    private static final int PBKDF2_ITERATIONS = 210_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    public void encrypt(Path input, Path output, char[] password) throws CryptoException {
        validateRequest(input, output, password);
        byte[] salt = randomBytes(SALT_BYTES);
        byte[] iv = randomBytes(IV_BYTES);
        byte[] header = header(salt, iv);
        try {
            Cipher cipher = cipher(Cipher.ENCRYPT_MODE, password, salt, iv);
            cipher.updateAAD(header);
            try (var in = new BufferedInputStream(Files.newInputStream(input));
                 var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(output)))) {
                out.write(header);
                transfer(in, out, cipher);
            }
        } catch (IOException | GeneralSecurityException e) {
            deleteIncompleteOutput(output);
            throw new CryptoException("Could not encrypt the file.", e);
        } finally {
            Arrays.fill(salt, (byte) 0);
            Arrays.fill(iv, (byte) 0);
        }
    }

    public void decrypt(Path input, Path output, char[] password) throws CryptoException {
        validateRequest(input, output, password);
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(input)))) {
            byte[] header = readHeader(in);
            byte[] salt = Arrays.copyOfRange(header, 5, 5 + SALT_BYTES);
            byte[] iv = Arrays.copyOfRange(header, 5 + SALT_BYTES, header.length);
            try {
                Cipher cipher = cipher(Cipher.DECRYPT_MODE, password, salt, iv);
                cipher.updateAAD(header);
                try (var out = new BufferedOutputStream(Files.newOutputStream(output))) {
                    transfer(in, out, cipher);
                }
            } finally {
                Arrays.fill(salt, (byte) 0);
                Arrays.fill(iv, (byte) 0);
            }
        } catch (AEADBadTagException e) {
            deleteIncompleteOutput(output);
            throw new CryptoException("Decryption failed. The password is incorrect or the file was modified.");
        } catch (IOException | GeneralSecurityException e) {
            deleteIncompleteOutput(output);
            throw new CryptoException("Could not decrypt this file. Ensure it was created by this application.", e);
        }
    }

    private static void transfer(BufferedInputStream in, DataOutputStream out, Cipher cipher)
            throws IOException, GeneralSecurityException {
        byte[] buffer = new byte[8192];
        int bytesRead;
        while ((bytesRead = in.read(buffer)) != -1) {
            byte[] encrypted = cipher.update(buffer, 0, bytesRead);
            if (encrypted != null) out.write(encrypted);
        }
        byte[] finalBytes = cipher.doFinal();
        if (finalBytes != null) out.write(finalBytes);
        Arrays.fill(buffer, (byte) 0);
    }

    private static void transfer(DataInputStream in, BufferedOutputStream out, Cipher cipher)
            throws IOException, GeneralSecurityException {
        byte[] buffer = new byte[8192];
        int bytesRead;
        while ((bytesRead = in.read(buffer)) != -1) {
            byte[] decrypted = cipher.update(buffer, 0, bytesRead);
            if (decrypted != null) out.write(decrypted);
        }
        byte[] finalBytes = cipher.doFinal();
        if (finalBytes != null) out.write(finalBytes);
        Arrays.fill(buffer, (byte) 0);
    }

    private static byte[] readHeader(DataInputStream input) throws IOException, CryptoException {
        byte[] header = input.readNBytes(MAGIC.length + 1 + SALT_BYTES + IV_BYTES);
        if (header.length != MAGIC.length + 1 + SALT_BYTES + IV_BYTES
                || !Arrays.equals(MAGIC, Arrays.copyOf(header, MAGIC.length))
                || header[MAGIC.length] != FORMAT_VERSION) {
            throw new CryptoException("This is not a supported encrypted file.");
        }
        return header;
    }

    private static Cipher cipher(int mode, char[] password, byte[] salt, byte[] iv) throws GeneralSecurityException {
        PBEKeySpec keySpec = new PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_BITS);
        try {
            byte[] keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).getEncoded();
            try {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(mode, new SecretKeySpec(keyBytes, "AES"), new GCMParameterSpec(128, iv));
                return cipher;
            } finally {
                Arrays.fill(keyBytes, (byte) 0);
            }
        } finally {
            keySpec.clearPassword();
        }
    }

    private static byte[] header(byte[] salt, byte[] iv) {
        byte[] result = new byte[MAGIC.length + 1 + salt.length + iv.length];
        System.arraycopy(MAGIC, 0, result, 0, MAGIC.length);
        result[MAGIC.length] = FORMAT_VERSION;
        System.arraycopy(salt, 0, result, MAGIC.length + 1, salt.length);
        System.arraycopy(iv, 0, result, MAGIC.length + 1 + salt.length, iv.length);
        return result;
    }

    private static byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    private static void validateRequest(Path input, Path output, char[] password) throws CryptoException {
        if (input == null || !Files.isRegularFile(input)) throw new CryptoException("Choose a valid input file.");
        if (output == null) throw new CryptoException("Choose an output location.");
        if (Files.exists(output)) throw new CryptoException("The output file already exists. Choose a different name.");
        if (password == null || password.length == 0) throw new CryptoException("Enter a password.");
    }

    private static void deleteIncompleteOutput(Path output) {
        try { Files.deleteIfExists(output); } catch (IOException ignored) { }
    }
}
