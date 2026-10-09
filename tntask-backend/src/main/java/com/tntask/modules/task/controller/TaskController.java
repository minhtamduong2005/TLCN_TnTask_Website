package com.tntask.modules.task.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.task.dto.AssignTaskRequest;
import com.tntask.modules.task.dto.CreateSubtaskRequest;
import com.tntask.modules.task.dto.CreateTaskRequest;
import com.tntask.modules.task.dto.SubtaskResponse;
import com.tntask.modules.task.dto.TaskDetailResponse;
import com.tntask.modules.task.dto.TaskResponse;
import com.tntask.modules.task.dto.UpdateSubtaskRequest;
import com.tntask.modules.task.dto.UpdateTaskRequest;
import com.tntask.modules.task.dto.UpdateTaskStatusRequest;
import com.tntask.modules.task.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Tag(name = "Task", description = "Các API phân hệ quản lý Công việc và Công việc con (SRS Mục 3.5, FR-TASK-01 -> FR-TASK-11, FR-SUBTASK-01 -> FR-SUBTASK-05)")
public class TaskController {

    private final TaskService taskService;

    // =========================================================================
    // TASK CRUD & LIFECYCLE
    // =========================================================================

    @PostMapping("/projects/{projectId}/tasks")
    @Operation(summary = "Tạo Task mới trong Project (FR-TASK-01)", description = "Project Member có thể tạo Task, gán Sprint hoặc để ở Backlog")
    public ResponseEntity<BaseResponse<TaskDetailResponse>> createTask(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody CreateTaskRequest request
    ) {
        TaskDetailResponse response = taskService.createTask(projectId, currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Tạo công việc thành công", response));
    }

    @GetMapping("/projects/{projectId}/tasks")
    @Operation(summary = "Xem danh sách Task của Project (FR-TASK-02)", description = "Hỗ trợ lọc theo Sprint, Backlog, Status, Priority, Assignee và từ khóa tìm kiếm")
    public ResponseEntity<BaseResponse<List<TaskResponse>>> getProjectTasks(
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID sprintId,
            @RequestParam(required = false) Boolean isBacklog,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) UUID assigneeId,
            @RequestParam(required = false) String search,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<TaskResponse> response = taskService.getProjectTasks(
                projectId,
                currentUser.getId(),
                sprintId,
                isBacklog,
                status,
                priority,
                assigneeId,
                search
        );
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách công việc thành công", response));
    }

    @GetMapping("/tasks/{taskId}")
    @Operation(summary = "Xem chi tiết Task (FR-TASK-03)", description = "Bao gồm mô tả, người thực hiện, việc con (subtasks) và các ràng buộc phụ thuộc (dependencies)")
    public ResponseEntity<BaseResponse<TaskDetailResponse>> getTaskDetail(
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        TaskDetailResponse response = taskService.getTaskDetail(taskId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy chi tiết công việc thành công", response));
    }

    @PutMapping("/tasks/{taskId}")
    @Operation(summary = "Cập nhật thông tin Task (FR-TASK-04)", description = "Chỉ PM hoặc Assignee được sửa. Member không được tự đổi Priority.")
    public ResponseEntity<BaseResponse<TaskDetailResponse>> updateTask(
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody UpdateTaskRequest request
    ) {
        TaskDetailResponse response = taskService.updateTask(taskId, currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật công việc thành công", response));
    }

    @PatchMapping("/tasks/{taskId}/status")
    @Operation(summary = "Cập nhật trạng thái Task (FR-TASK-08)", description = "Chuyển trạng thái TODO, IN_PROGRESS, REVIEW, DONE, BLOCKED (có cảnh báo phụ thuộc)")
    public ResponseEntity<BaseResponse<TaskDetailResponse>> updateTaskStatus(
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody UpdateTaskStatusRequest request
    ) {
        TaskDetailResponse response = taskService.updateTaskStatus(taskId, currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật trạng thái công việc thành công", response));
    }

    @PutMapping("/tasks/{taskId}/assignees")
    @Operation(summary = "Gán / Cập nhật người thực hiện (FR-TASK-05, BR-TASK-02)", description = "Chỉ Project Manager mới có quyền phân công người thực hiện")
    public ResponseEntity<BaseResponse<TaskDetailResponse>> updateTaskAssignees(
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody AssignTaskRequest request
    ) {
        TaskDetailResponse response = taskService.updateTaskAssignees(taskId, currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật người thực hiện thành công", response));
    }

    @DeleteMapping("/tasks/{taskId}")
    @Operation(summary = "Xóa mềm Task (FR-TASK-10)", description = "Chỉ Project Manager mới có quyền xóa công việc")
    public ResponseEntity<BaseResponse<Void>> deleteTask(
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        taskService.deleteTask(taskId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Xóa công việc thành công", null));
    }

    // =========================================================================
    // TASK DEPENDENCY (FR-TASK-09)
    // =========================================================================

    @PostMapping("/tasks/{taskId}/dependencies/{dependsOnTaskId}")
    @Operation(summary = "Thiết lập phụ thuộc giữa 2 Task (FR-TASK-09, BR-TASK-02)", description = "Task hiện tại phụ thuộc vào dependsOnTaskId (phải hoàn thành trước)")
    public ResponseEntity<BaseResponse<Void>> addDependency(
            @PathVariable UUID taskId,
            @PathVariable UUID dependsOnTaskId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        taskService.addDependency(taskId, dependsOnTaskId, currentUser.getId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Thiết lập phụ thuộc công việc thành công", null));
    }

    @DeleteMapping("/tasks/{taskId}/dependencies/{dependsOnTaskId}")
    @Operation(summary = "Xóa phụ thuộc giữa 2 Task", description = "Chỉ Project Manager mới có quyền xóa phụ thuộc")
    public ResponseEntity<BaseResponse<Void>> removeDependency(
            @PathVariable UUID taskId,
            @PathVariable UUID dependsOnTaskId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        taskService.removeDependency(taskId, dependsOnTaskId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Xóa phụ thuộc công việc thành công", null));
    }

    // =========================================================================
    // SUBTASK MANAGEMENT (FR-SUBTASK-01 -> FR-SUBTASK-05)
    // =========================================================================

    @PostMapping("/tasks/{taskId}/subtasks")
    @Operation(summary = "Tạo việc con Subtask (FR-SUBTASK-01)", description = "Chỉ cho phép phân cấp 2 tầng: Task cha -> Subtask con (BR-TASK-05)")
    public ResponseEntity<BaseResponse<SubtaskResponse>> createSubtask(
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody CreateSubtaskRequest request
    ) {
        SubtaskResponse response = taskService.createSubtask(taskId, currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Tạo việc con thành công", response));
    }

    @GetMapping("/tasks/{taskId}/subtasks")
    @Operation(summary = "Xem danh sách Subtask theo Task (FR-SUBTASK-02)", description = "Xem tiến độ các việc con của một Task")
    public ResponseEntity<BaseResponse<List<SubtaskResponse>>> getSubtasks(
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<SubtaskResponse> response = taskService.getSubtasks(taskId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách việc con thành công", response));
    }

    @PutMapping("/subtasks/{subtaskId}")
    @Operation(summary = "Cập nhật Subtask (FR-SUBTASK-03, FR-SUBTASK-05)", description = "Cập nhật tiêu đề, người nhận việc, deadline hoặc trạng thái TODO/DONE")
    public ResponseEntity<BaseResponse<SubtaskResponse>> updateSubtask(
            @PathVariable UUID subtaskId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody UpdateSubtaskRequest request
    ) {
        SubtaskResponse response = taskService.updateSubtask(subtaskId, currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật việc con thành công", response));
    }

    @DeleteMapping("/subtasks/{subtaskId}")
    @Operation(summary = "Xóa Subtask (FR-SUBTASK-04)", description = "Xóa việc con khỏi Task cha")
    public ResponseEntity<BaseResponse<Void>> deleteSubtask(
            @PathVariable UUID subtaskId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        taskService.deleteSubtask(subtaskId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Xóa việc con thành công", null));
    }
}
