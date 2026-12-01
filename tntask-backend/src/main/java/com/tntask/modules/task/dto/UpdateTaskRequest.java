package com.tntask.modules.task.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.openapitools.jackson.nullable.JsonNullable;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTaskRequest {

    @Size(max = 255, message = "Tiêu đề tối đa 255 ký tự")
    private String title;

    // #18: các trường xóa được dùng JsonNullable — bỏ trống = giữ nguyên, null tường minh = xóa
    @Builder.Default
    private JsonNullable<@Size(max = 10000, message = "Mô tả tối đa 10000 ký tự") String> description = JsonNullable.undefined();

    private String priority;

    @Builder.Default
    private JsonNullable<LocalDate> deadline = JsonNullable.undefined();

    @Builder.Default
    private JsonNullable<@Size(max = 100, message = "Nhãn tối đa 100 ký tự") String> label = JsonNullable.undefined();

    /** null tường minh = đưa về Backlog. */
    @Builder.Default
    private JsonNullable<UUID> sprintId = JsonNullable.undefined();
}
