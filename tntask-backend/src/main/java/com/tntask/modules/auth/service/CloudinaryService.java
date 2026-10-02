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
     * Xóa ảnh khỏi Cloudinary (hoặc ổ đĩa cục bộ nếu là file local).
     *
     * @param imageUrl đường dẫn ảnh cần xóa
     */
    void deleteImage(String imageUrl);

    /**
     * Kiểm tra xem các biến môi trường Cloudinary đã được cấu hình chưa.
     */
    boolean isConfigured();
}
