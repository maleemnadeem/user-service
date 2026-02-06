package com.access.user_service.exception;

public class UserAlreadyExistsException extends RuntimeException{

    public UserAlreadyExistsException() {
        super("User already exists with given email or mobile number");
    }
}
