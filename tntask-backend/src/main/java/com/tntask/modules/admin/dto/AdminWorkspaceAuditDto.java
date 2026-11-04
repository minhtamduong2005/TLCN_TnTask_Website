package com.tntask.modules.admin.dto;

import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO đại diện siêu dữ liệu Workspace phục vụ kiểm toán phân quyền (Read-only Audit View - SRS Mục 3.12).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminWorkspaceAuditDto {

    private UUID workspaceId;
    private String workspaceName;
    private String workspaceAvatarUrl;
    private WorkspaceRole role;
    private MemberStatus status;
    private Instant joinedAt;
}
