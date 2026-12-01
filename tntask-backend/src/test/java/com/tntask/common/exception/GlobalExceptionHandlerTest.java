package com.tntask.common.exception;

import com.tntask.common.base.BaseResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("#100: Lỗi 500 không trả thông điệp của exception cho client")
    void handleGeneralException_DoesNotLeakMessage() {
        ResponseEntity<BaseResponse<Object>> res = handler.handleGeneralException(
                new RuntimeException("could not execute statement; constraint [uq_workspace_member]"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, res.getStatusCode());
        assertFalse(res.getBody().isSuccess());
        assertFalse(res.getBody().getMessage().contains("uq_workspace_member"));
    }

    @Test
    @DisplayName("#100: Yêu cầu sai định dạng trả 400, phương thức sai trả 405")
    void handleBadRequest_Returns400() {
        assertEquals(HttpStatus.BAD_REQUEST,
                handler.handleBadRequest(new IllegalArgumentException("UUID sai")).getStatusCode());
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED,
                handler.handleMethodNotSupported(new HttpRequestMethodNotSupportedException("PATCH")).getStatusCode());
    }
}
