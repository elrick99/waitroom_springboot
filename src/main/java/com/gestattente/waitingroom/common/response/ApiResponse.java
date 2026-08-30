package com.gestattente.waitingroom.common.response;

public record ApiResponse<T>(boolean success, String message, T data) {

    public static <T> ApiResponse<T> of(T data) {
        return new ApiResponse<>(true, null, data);
    }

    public static <T> ApiResponse<T> of(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }
}
