package com.tntask.modules.project.entity;

/**
 * Trạng thái của một Project theo SRS Mục 3.3.3.
 */
public enum ProjectStatus {
    ACTIVE,    // Đang hoạt động: cho phép đầy đủ thao tác
    ARCHIVED   // Đã lưu trữ: hạn chế tạo mới, cho phép xem lịch sử (BR-PRJ-04)
}
