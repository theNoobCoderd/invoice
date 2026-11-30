package org.example.common;

public final class ErrorApi {
    private ErrorApi() {}
    public record Error(String code, String message) {}
}
