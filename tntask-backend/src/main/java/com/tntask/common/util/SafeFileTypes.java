package com.tntask.common.util;

import org.springframework.http.MediaType;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Danh sách trắng loại tệp tải lên (#114, #133).
 * Đuôi và Content-Type luôn do server quyết định theo danh sách này, không tin tên tệp hay fileType do client gửi,
 * để tệp HTML/SVG có script không chạy được trong origin của ứng dụng.
 */
public final class SafeFileTypes {

    /** Đuôi tệp có thể xem trực tiếp trong trình duyệt mà không chạy script. */
    private static final Map<String, MediaType> INLINE_TYPES = Map.of(
            "png", MediaType.IMAGE_PNG,
            "jpg", MediaType.IMAGE_JPEG,
            "jpeg", MediaType.IMAGE_JPEG,
            "gif", MediaType.IMAGE_GIF,
            "webp", MediaType.parseMediaType("image/webp"),
            "pdf", MediaType.APPLICATION_PDF,
            "txt", MediaType.TEXT_PLAIN
    );

    /** Đuôi tệp được giữ nguyên khi lưu cục bộ (chỉ tải về, hoặc xem inline nếu thuộc INLINE_TYPES). */
    private static final Set<String> STORABLE_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "webp", "pdf", "txt", "csv", "md",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp",
            "zip", "rar", "7z", "mp3", "wav", "m4a", "mp4", "webm"
    );

    private SafeFileTypes() {
    }

    /** Đuôi viết thường (không có dấu chấm) của tên tệp, "" nếu không có. */
    public static String extensionOf(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** Đuôi dùng khi lưu: giữ nếu nằm trong danh sách trắng, ngược lại "bin" (không bao giờ là html, svg, js...). */
    public static String storedExtension(String originalFilename) {
        String ext = extensionOf(originalFilename);
        return STORABLE_EXTENSIONS.contains(ext) ? ext : "bin";
    }

    /** Content-Type cho phép xem inline theo đuôi tệp; rỗng nghĩa là phải tải về (attachment). */
    public static Optional<MediaType> inlineMediaType(String fileName) {
        return Optional.ofNullable(INLINE_TYPES.get(extensionOf(fileName)));
    }
}
