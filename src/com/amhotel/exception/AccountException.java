package com.amhotel.exception;

/** A signup or sign-in detail the user can correct. */
public final class AccountException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public AccountException(String message) {
        super(message);
    }

    public AccountException(String message, Throwable cause) {
        super(message, cause);
    }
}
// Note: For those unaware, this custom exeception and 
// the persistence exception are important for logging (and thus, debugging) purposes.
