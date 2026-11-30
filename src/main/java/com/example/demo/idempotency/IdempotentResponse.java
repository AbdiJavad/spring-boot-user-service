package com.example.demo.idempotency;

import java.io.Serializable;

public record IdempotentResponse(
        int statusCode,
        String body,
        String contentType
) implements Serializable {}
