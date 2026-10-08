package com.tntask.modules.project.entity;

/**
 * Vai trò của thành viên trong phạm vi một Project theo SRS Mục 3.3.4.
 * Độc lập với vai trò tại Workspace (BR-PRJ-01, BR-ACL-01).
 */
public enum ProjectRole {
    PROJECT_MANAGER, // Trưởng dự án: toàn quyền quản lý Project, Sprint, Task, Thành viên
    PROJECT_MEMBER   // Thành viên dự án: tham gia thực hiện công việc
}
