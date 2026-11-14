/**
 * Mẫu thoại demo cho tab Transcript.
 *
 * Cố ý giữ tiếng Việt ở mọi ngôn ngữ giao diện: bộ trích xuất dự phòng (khi không có Gemini key)
 * chỉ nhận diện từ khóa tiếng Việt (`parseDeadlineToDate`, `detectPriority`), nên mẫu tiếng Anh
 * sẽ không ra gợi ý. File này được `npm run check:i18n` bỏ qua.
 */
export const buildDemoTranscript = (host: string, member1: string, member2: string): string =>
  `[00:05] ${host}: Bắt đầu cuộc họp sprint planning cho phân hệ Quản lý Cuộc họp và Meeting Intelligence.
[02:15] ${member2}: Chúng ta thống nhất dùng mô hình Modular Monolith và Spring Boot 3.3.4 (DECISION)
[05:40] ${member1}: Tôi sẽ hoàn thiện API tạo phòng họp và tích hợp Jitsi Meet trước thứ Sáu (ACTION_ITEM)
[08:20] ${member2}: Cần bổ sung thêm bộ lọc theo 4 trạng thái cuộc họp trên giao diện Hub (REQUIREMENT)
[10:30] ${member1}: WebSocket đang bị timeout nếu người dùng để tab chạy ngầm quá 15 phút (BLOCKER)
[14:10] ${host}: Nếu tài khoản Cloudinary hết hạn mức thì tính năng upload avatar có thể bị gián đoạn (RISK)
[18:00] ${member2}: Tôi sẽ phối hợp cùng ${member1} viết Unit Test cho MeetingService và MeetingController (ACTION_ITEM)`;
