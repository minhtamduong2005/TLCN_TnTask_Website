package com.tntask.modules.project.repository;

/**
 * #62: trạng thái ghi của Project và Workspace chứa nó, đọc thẳng từ DB kèm khóa hàng
 * (không qua entity trong persistence context, vì query không làm mới entity đã nạp).
 */
public interface ProjectWriteState {

    String getStatus();

    Boolean getProjectSuspended();

    String getProjectSuspensionReason();

    Boolean getWorkspaceSuspended();

    String getWorkspaceSuspensionReason();
}
