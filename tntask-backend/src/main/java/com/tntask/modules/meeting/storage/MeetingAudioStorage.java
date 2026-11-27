package com.tntask.modules.meeting.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Ghi / đọc / xoá file ghi âm cuộc họp trên đĩa: {app.meeting-audio.dir}/{meetingId}/{uuid}.{ext}.
 * Tên file luôn do server sinh (không dùng tên client gửi). Thư mục này không được map ra URL nào.
 */
@Slf4j
@Component
public class MeetingAudioStorage {

    private final Path baseDir;

    public MeetingAudioStorage(MeetingAudioProperties properties) {
        this.baseDir = Path.of(properties.getDir()).toAbsolutePath().normalize();
    }

    /**
     * Lưu nội dung vào một file mới của cuộc họp.
     * @return đường dẫn tương đối (lưu vào meeting_audio.file_path)
     */
    public String save(UUID meetingId, String extension, InputStream content) {
        Path dir = meetingDir(meetingId);
        Path target = dir.resolve(UUID.randomUUID() + "." + extension);
        try {
            Files.createDirectories(dir);
            Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            deleteQuietly(target);
            throw new UncheckedIOException("Không lưu được file ghi âm", e);
        }
        return baseDir.relativize(target).toString().replace('\\', '/');
    }

    public byte[] read(String relativePath) {
        try {
            return Files.readAllBytes(resolve(relativePath));
        } catch (IOException e) {
            throw new UncheckedIOException("Không đọc được file ghi âm " + relativePath, e);
        }
    }

    /** Xoá một file (bỏ qua nếu không còn). */
    public void delete(String relativePath) {
        deleteQuietly(resolve(relativePath));
    }

    /** Xoá toàn bộ thư mục ghi âm của một cuộc họp (bỏ qua nếu không có). */
    public void deleteMeetingDir(UUID meetingId) {
        Path dir = meetingDir(meetingId);
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(MeetingAudioStorage::deleteQuietly);
        } catch (IOException e) {
            log.warn("Không xoá được thư mục ghi âm {}: {}", dir, e.getMessage());
        }
    }

    /** Thư mục con (tên là id cuộc họp) kèm thời điểm sửa cuối; thư mục tên lạ bị bỏ qua. */
    public record MeetingDir(UUID meetingId, Instant lastModified) {
    }

    /** Liệt kê thư mục ghi âm của các cuộc họp (watchdog dùng để dọn thư mục mồ côi). */
    public List<MeetingDir> listMeetingDirs() {
        List<MeetingDir> result = new ArrayList<>();
        if (!Files.isDirectory(baseDir)) {
            return result;
        }
        try (Stream<Path> children = Files.list(baseDir)) {
            for (Path child : (Iterable<Path>) children::iterator) {
                if (!Files.isDirectory(child)) {
                    continue;
                }
                UUID id;
                try {
                    id = UUID.fromString(child.getFileName().toString());
                } catch (IllegalArgumentException e) {
                    continue;
                }
                try {
                    result.add(new MeetingDir(id, Files.getLastModifiedTime(child).toInstant()));
                } catch (IOException e) {
                    log.warn("Không đọc được thời gian của {}: {}", child, e.getMessage());
                }
            }
        } catch (IOException e) {
            log.warn("Không liệt kê được thư mục ghi âm {}: {}", baseDir, e.getMessage());
        }
        return result;
    }

    private Path meetingDir(UUID meetingId) {
        return baseDir.resolve(meetingId.toString());
    }

    /** Chặn đường dẫn thoát ra ngoài thư mục gốc (file_path chỉ do server sinh, đây là lớp bảo vệ thêm). */
    private Path resolve(String relativePath) {
        Path p = baseDir.resolve(relativePath).normalize();
        if (!p.startsWith(baseDir)) {
            throw new IllegalArgumentException("Đường dẫn file ghi âm không hợp lệ: " + relativePath);
        }
        return p;
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            log.warn("Không xoá được {}: {}", p, e.getMessage());
        }
    }
}
