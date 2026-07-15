# Encryption Decryption Tool Using Java GUI

A desktop file encryption utility built with Java Swing and the Java Cryptography Architecture (JCA). It is intended as a portfolio-ready cybersecurity project: the UI is approachable, while the cryptography uses current authenticated-encryption practices.

## Security design

- **AES-256-GCM** encrypts file contents and verifies their integrity.
- **PBKDF2-HMAC-SHA-256** derives a new encryption key from the user password and a fresh 16-byte salt per file.
- A fresh 12-byte GCM IV is used for every encryption operation.
- The encrypted file begins with a small versioned binary header: magic value, format version, salt, and IV. The header is authenticated as GCM additional authenticated data (AAD), so it cannot be silently modified.
- Passwords are held as `char[]` and cleared after each operation. The application does not store passwords or keys.

This does not make a weak password strong. Use a unique, long passphrase and keep a backup of both the original file and password.

## Requirements

- JDK 17 or later
- Maven 3.9 or later

## Run

```bash
mvn clean package
java -jar target/encryption-decryption-tool-1.0.0.jar
```

Or run `com.encryptiontool.App` directly from an IDE.

## Using the tool

1. Choose **Encrypt** or **Decrypt**.
2. Select an input file and choose an output location.
3. Enter the password. Encryption requires confirmation.
4. Run the operation and wait for the success message.

Encrypted files conventionally use the `.enc` extension. The application never overwrites an existing output file.

## Project structure

```
src/main/java/com/encryptiontool/
  App.java                    Application entry point
  crypto/FileCryptoService.java Encryption format and cryptographic operations
  crypto/CryptoException.java  Domain exception for user-safe errors
  ui/EncryptionToolFrame.java  Swing user interface
src/test/java/...              Cryptography regression tests
```

## GitHub checklist

```bash
git init
git add .
git commit -m "Build Java GUI encryption tool"
git branch -M main
git remote add origin https://github.com/YOUR-USERNAME/encryption-decryption-tool.git
git push -u origin main
```

Do not commit real encrypted documents, private keys, or passwords.
