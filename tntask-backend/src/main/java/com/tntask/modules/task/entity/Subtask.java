package com.tntask.modules.task.entity;

import com.tntask.common.base.BaseEntity;
import com.tntask.modules.auth.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Thực thể Subtask — công việc con thuộc Task cha (SRS Mục 3.5.3).
 * Ràng buộc: chỉ tồn tại 2 cấp (Task -> Subtask, không có Subtask con - BR-TASK-05).
 */
@Entity
@Table(name = "subtask")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Subtask extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "deadline")
    private LocalDate deadline;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "TODO"; // TODO, DONE
}
