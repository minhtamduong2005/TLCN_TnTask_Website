package com.tntask.modules.task.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskDependencyResponse {

    private UUID taskId;
    private UUID dependsOnTaskId;
    private String dependsOnTaskTitle;
    private String dependsOnTaskStatus;
}
