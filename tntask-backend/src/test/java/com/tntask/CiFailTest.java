package com.tntask;

import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;

// TẠM THỜI: test đỏ cố ý để kiểm chứng CI báo lỗi (C1.6). Xoá sau khi thử.
class CiFailTest {
    @Test
    void ciPhaiBaoDo() {
        fail("Lỗi cố ý để thử CI");
    }
}
