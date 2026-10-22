package com.tntask.modules.auth.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.tntask.common.exception.AppException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CloudinaryServiceImpl implements CloudinaryService {

    private final Cloudinary cloudinary;

    @Value("${cloudinary.cloud-name:}")
    private String cloudName;

    @Value("${cloudinary.api-key:}")
    private String apiKey;

    @Value("${cloudinary.api-secret:}")
    private String apiSecret;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Override
    public boolean isConfigured() {
        return cloudName != null && !cloudName.isBlank()
                && apiKey != null && !apiKey.isBlank()
                && apiSecret != null && !apiSecret.isBlank();
    }

    @Override
    public String uploadAvatar(MultipartFile file, UUID userId) {
        if (file == null || file.isEmpty()) {
            throw new AppException("Vui lòng chọn tệp ảnh để tải lên");
        }

        if (file.getSize() > 5 * 1024 * 1024) {
            throw new AppException("Kích thước tệp ảnh không được vượt quá 5MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new AppException("Tệp tải lên phải là hình ảnh hợp lệ (JPEG, PNG, WEBP, GIF)");
        }

        // 1. Nếu đã cấu hình tài khoản Cloudinary -> Upload lên Cloudinary
        if (isConfigured()) {
            try {
                String publicId = "avatar_" + userId + "_" + System.currentTimeMillis();
                Map<?, ?> uploadResult = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                        "folder", "tntask/avatars",
                        "public_id", publicId,
                        "resource_type", "image",
                        "overwrite", true
                ));

                String secureUrl = (String) uploadResult.get("secure_url");
                log.info("[Cloudinary] Tải ảnh đại diện thành công lên Cloudinary cho userId={}: URL={}", userId, secureUrl);
                return secureUrl;
            } catch (IOException e) {
                log.error("[Cloudinary] Lỗi khi upload ảnh lên Cloudinary: {}", e.getMessage());
                throw new AppException("Không thể tải ảnh lên dịch vụ Cloudinary, vui lòng thử lại sau.");
            }
        }

        // 2. Dự phòng: Nếu chưa điền Cloudinary trong .env -> Lưu tạm thời vào thư mục uploads/ cục bộ
        log.warn("[Cloudinary] Chưa cấu hình CLOUDINARY_CLOUD_NAME / API_KEY / API_SECRET trong .env. Tạm thời lưu vào local storage.");
        return uploadLocally(file, userId);
    }

    @Override
    public String uploadFile(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new AppException("Vui lòng chọn tệp để tải lên");
        }

        if (file.getSize() > 25 * 1024 * 1024) {
            throw new AppException("Kích thước tệp không được vượt quá 25MB");
        }

        if (isConfigured()) {
            try {
                String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file";
                String baseName = originalFilename.contains(".")
                        ? originalFilename.substring(0, originalFilename.lastIndexOf('.'))
                        : originalFilename;
                baseName = baseName.replaceAll("[^a-zA-Z0-9_-]", "_");
                String publicId = baseName + "_" + System.currentTimeMillis();

                Map<?, ?> uploadResult = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                        "folder", folder,
                        "public_id", publicId,
                        "resource_type", "auto",
                        "overwrite", true
                ));

                String secureUrl = (String) uploadResult.get("secure_url");
                log.info("[Cloudinary] Tải tệp thành công lên Cloudinary: folder={}, URL={}", folder, secureUrl);
                return secureUrl;
            } catch (IOException e) {
                log.error("[Cloudinary] Lỗi khi upload tệp lên Cloudinary: {}", e.getMessage());
                return uploadLocallyToFolder(file, folder);
            }
        }

        log.warn("[Cloudinary] Chưa cấu hình Cloudinary. Lưu tệp cục bộ vào: {}", folder);
        return uploadLocallyToFolder(file, folder);
    }

    private String uploadLocallyToFolder(MultipartFile file, String folder) {
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "attachment";
        String extension = "";
        int extIndex = originalFilename.lastIndexOf('.');
        if (extIndex > 0) {
            extension = originalFilename.substring(extIndex);
        }

        String storedFilename = UUID.randomUUID() + extension;
        Path targetDir = Paths.get(uploadDir, folder).toAbsolutePath().normalize();

        try {
            Files.createDirectories(targetDir);
            Path targetPath = targetDir.resolve(storedFilename);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            return "/" + uploadDir + "/" + folder + "/" + storedFilename;
        } catch (IOException e) {
            log.error("Lỗi khi lưu tệp vào local storage: {}", e.getMessage(), e);
            throw new AppException("Lỗi khi lưu trữ tệp tin trên máy chủ");
        }
    }

    @Override
    public void deleteImage(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) return;

        // Xóa trên Cloudinary nếu là URL từ Cloudinary
        if (imageUrl.contains("cloudinary.com") && isConfigured()) {
            try {
                String publicId = extractPublicId(imageUrl);
                if (publicId != null) {
                    cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
                    log.info("[Cloudinary] Đã xóa ảnh trên Cloudinary: publicId={}", publicId);
                }
            } catch (Exception e) {
                log.warn("[Cloudinary] Không thể xóa ảnh trên Cloudinary: {}", e.getMessage());
            }
            return;
        }

        // Xóa trên local nếu là file local
        if (imageUrl.startsWith("/api/v1/uploads/avatars/")) {
            String filename = imageUrl.substring("/api/v1/uploads/avatars/".length());
            try {
                Path avatarDir = Paths.get(uploadDir, "avatars").toAbsolutePath().normalize();
                Path localFile = avatarDir.resolve(filename).normalize();
                if (Files.exists(localFile) && localFile.startsWith(avatarDir)) {
                    Files.deleteIfExists(localFile);
                    log.info("Đã xóa file avatar cục bộ: {}", filename);
                }
            } catch (IOException e) {
                log.warn("Không thể xóa file avatar cục bộ {}: {}", filename, e.getMessage());
            }
        }
    }

    private String uploadLocally(MultipartFile file, UUID userId) {
        String originalFilename = file.getOriginalFilename();
        String extension = "jpg";
        if (originalFilename != null && originalFilename.contains(".")) {
            String ext = originalFilename.substring(originalFilename.lastIndexOf(".") + 1).toLowerCase();
            if (List.of("jpg", "jpeg", "png", "webp", "gif").contains(ext)) {
                extension = ext;
            }
        }

        try {
            Path avatarDir = Paths.get(uploadDir, "avatars").toAbsolutePath().normalize();
            if (!Files.exists(avatarDir)) {
                Files.createDirectories(avatarDir);
            }

            String newFilename = "avatar_" + userId + "_" + System.currentTimeMillis() + "." + extension;
            Path targetLocation = avatarDir.resolve(newFilename);
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);

            return "/api/v1/uploads/avatars/" + newFilename;
        } catch (IOException e) {
            log.error("Lỗi khi lưu ảnh vào local: ", e);
            throw new AppException("Không thể lưu ảnh đại diện.");
        }
    }

    private String extractPublicId(String imageUrl) {
        // Match bất kỳ folder nào bắt đầu bằng "tntask/"
        // Ví dụ:
        //   https://res.cloudinary.com/demo/image/upload/v123/tntask/avatars/avatar_xyz.jpg
        //   https://res.cloudinary.com/demo/raw/upload/v123/tntask/chat/projectId/file_123.pdf
        int folderIndex = imageUrl.indexOf("tntask/");
        if (folderIndex == -1) return null;

        String sub = imageUrl.substring(folderIndex);
        // Xóa bỏ phần extension (ánh xạ đến public_id không chứa extension)
        int dotIndex = sub.lastIndexOf('.');
        if (dotIndex != -1) {
            return sub.substring(0, dotIndex);
        }
        return sub;
    }
}
