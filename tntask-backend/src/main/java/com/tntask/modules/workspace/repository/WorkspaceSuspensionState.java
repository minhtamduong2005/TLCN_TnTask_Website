package com.tntask.modules.workspace.repository;

/** #60: trạng thái tạm khóa của Workspace, đọc thẳng từ DB kèm khóa hàng. */
public interface WorkspaceSuspensionState {

    Boolean getSuspended();

    String getSuspensionReason();
}
