package com.tntask.modules.project.entity;

import com.tntask.modules.workspace.entity.Workspace;
import org.hibernate.annotations.DynamicUpdate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Review Phiên 9c: kiểm tra ghi khóa hàng đọc trạng thái mới, nhưng entity nạp trước đó vẫn cũ.
 * Không có @DynamicUpdate thì Hibernate ghi lại mọi cột khi flush, nên một thao tác (vd. admin tạm khóa)
 * chờ khóa xong vẫn ghi đè cột mà giao dịch kia vừa đổi (vd. deleted_at → project "sống lại").
 */
class DynamicUpdateTest {

    @Test
    void project_UsesDynamicUpdate() {
        assertTrue(Project.class.isAnnotationPresent(DynamicUpdate.class));
    }

    @Test
    void workspace_UsesDynamicUpdate() {
        assertTrue(Workspace.class.isAnnotationPresent(DynamicUpdate.class));
    }
}
