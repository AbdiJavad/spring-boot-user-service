package com.example.demo.audit;

public enum SecurityEventType {
    LOGIN_SUCCESS,
    LOGIN_FAILURE,
    USER_REGISTERED,
    USER_REGISTRATION_FAILED,
    TOKEN_REFRESHED,
    TOKEN_REUSE_DETECTED,
    USER_LOGOUT,
    USER_DELETED,
    ACCESS_DENIED
}
