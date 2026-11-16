package com.tntask.modules.admin.entity;

/** #46: các thao tác của Quản trị viên hệ thống được ghi vào admin_audit_log. */
public enum AdminAuditAction {
    USER_LOCKED,
    USER_UNLOCKED,
    USER_ROLE_CHANGED,
    USER_DELETED,
    WORKSPACE_SUSPENDED,
    WORKSPACE_UNSUSPENDED,
    PROJECT_SUSPENDED,
    PROJECT_UNSUSPENDED
}
