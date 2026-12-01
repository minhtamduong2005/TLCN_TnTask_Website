package com.tntask.modules.auth.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.tntask.common.exception.AppException;
import com.tntask.common.util.SafeFileTypes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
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
        // #133: đuôi chỉ lấy từ danh sách trắng; tệp .html/.svg có script thành .bin, không chạy được khi phục vụ tĩnh
        String extension = "." + SafeFileTypes.storedExtension(originalFilename);
        String storedFilename = UUID.randomUUID() + extension;
        Path targetDir = Paths.get(uploadDir, folder).toAbsolutePath().normalize();

        try {
            Files.createDirectories(targetDir);
            Path targetPath = targetDir.resolve(storedFilename);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            return "/api/v1/" + uploadDir + "/" + folder + "/" + storedFilename;
        } catch (IOException e) {
            log.error("Lỗi khi lưu tệp vào local storage: {}", e.getMessage(), e);
            throw new AppException("Lỗi khi lưu trữ tệp tin trên máy chủ");
        }
    }

    @Override
    public void deleteImage(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return;
        }

        // Xóa trên Cloudinary nếu là URL từ Cloudinary
        if (imageUrl.contains("cloudinary.com") && isConfigured()) {
            try {
                String publicId = extractPublicId(imageUrl);
                if (publicId != null) {
                    cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
                    log.info("[Cloudinary] Đã xóa ảnh trên Cloudinary: publicId={}", publicId);
                }
            } catch (IOException e) {
                log.warn("[Cloudinary] Không thể xóa ảnh trên Cloudinary: {}", e.getMessage());
            }
            return;
        }

        // Xóa file local nếu URL là dạng /api/v1/uploads/avatars/...
        if (imageUrl.startsWith("/api/v1/uploads/avatars/")) {
            String filename = imageUrl.replace("/api/v1/uploads/avatars/", "");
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

    @Override
    public boolean isTrustedFileUrl(String fileUrl) {
        if (fileUrl == null || fileUrl.isBlank()) {
            return false;
        }
        if (isLocalUploadUrl(fileUrl)) {
            return resolveLocalUploadPath(fileUrl) != null;
        }
        return isOwnCloudinaryUrl(fileUrl);
    }

    private boolean isLocalUploadUrl(String fileUrl) {
        return fileUrl.startsWith("/api/v1/uploads/") || fileUrl.startsWith("/uploads/");
    }

    /**
     * Đổi URL /uploads/... thành đường dẫn tuyệt đối; trả null nếu đường dẫn thoát khỏi uploadDir (#25).
     */
    private Path resolveLocalUploadPath(String fileUrl) {
        try {
            Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
            String relativePath = fileUrl.replaceFirst("^(/api/v1)?/uploads/", "");
            Path target = base.resolve(relativePath).toAbsolutePath().normalize();
            if (!target.startsWith(base) || target.equals(base)) {
                return null;
            }
            return target;
        } catch (RuntimeException e) {
            // InvalidPathException...
            return null;
        }
    }

    /** Chỉ chấp nhận https://res.cloudinary.com/{cloudName}/... của chính tài khoản đang cấu hình. */
    private boolean isOwnCloudinaryUrl(String fileUrl) {
        if (cloudName == null || cloudName.isBlank()) {
            return false;
        }
        if (!fileUrl.startsWith("https://res.cloudinary.com/" + cloudName + "/")) {
            return false;
        }
        try {
            URI uri = new URI(fileUrl).normalize();
            return "https".equals(uri.getScheme())
                    && "res.cloudinary.com".equalsIgnoreCase(uri.getHost())
                    && uri.getUserInfo() == null
                    && uri.getPort() == -1
                    && uri.getPath() != null
                    && uri.getPath().startsWith("/" + cloudName + "/");
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public byte[] downloadFile(String fileUrl) {
        // Chỉ đọc tệp trong uploadDir hoặc trên Cloudinary của hệ thống: chặn path traversal và SSRF (#25)
        if (!isTrustedFileUrl(fileUrl)) {
            throw new AppException("Đường dẫn tệp không hợp lệ", HttpStatus.BAD_REQUEST);
        }

        // 1. Tệp lưu cục bộ trên máy chủ (bắt đầu bằng /api/v1/uploads hoặc /uploads)
        if (isLocalUploadUrl(fileUrl)) {
            Path targetFile = resolveLocalUploadPath(fileUrl);
            try {
                if (!Files.exists(targetFile)) {
                    throw new AppException("Tệp không tồn tại trên hệ thống", HttpStatus.NOT_FOUND);
                }
                return Files.readAllBytes(targetFile);
            } catch (IOException e) {
                log.error("Lỗi khi đọc file cục bộ: {}", e.getMessage());
                throw new AppException("Lỗi khi đọc tệp tin từ hệ thống");
            }
        }

        // 2. Tệp lưu trên Cloudinary (isTrustedFileUrl đã bảo đảm đúng tài khoản cloudName)
        if (isConfigured()) {
            try {
                String publicId = extractPublicId(fileUrl);
                if (publicId != null) {
                    Map<?, ?> resourceInfo = cloudinary.api().resource(publicId, ObjectUtils.emptyMap());
                    String assetId = (String) resourceInfo.get("asset_id");
                    if (assetId != null) {
                        return downloadCloudinaryAsset(assetId);
                    }
                }
            } catch (Exception e) {
                log.warn("[Cloudinary] Không thể tải qua API asset/download ({}), fallback thử tải trực tiếp qua URL", e.getMessage());
            }
        }

        // 3. Fallback: Tải trực tiếp qua HTTPS từ URL Cloudinary của hệ thống (chỉ còn trường hợp này)
        try {
            return new URI(fileUrl).toURL().openStream().readAllBytes();
        } catch (Exception e) {
            log.error("Lỗi khi tải tệp từ đường dẫn URL: {}", e.getMessage());
            throw new AppException("Không thể tải nội dung tệp");
        }
    }

    private byte[] downloadCloudinaryAsset(String assetId) throws IOException {
        String authStr = apiKey + ":" + apiSecret;
        String authB64 = Base64.getEncoder().encodeToString(authStr.getBytes(StandardCharsets.UTF_8));
        String endpoint = "https://api.cloudinary.com/v1_1/" + cloudName + "/asset/download?asset_id=" + assetId;

        try {
            HttpURLConnection conn = (HttpURLConnection) new URI(endpoint).toURL().openConnection();
            conn.setRequestProperty("Authorization", "Basic " + authB64);
            conn.setRequestMethod("GET");

            if (conn.getResponseCode() >= 400) {
                throw new IOException("Cloudinary download trả về mã lỗi: " + conn.getResponseCode());
            }

            try (InputStream in = conn.getInputStream()) {
                return in.readAllBytes();
            }
        } catch (Exception e) {
            throw new IOException("Lỗi kết nối tải asset từ Cloudinary: " + e.getMessage(), e);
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
        if (folderIndex == -1) {
            return null;
        }

        String sub = imageUrl.substring(folderIndex);
        // Xóa bỏ phần extension (ánh xạ đến public_id không chứa extension)
        int dotIndex = sub.lastIndexOf('.');
        if (dotIndex != -1) {
            return sub.substring(0, dotIndex);
        }
        return sub;
    }
}
