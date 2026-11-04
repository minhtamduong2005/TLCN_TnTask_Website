package com.tntask.modules.admin.dto;

import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO đại diện siêu dữ liệu Project phục vụ kiểm toán phân quyền (Read-only Audit View - SRS Mục 3.12).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminProjectAuditDto {

    private UUID projectId;
    private String projectName;
    private UUID workspaceId;
    private String workspaceName;
    private ProjectRole role;
    private ProjectMemberStatus status;
    private Instant joinedAt;
}
