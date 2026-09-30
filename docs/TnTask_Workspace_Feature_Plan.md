# Kế hoạch phát triển tính năng Quản lý Workspace (Phân hệ 3.2 — TnTask)
> **Căn cứ tài liệu:** Đối chiếu chính xác 100% với tài liệu đặc tả [SRS.md](file:///d:/TLCN/CODE/docs/SRS.md) (Mục 3.2, Mục 7.1, Mục 7.2) và cấu trúc kiến trúc [TnTask_Project_Structure.md](file:///d:/TLCN/CODE/docs/TnTask_Project_Structure.md).

---

## 1. Tổng quan & Đối chiếu Yêu cầu Chức năng (SRS Mục 3.2)

Trong hệ thống TnTask, cấu trúc phân cấp quản lý là:
$$\textbf{Workspace} \longrightarrow \textbf{Project} \longrightarrow \textbf{Sprint} \longrightarrow \textbf{Task} \longrightarrow \textbf{Subtask}$$

**Workspace (Không gian làm việc)** là đơn vị tổ chức cấp cao nhất, đại diện cho một nhóm/tổ chức, chứa nhiều Project bên trong. Phân hệ 3.2 chịu trách nhiệm quản lý toàn bộ vòng đời của Workspace và các thành viên.

### Bảng đối chiếu 11 Yêu cầu Chức năng (FR-WS-01 → FR-WS-11):

| Mã FR | Tên chức năng trong SRS | Mô tả nghiệp vụ theo SRS Mục 3.2.2 |
|---|---|---|
| **FR-WS-01** | Tạo Workspace | Người dùng đã đăng nhập tạo Workspace mới với tên (bắt buộc), mô tả, ảnh đại diện; người tạo tự động trở thành `Workspace Owner` (đồng thời mang vai trò `Project Manager` trong Workspace). |
| **FR-WS-02** | Xem danh sách Workspace | Người dùng xem danh sách các Workspace mà mình là thành viên kèm thông tin cơ bản: tên, số lượng Project, vai trò của người dùng trong từng Workspace. |
| **FR-WS-03** | Xem chi tiết Workspace | Xem thông tin chi tiết một Workspace cụ thể, bao gồm danh sách Project và danh sách thành viên. Điều kiện: Người dùng phải là thành viên của Workspace. |
| **FR-WS-04** | Cập nhật thông tin Workspace | Chỉnh sửa tên, mô tả, ảnh đại diện của Workspace. Điều kiện: Chỉ `Workspace Owner` hoặc `Project Manager` có quyền trong phạm vi Workspace. |
| **FR-WS-05** | Xóa Workspace | Xóa Workspace cùng toàn bộ dữ liệu liên quan (Project, Sprint, Task, Chat, Meeting...); áp dụng cơ chế xóa mềm (`deleted_at`); chỉ duy nhất `Workspace Owner` được phép; hệ thống bắt buộc hiển thị cảnh báo xác nhận rõ ràng do không thể hoàn tác. |
| **FR-WS-06** | Mời thành viên vào Workspace | `Workspace Owner` hoặc `Project Manager` gửi lời mời qua email, chỉ định vai trò (`Project Manager` hoặc `Project Member`). Lời mời ở trạng thái "Đang chờ" (`PENDING`). |
| **FR-WS-07** | Chấp nhận / Từ chối lời mời | Người được mời xem và phản hồi: Nếu Chấp nhận (`ACCEPT`) $\rightarrow$ trở thành thành viên chính thức với vai trò đã gán; Nếu Từ chối (`REJECT`) $\rightarrow$ lời mời bị hủy. |
| **FR-WS-08** | Quản lý danh sách thành viên | Xem danh sách thành viên hiện có trong Workspace kèm vai trò (`OWNER`, `PROJECT_MANAGER`, `PROJECT_MEMBER`) và trạng thái (`ACTIVE`, `REMOVED`). |
| **FR-WS-09** | Thay đổi vai trò thành viên | `Workspace Owner` thay đổi vai trò của thành viên (nâng/hạ giữa `Project Manager` và `Project Member`). Điều kiện: Không thể tự hạ quyền của chính Owner nếu là Owner duy nhất. |
| **FR-WS-10** | Loại bỏ thành viên khỏi Workspace | `Workspace Owner` hoặc `Project Manager` loại một thành viên ra khỏi Workspace. Thành viên bị loại mất quyền truy cập vào toàn bộ Project thuộc Workspace; các Task của họ giữ nguyên lịch sử nhưng được đánh dấu "cần phân công lại". |
| **FR-WS-11** | Rời khỏi Workspace | Thành viên tự nguyện rời khỏi Workspace đang tham gia. Điều kiện: `Workspace Owner` không thể tự rời khỏi Workspace nếu chưa chuyển quyền sở hữu cho người khác. |

---

## 2. Quy tắc Nghiệp vụ Cốt lõi & Ràng buộc Hệ thống (SRS Mục 7)

Tất cả các xử lý logic trong mã nguồn bắt buộc phải tuân thủ nghiêm ngặt các Business Rules (BR) đã định nghĩa trong SRS:

* **BR-WS-01:** Người tạo Workspace mặc định là `Workspace Owner` và không thể bị hạ quyền hoặc loại bỏ nếu là Owner duy nhất, nhằm tránh Workspace không có người chịu trách nhiệm quản lý.
* **BR-WS-02:** `Workspace Owner` phải chuyển quyền sở hữu cho thành viên khác trước khi tự rời khỏi Workspace (FR-WS-11).
* **BR-WS-03:** Khi một thành viên bị loại khỏi Workspace, họ đồng thời mất quyền truy cập vào toàn bộ Project thuộc Workspace đó; các Task đang gán cho họ vẫn giữ nguyên trong lịch sử nhưng được đánh dấu "cần phân công lại" (FR-WS-10).
* **BR-WS-04:** Xóa Workspace là thao tác không thể hoàn tác, kéo theo xóa toàn bộ dữ liệu liên quan (Project, Sprint, Task, Chat, Meeting, AI Data) thông qua cơ chế soft-delete (`deleted_at`); hệ thống bắt buộc yêu cầu người dùng xác nhận rõ ràng.
* **BR-ACL-01 & BR-ACL-02:** Hệ thống áp dụng RBAC hai tầng (Hệ thống vs Workspace/Project). Mọi request đến tài nguyên phải kiểm tra quyền theo đúng phạm vi Workspace/Project, không dựa trên vai trò toàn cục.
* **BR-ACL-04:** `Workspace Owner` có quyền truy cập mặc định vào mọi Project trong Workspace của mình, kể cả khi không được thêm trực tiếp làm thành viên Project.
* **BR-PRJ-02:** Chỉ thành viên đã thuộc Workspace mới có thể được thêm vào Project trong Workspace đó.

---

## 3. Kiến trúc Dữ liệu & Thiết kế CSDL

### 3.1. Các bảng hiện có trong `V1__init_schema.sql`

* **`workspace`**:
  * `id`: UUID (PK)
  * `name`: VARCHAR(255) NOT NULL
  * `description`: TEXT
  * `avatar_url`: VARCHAR(500)
  * `created_at`, `updated_at`: TIMESTAMPTZ NOT NULL DEFAULT now()
  * `deleted_at`: TIMESTAMPTZ (Hỗ trợ Soft-delete theo SRS 6.4 & BR-WS-04)
* **`workspace_member`**:
  * `id`: UUID (PK)
  * `workspace_id`: UUID (FK `workspace.id`, ON DELETE CASCADE)
  * `user_id`: UUID (FK `"user".id`, ON DELETE RESTRICT)
  * `role`: VARCHAR(30) NOT NULL CHECK (`role IN ('OWNER', 'PROJECT_MANAGER', 'PROJECT_MEMBER')`)
  * `status`: VARCHAR(30) NOT NULL DEFAULT 'ACTIVE' CHECK (`status IN ('ACTIVE', 'REMOVED')`)
  * CONSTRAINT `uq_workspace_member` UNIQUE (`workspace_id`, `user_id`)

### 3.2. Bổ sung Migration `V2__workspace_invitation.sql` (Cho FR-WS-06 & FR-WS-07)

Để hiện thực hóa đúng chuẩn luồng mời thành viên qua email và duyệt/từ chối lời mời:

```sql
CREATE TABLE workspace_invitation (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id    UUID NOT NULL REFERENCES workspace(id) ON DELETE CASCADE,
    email           VARCHAR(255) NOT NULL,
    role            VARCHAR(30) NOT NULL CHECK (role IN ('PROJECT_MANAGER', 'PROJECT_MEMBER')),
    status          VARCHAR(30) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'EXPIRED')),
    token           VARCHAR(255) UNIQUE NOT NULL,
    invited_by      UUID NOT NULL REFERENCES "user"(id) ON DELETE CASCADE,
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_workspace_invitation_email ON workspace_invitation(email);
CREATE INDEX idx_workspace_invitation_token ON workspace_invitation(token);
CREATE INDEX idx_workspace_invitation_ws ON workspace_invitation(workspace_id);
```

---

## 4. Thiết kế RESTful API Contract (Backend Spring Boot)

Tất cả các API được đặt dưới tiền tố `/api/v1` và đóng gói qua lớp chuẩn `BaseResponse<T>`.

### 4.1. Nhóm API Quản lý Không gian làm việc (`/api/v1/workspaces`)

| Method | Endpoint | Mã FR | Quyền hạn | Mô tả |
|---|---|---|---|---|
| `POST` | `/api/v1/workspaces` | FR-WS-01 | Authenticated User | Tạo Workspace mới; người tạo tự động là `OWNER`. |
| `GET` | `/api/v1/workspaces` | FR-WS-02 | Authenticated User | Danh sách Workspace của tôi (kèm vai trò và số Project). |
| `GET` | `/api/v1/workspaces/{id}` | FR-WS-03 | Member của Workspace | Xem thông tin chi tiết Workspace (Projects & Members count). |
| `PUT` | `/api/v1/workspaces/{id}` | FR-WS-04 | `OWNER`, `PROJECT_MANAGER` | Cập nhật thông tin Workspace (Tên, mô tả, avatar). |
| `DELETE` | `/api/v1/workspaces/{id}` | FR-WS-05 | `OWNER` | Soft-delete Workspace (`deleted_at = now()`). |

### 4.2. Nhóm API Thành viên & Lời mời (`/api/v1/workspaces/{id}/...`)

| Method | Endpoint | Mã FR | Quyền hạn | Mô tả |
|---|---|---|---|---|
| `POST` | `/api/v1/workspaces/{id}/invitations` | FR-WS-06 | `OWNER`, `PROJECT_MANAGER` | Gửi lời mời tham gia qua Email với vai trò chỉ định. |
| `GET` | `/api/v1/workspaces/invitations/me` | FR-WS-07 | Authenticated User | Xem danh sách lời mời đang chờ gửi đến email của tôi. |
| `POST` | `/api/v1/workspaces/invitations/{token}/accept` | FR-WS-07 | Người được mời | Chấp nhận lời mời $\rightarrow$ trở thành thành viên chính thức. |
| `POST` | `/api/v1/workspaces/invitations/{token}/reject` | FR-WS-07 | Người được mời | Từ chối lời mời. |
| `GET` | `/api/v1/workspaces/{id}/members` | FR-WS-08 | Member của Workspace | Danh sách thành viên (lọc theo role, search theo tên/email). |
| `PATCH` | `/api/v1/workspaces/{id}/members/{memberId}/role` | FR-WS-09 | `OWNER` | Thay đổi vai trò thành viên (chặn tự hạ quyền nếu là Owner duy nhất). |
| `DELETE` | `/api/v1/workspaces/{id}/members/{memberId}` | FR-WS-10 | `OWNER`, `PROJECT_MANAGER` | Loại bỏ thành viên khỏi Workspace (status `REMOVED`). |
| `POST` | `/api/v1/workspaces/{id}/leave` | FR-WS-11 | Member | Tự nguyện rời khỏi Workspace (bắt buộc bàn giao quyền nếu là Owner duy nhất). |

---

## 5. Thiết kế Kiến trúc Frontend (React + TypeScript)

### 5.1. Cấu trúc thư mục `src/features/workspace/`

```
src/features/workspace/
├── api/
│   └── workspaceApi.ts           # Gọi API CRUD Workspace, Thành viên & Lời mời
├── components/
│   ├── CreateWorkspaceModal.tsx  # Modal tạo workspace mới (FR-WS-01)
│   ├── WorkspaceSwitcher.tsx     # Dropdown chuyển nhanh Workspace trên Header
│   ├── WorkspaceSettingsPage.tsx # Màn hình Cài đặt chung & Quản lý Thành viên (FR-WS-04, 05, 08, 09, 10)
│   ├── WorkspaceMembersTable.tsx # Bảng danh sách thành viên kèm Action Menu
│   ├── InviteMemberModal.tsx     # Modal mời thành viên bằng email (FR-WS-06)
│   ├── PendingInvitationsBanner.tsx # Banner/Modal thông báo lời mời đến tài khoản (FR-WS-07)
│   └── HomePage.tsx              # Workspace Dashboard nối dữ liệu thực tế
├── context/
│   └── WorkspaceContext.tsx      # Quản lý activeWorkspaceId, currentRole, danh sách workspace
├── hooks/
│   ├── useWorkspace.ts           # Hook tiện ích truy xuất Workspace Context
│   └── useWorkspaceQueries.ts    # React Query hooks (useWorkspaces, useWorkspaceMembers...)
└── types/
    └── index.ts                  # TypeScript Interfaces (Workspace, WorkspaceMember, WorkspaceInvitation)
```

### 5.2. Luồng Trải nghiệm Người Dùng (UX Flow)

1. **Khởi tạo và Điều hướng:**
   * Sau khi đăng nhập, hệ thống tải `GET /api/v1/workspaces`.
   * Nếu user **chưa có workspace nào**: Tự động hiển thị màn hình Chào mừng Onboarding và mở `<CreateWorkspaceModal />`.
   * Nếu user **có lời mời đang chờ** (`PENDING`): Hiển thị notification/banner mời gia nhập để chấp nhận hoặc từ chối.
   * Nếu đã có workspace: Khôi phục `activeWorkspaceId` từ `localStorage` và điều hướng vào Dashboard.
2. **Workspace Switcher:**
   * Dropdown trực quan trên Header hiển thị Workspace hiện tại, logo, vai trò của user, danh sách các workspace khác và nút "+ Tạo Không gian làm việc mới".
3. **Cài đặt Không gian làm việc (`/workspace/settings`):**
   * **Tab Thông tin:** Đổi tên, mô tả, avatar; Danger Zone (Xóa không gian làm việc với modal nhập lại tên xác nhận).
   * **Tab Thành viên:** Thanh tìm kiếm, nút "Mời thành viên mới", bảng thành viên với badge vai trò, nút đổi role, nút loại bỏ thành viên và nút "Rời khỏi không gian làm việc".

---

## 6. Lộ trình Triển khai 6 Giai đoạn

```
Lộ trình Triển khai Quản lý Workspace
├── Giai đoạn 1: Database Migration V2 & Backend Domain Entities
├── Giai đoạn 2: Backend Service Layer, RBAC Validator & Controller
├── Giai đoạn 3: Frontend API Client, Types & State Context (WorkspaceContext)
├── Giai đoạn 4: UI Components (Switcher, Create Modal, Members Table, Settings)
├── Giai đoạn 5: Tích hợp Lời mời (Invitations), i18n & Dashboard HomePage
└── Giai đoạn 6: Testing, Kiểm thử bảo mật phân quyền RBAC & Build Verification
```

* **Giai đoạn 1 (Backend Database & Entities):** [x] HOÀN TẤT
  * Viết migration `V2__workspace_invitation.sql`.
  * Tạo các Entity Java trong `modules/workspace/entity`: `Workspace`, `WorkspaceMember`, `WorkspaceInvitation`, `WorkspaceRole`, `MemberStatus`, `InvitationStatus`.
  * Viết JPA Repositories tương ứng với các truy vấn custom.
* **Giai đoạn 2 (Backend Business Logic & API):** [x] HOÀN TẤT
  * Xây dựng `WorkspaceSecurityService` để kiểm tra phân quyền (BR-ACL-01 → BR-ACL-05, BR-WS-01 → BR-WS-04).
  * Viết `WorkspaceService` & `WorkspaceMemberService` xử lý đầy đủ 11 FR.
  * Viết `WorkspaceController`, `WorkspaceMemberController`, `WorkspaceInvitationController` chuẩn RESTful.
* **Giai đoạn 3 (Frontend State & Client):** [x] HOÀN TẤT
  * Định nghĩa TypeScript Types, cài đặt Axios API client `workspaceApi.ts`.
  * Xây dựng `WorkspaceContext` & React Custom Hook `useWorkspace`.
* **Giai đoạn 4 (Frontend UI/UX):** [x] HOÀN TẤT
  * Xây dựng `WorkspaceSwitcher`, `CreateWorkspaceModal`, `InviteMemberModal`, `WorkspaceSettingsPage`.
* **Giai đoạn 5 (Tích hợp & i18n):** [x] HOÀN TẤT
  * Hoàn thiện từ điển `workspace.json` (Vi/En).
  * Nối dữ liệu Workspace, Banner lời mời & Empty state vào `HomePage.tsx`.
* **Giai đoạn 6 (Kiểm thử & Build Verification):** [x] HOÀN TẤT
  * Backend Unit Tests: `WorkspaceServiceTest` (6/6 tests PASS), `WorkspaceMemberServiceTest` (6/6 tests PASS).
  * Frontend Build: `tsc -b && vite build` (SUCCESS, 0 errors).
  * Kiểm thử các quy tắc BR-WS-01 (không thể hạ quyền/xóa Owner duy nhất), BR-WS-02 (Owner duy nhất không được rời nếu chưa chuyển nhượng), BR-WS-04 (Soft-delete có kiểm tra quyền Owner).
