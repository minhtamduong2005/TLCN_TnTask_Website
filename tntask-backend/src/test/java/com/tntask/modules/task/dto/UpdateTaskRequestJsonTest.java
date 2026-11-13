package com.tntask.modules.task.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;
import org.openapitools.jackson.nullable.JsonNullableModule;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #18: PUT /tasks/{id} phải phân biệt trường bỏ trống (giữ nguyên) và null tường minh (xóa).
 */
class UpdateTaskRequestJsonTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JsonNullableModule())
            .registerModule(new JavaTimeModule());

    @Test
    void missingFields_AreUndefined() throws Exception {
        UpdateTaskRequest req = mapper.readValue("{}", UpdateTaskRequest.class);

        assertFalse(req.getSprintId().isPresent());
        assertFalse(req.getDeadline().isPresent());
        assertFalse(req.getLabel().isPresent());
        assertFalse(req.getDescription().isPresent());
    }

    @Test
    void explicitNull_IsPresentNull() throws Exception {
        UpdateTaskRequest req = mapper.readValue("{\"sprintId\":null,\"deadline\":null}", UpdateTaskRequest.class);

        assertTrue(req.getSprintId().isPresent());
        assertNull(req.getSprintId().get());
        assertTrue(req.getDeadline().isPresent());
        assertNull(req.getDeadline().get());
    }

    @Test
    void labelTooLong_ViolatesSize() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        UpdateTaskRequest req = UpdateTaskRequest.builder().label(JsonNullable.of("x".repeat(101))).build();

        Set<ConstraintViolation<UpdateTaskRequest>> violations = validator.validate(req);

        assertEquals(1, violations.size());
    }
}
