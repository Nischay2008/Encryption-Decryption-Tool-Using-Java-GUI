package com.encryptiontool.crypto;

/** Represents an error that can be safely shown to an application user. */
public class CryptoException extends Exception {
    public CryptoException(String message) {
        super(message);
    }

    public CryptoException(String message, Throwable cause) {
        super(message, cause);
    }
}
