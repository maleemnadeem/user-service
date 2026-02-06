package com.access.user_service.exception;

public class InvalidOneTimePasswordException extends RuntimeException {

    public InvalidOneTimePasswordException(String message) {
        super(message);
    }
}
