package com.tntask.modules.auth.service;

import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

/**
 * Dịch vụ tải lên và quản lý tệp trên đám mây Cloudinary.
 */
public interface CloudinaryService {

    /**
     * Tải ảnh đại diện lên Cloudinary (thư mục tntask/avatars).
     *
     * @param file   tệp ảnh đại diện
     * @param userId ID người dùng
     * @return URL HTTPS an toàn của ảnh trên Cloudinary
     */
    String uploadAvatar(MultipartFile file, UUID userId);

    /**
     * Tải tệp lên Cloudinary vào thư mục chỉ định.
     * Hỗ trợ đa dạng loại tệp (ảnh, tài liệu PDF, DOC, ZIP...).
     *
     * @param file   tệp cần tải lên
     * @param folder thư mục lưu trữ trên Cloudinary (vd: tntask/chat/{projectId})
     * @return URL HTTPS an toàn của tệp trên Cloudinary (hoặc URL local nếu chưa cấu hình Cloudinary)
     */
    String uploadFile(MultipartFile file, String folder);

    /**
     * Xóa ảnh khỏi Cloudinary (hoặc ổ đĩa cục bộ nếu là file local).
     *
     * @param imageUrl đường dẫn ảnh cần xóa
     */
    void deleteImage(String imageUrl);

    /**
     * Tải nội dung tệp (byte[]) từ Cloudinary hoặc ổ đĩa cục bộ.
     * Cho phép máy chủ proxy streaming tệp an toàn tới người dùng.
     *
     * @param fileUrl đường dẫn tệp
     * @return mảng byte của tệp
     */
    byte[] downloadFile(String fileUrl);

    /**
     * URL tệp có đáng tin không: tệp cục bộ nằm trong uploadDir (/uploads/... hoặc /api/v1/uploads/...)
     * hoặc URL https://res.cloudinary.com/{cloudName}/... của chính hệ thống.
     */
    boolean isTrustedFileUrl(String fileUrl);

    /**
     * Kiểm tra xem các biến môi trường Cloudinary đã được cấu hình chưa.
     */
    boolean isConfigured();
}
