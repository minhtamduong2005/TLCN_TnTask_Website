package com.tntask.modules.meeting.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MeetingAudioStorageTest {

    @TempDir Path tempDir;

    private MeetingAudioStorage storage;

    @BeforeEach
    void setUp() {
        MeetingAudioProperties props = new MeetingAudioProperties();
        props.setDir(tempDir.toString());
        storage = new MeetingAudioStorage(props);
    }

    @Test
    @DisplayName("Lưu, đọc, xoá file và cả thư mục của cuộc họp")
    void saveReadDelete() {
        UUID meetingId = UUID.randomUUID();
        String a = storage.save(meetingId, "webm", new ByteArrayInputStream(new byte[]{1, 2, 3}));
        String b = storage.save(meetingId, "webm", new ByteArrayInputStream(new byte[]{4}));

        assertNotEquals(a, b);
        assertTrue(a.startsWith(meetingId + "/"));
        assertArrayEquals(new byte[]{1, 2, 3}, storage.read(a));

        storage.delete(a);
        assertFalse(Files.exists(tempDir.resolve(a)));
        assertTrue(Files.exists(tempDir.resolve(b)));

        storage.deleteMeetingDir(meetingId);
        assertFalse(Files.exists(tempDir.resolve(meetingId.toString())));
        storage.deleteMeetingDir(meetingId); // không còn thư mục: không lỗi
    }

    @Test
    @DisplayName("Đường dẫn thoát khỏi thư mục gốc bị chặn")
    void rejectsPathTraversal() {
        assertThrows(IllegalArgumentException.class, () -> storage.read("../outside.webm"));
        assertThrows(IllegalArgumentException.class, () -> storage.delete("../../etc/passwd"));
    }

    @Test
    @DisplayName("Liệt kê thư mục cuộc họp, bỏ qua file lẻ và thư mục tên không phải UUID")
    void listMeetingDirs() throws Exception {
        UUID meetingId = UUID.randomUUID();
        storage.save(meetingId, "webm", new ByteArrayInputStream(new byte[]{1}));
        Files.createDirectory(tempDir.resolve("khong-phai-uuid"));
        Files.writeString(tempDir.resolve("README.txt"), "x");

        var dirs = storage.listMeetingDirs();

        assertEquals(1, dirs.size());
        assertEquals(meetingId, dirs.get(0).meetingId());
        assertNotNull(dirs.get(0).lastModified());
    }
}
