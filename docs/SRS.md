Hiện nay, chuẩn quốc tế quan trọng cho việc đặc tả yêu cầu là:

**ISO/IEC/IEEE 29148** – Systems and software engineering — Life cycle processes — Requirements engineering

Đây là chuẩn kế thừa/tích hợp từ các chuẩn IEEE cũ như **IEEE 830**.

Điểm quan trọng: **ISO/IEC/IEEE 29148** không bắt mọi SRS phải có đúng 8 chương với đúng tên chương đó. Nó quy định các loại thông tin, đặc tính của yêu cầu, nội dung cần có và cách đặc tả yêu cầu hơn là áp một mục lục duy nhất.

====>Quyết đinh: bám theo ISO/IEC/IEEE 29148, nhưng trình bày theo cấu trúc SRS quen thuộc kiểu IEEE 830. *Vừa đúng hướng quốc tế, vừa dễ đọc đối với giảng viên.*

**ĐẶC TẢ YÊU CẦU PHẦN MỀM**

**HỆ THỐNG QUẢN LÝ DỰ ÁN THÔNG MINH**

# **1. GIỚI THIỆU**

## **1.1. Mục đích**

Tài liệu này đặc tả các yêu cầu chức năng và phi chức năng của hệ thống TnTask – Nền tảng quản lý dự án và cộng tác nhóm tích hợp trí tuệ nhân tạo, nhằm phục vụ như một cơ sở tham chiếu thống nhất trong toàn bộ quá trình phân tích, thiết kế, phát triển, kiểm thử và nghiệm thu hệ thống.

Cụ thể, tài liệu Đặc tả Yêu cầu Phần mềm (Software Requirements Specification – SRS) này được xây dựng nhằm các mục đích sau:

Đối với nhóm thực hiện (Development Team):

* Mô tả đầy đủ, rõ ràng và không mơ hồ các chức năng mà hệ thống phải cung cấp, làm cơ sở để thiết kế kiến trúc, cơ sở dữ liệu, giao diện và triển khai mã nguồn.
* Thống nhất cách hiểu về phạm vi và hành vi của từng phân hệ giữa các thành viên trong nhóm, đặc biệt đối với các phân hệ có luồng xử lý phức tạp như AI Assistant (Chat Intelligence, Meeting Intelligence) và Kanban Board thời gian thực.
* Là căn cứ để xây dựng kế hoạch kiểm thử (Test Plan), thiết kế Test Case và thực hiện kiểm thử chấp nhận (UAT), đảm bảo sản phẩm bàn giao đáp ứng đúng các yêu cầu đã cam kết.

Đối với Giảng viên hướng dẫn:

* Cung cấp cơ sở để đánh giá mức độ phù hợp giữa yêu cầu đề ra và sản phẩm thực tế được bàn giao tại các mốc nghiệm thu.
* Làm tài liệu tham chiếu để xem xét, góp ý và phê duyệt các thay đổi về phạm vi trong quá trình thực hiện đồ án, theo đúng quy trình Quản lý thay đổi đã thống nhất trong Project Charter & SOW.

Đối với các bên liên quan khác (nếu có):

* Hỗ trợ việc trình bày, bảo vệ đồ án và làm tài liệu tham khảo cho định hướng phát triển tiếp theo (khóa luận tốt nghiệp), trong đó hệ thống có thể được mở rộng theo hướng Microservices, AI nâng cao hoặc tối ưu hạ tầng thời gian thực.

Tài liệu này không mô tả cách thức hiện thực chi tiết (thiết kế kỹ thuật, thuật toán, cấu trúc mã nguồn) mà tập trung vào việc trả lời câu hỏi "hệ thống cần làm được những gì", làm nền tảng cho các tài liệu thiết kế chi tiết được xây dựng ở giai đoạn sau (Kiến trúc hệ thống, Thiết kế CSDL – ERD, API Spec).

## **1.2. Phạm vi**

### 1.2.1. Tên và định danh sản phẩm

Sản phẩm được xây dựng có tên gọi TnTask, là một nền tảng dạng ứng dụng Web (Web Application), hoạt động theo mô hình Client – Server, phục vụ cho các nhóm phát triển phần mềm trong việc quản lý dự án, tổ chức công việc và cộng tác nhóm.

### 1.2.2. Phạm vi chức năng

Hệ thống TnTask cung cấp các nhóm chức năng chính sau, được đặc tả chi tiết tại Mục 3 của tài liệu này:

* Quản lý tổ chức và người dùng: Xác thực, phân quyền theo mô hình RBAC hai tầng (Workspace/Project), quản lý Workspace và Project.
* Quản lý công việc: Sprint, Task/Subtask, Kanban Board với khả năng đồng bộ trạng thái thời gian thực giữa nhiều người dùng.
* Cộng tác nhóm: Chat tự xây dựng gắn với Project/Task, bình luận, mention, chia sẻ file; tổ chức cuộc họp trực tuyến thông qua tích hợp nền tảng JaaS.
* Trợ lý trí tuệ nhân tạo (AI Assistant):
* Phân tích nội dung Chat và nội dung cuộc họp (Recording/Transcript) để nhận diện yêu cầu, quyết định, action item, blocker, dependency và rủi ro.
* Đề xuất tạo Task, gán người thực hiện, thiết lập deadline/priority, có xác nhận của người dùng trước khi ghi nhận chính thức.
* Hỗ trợ tổng hợp báo cáo tiến độ dự án dựa trên dữ liệu thực tế của Project/Sprint.
* Giám sát và báo cáo: Thông báo thời gian thực, Dashboard, Activity Log, tìm kiếm và lọc dữ liệu.
* Quản trị hệ thống: Quản lý người dùng và cấu hình ở cấp hệ thống dành cho System Administrator.

### 1.2.3. Phạm vi kỹ thuật

Hệ thống được xây dựng theo kiến trúc Modular Monolith, sử dụng ReactJS (Frontend), Spring Boot (Backend), PostgreSQL (cơ sở dữ liệu chính) và Redis (caching, dữ liệu tạm thời). Các chức năng AI được tích hợp thông qua API của nhà cung cấp LLM bên ngoài (Google Gemini hoặc OpenAI); chức năng họp trực tuyến được tích hợp thông qua nền tảng JaaS (Jitsi as a Service) thay vì tự xây dựng hạ tầng truyền tải video. Hệ thống được triển khai trên hạ tầng Cloud (Vercel, Railway hoặc dịch vụ tương đương) phục vụ mục đích thử nghiệm và trình diễn.

### 1.2.4. Giới hạn phạm vi

Phù hợp với quy mô của một tiểu luận chuyên ngành, hệ thống không bao gồm:

* Kiến trúc Microservices hoàn chỉnh, triển khai Kubernetes hoặc cơ chế Auto Scaling ở quy mô Production.
* Tự huấn luyện hoặc xây dựng mô hình LLM riêng; tự xây dựng hạ tầng truyền tải video (SFU/MCU) hoặc engine Speech-to-Text riêng.
* Ứng dụng di động native (Android/iOS) hoặc ứng dụng Desktop.
* Tích hợp với các hệ thống doanh nghiệp thực tế (ERP, CRM, HRM) hoặc hệ thống thanh toán trực tuyến.
* Phục vụ quy mô người dùng đồng thời ở mức hàng nghìn/hàng triệu người dùng.

Chi tiết đầy đủ về phạm vi trong và ngoài dự án được quy định tại Project Charter & Statement of Work (SOW), Mục 2.1 và 2.2, và được tuân thủ xuyên suốt trong toàn bộ nội dung đặc tả của tài liệu này.

### 1.2.5. Đối tượng sử dụng

Hệ thống phục vụ 3 nhóm người dùng chính: System Administrator, Project Manager và Project Member, với quyền hạn và phạm vi thao tác khác nhau được mô tả chi tiết tại Mục 2.3.

### 1.2.6. Lợi ích mong đợi

Hệ thống hướng đến việc giảm sự phân tán thông tin giữa các công cụ trao đổi (chat, họp) và công cụ quản lý công việc, thông qua việc để AI chủ động phát hiện các thông tin nghiệp vụ quan trọng phát sinh trong quá trình trao đổi và liên kết trực tiếp với Task/Project, từ đó giảm thao tác chuyển thông tin thủ công của người quản lý và thành viên nhóm.

## **1.3. Tổng quan sản phẩm**

### 1.3.1. Vị trí sản phẩm trong bối cảnh hiện tại

TnTask là một nền tảng độc lập, được xây dựng mới hoàn toàn (không phải bản nâng cấp hay mở rộng từ một hệ thống có sẵn), hướng đến việc thay thế mô hình làm việc phân tán hiện nay của các nhóm phát triển phần mềm — nơi công cụ quản lý Task, ứng dụng nhắn tin, email và nền tảng họp trực tuyến tồn tại tách biệt với nhau. Thay vì đóng vai trò một công cụ quản lý Task đơn thuần, TnTask định vị bản thân như một môi trường làm việc hợp nhất (Unified Workspace), trong đó hoạt động trao đổi thông tin và hoạt động quản lý/thực thi công việc diễn ra trên cùng một nền tảng, được kết nối với nhau thông qua lớp AI Assistant.

### 1.3.2. Ý tưởng cốt lõi của sản phẩm

Điểm khác biệt cốt lõi của TnTask so với các công cụ quản lý dự án truyền thống (Trello, Jira, Asana...) nằm ở việc hệ thống không thụ động chờ người dùng nhập liệu, mà chủ động khai thác thông tin phát sinh tự nhiên trong quá trình làm việc — thông qua hội thoại Chat và nội dung cuộc họp — để nhận diện các tín hiệu nghiệp vụ (yêu cầu, quyết định, action item, blocker, dependency, rủi ro) và đề xuất chuyển hóa chúng thành các đối tượng quản lý được (Task, Deadline, Assignment...). Cơ chế này giúp giảm khoảng cách giữa "những gì được nói ra" và "những gì được ghi nhận để quản lý", vốn là vấn đề phổ biến khi các quyết định trong họp hoặc trong chat không được cập nhật kịp thời vào công cụ quản lý công việc.

Toàn bộ đề xuất từ AI đều tuân theo nguyên tắc con người xác nhận cuối cùng (Human-in-the-loop) — AI đóng vai trò trợ lý hỗ trợ phát hiện và đề xuất, không tự động ra quyết định hay ghi nhận thay đổi vào hệ thống.

### 1.3.3. Cấu trúc phân cấp quản lý

Sản phẩm được tổ chức xoay quanh mô hình phân cấp:

**Workspace → Project → Sprint → Task → Subtask**

Trong đó Workspace là không gian làm việc chung của một nhóm hoặc tổ chức, chứa nhiều Project; mỗi Project được chia thành các Sprint theo chu kỳ làm việc; mỗi Sprint quản lý một tập hợp Task, và mỗi Task có thể được chia nhỏ thành các Subtask.

### 1.3.4. Các nhóm chức năng chính

Sản phẩm bao gồm bốn nhóm chức năng lớn, tương ứng với bốn "trụ cột" của hệ thống:

| Nhóm | Mô tả |
| --- | --- |
| Quản lý công việc | Workspace, Project, Sprint, Task/Subtask, Kanban Board (thời gian thực) và Lịch biểu công việc (Calendar View) |
| Cộng tác | Chat gắn liền với Project/Task, cuộc họp trực tuyến (tích hợp JaaS) |
| Trí tuệ nhân tạo | Phân tích Chat/Meeting để trích xuất thông tin nghiệp vụ, đề xuất thay đổi Task, hỗ trợ tổng hợp báo cáo tiến độ |
| Giám sát & Quản trị | Thông báo, Dashboard, Activity Log, tìm kiếm/lọc, quản trị hệ thống |

### 1.3.5. Mô hình vận hành tổng quát

Về mặt kiến trúc, sản phẩm được xây dựng theo mô hình Web Client – Server: Frontend (ReactJS) đảm nhiệm giao diện và tương tác người dùng, Backend (Spring Boot) xử lý nghiệp vụ, xác thực/phân quyền và cung cấp RESTful API, PostgreSQL lưu trữ dữ liệu nghiệp vụ chính, Redis hỗ trợ caching và dữ liệu tạm thời, WebSocket phục vụ các chức năng cần cập nhật thời gian thực (Kanban, Chat, Notification). Các dịch vụ AI (Gemini/OpenAI) và dịch vụ họp trực tuyến (JaaS) được tích hợp thông qua Backend dưới dạng các module giao tiếp độc lập, cho phép thay đổi nhà cung cấp trong tương lai mà không ảnh hưởng đến các nghiệp vụ chính.

### 1.3.6. Đối tượng và giá trị mang lại

Sản phẩm hướng đến các nhóm phát triển phần mềm quy mô nhỏ đến vừa, mang lại giá trị chính:

* Tập trung hóa thông tin quản lý dự án trên một nền tảng duy nhất.
* Giảm công sức tổng hợp tiến độ thủ công của người quản lý.
* Rút ngắn thời gian phân rã yêu cầu lớn thành các công việc cụ thể.
* Giảm thất thoát thông tin phát sinh trong quá trình trao đổi (chat, họp) do không được ghi nhận kịp thời vào hệ thống quản lý công việc.

Mô tả chi tiết về các nhóm người dùng, môi trường vận hành và các ràng buộc thiết kế sẽ được trình bày tại Mục 2 của tài liệu này.

## **1.4. Định nghĩa, từ viết tắt và thuật ngữ**

### 1.4.1. Từ viết tắt

|  |  |
| --- | --- |
| Từ viết tắt | Giải nghĩa |
| SRS | Software Requirements Specification – Đặc tả yêu cầu phần mềm |
| SOW | Statement of Work – Bản mô tả phạm vi công việc |
| RBAC | Role-Based Access Control – Kiểm soát truy cập dựa trên vai trò |
| JWT | JSON Web Token – Chuẩn token dùng cho xác thực |
| API | Application Programming Interface – Giao diện lập trình ứng dụng |
| REST | Representational State Transfer – Kiểu kiến trúc API |
| LLM | Large Language Model – Mô hình ngôn ngữ lớn |
| JaaS | Jitsi as a Service – Dịch vụ video conference dựa trên nền tảng Jitsi |
| UAT | User Acceptance Test – Kiểm thử chấp nhận người dùng |
| ERD | Entity Relationship Diagram – Sơ đồ thực thể quan hệ |
| UML | Unified Modeling Language – Ngôn ngữ mô hình hóa thống nhất |
| UI/UX | User Interface / User Experience – Giao diện / Trải nghiệm người dùng |
| CRUD | Create, Read, Update, Delete – Bốn thao tác cơ bản trên dữ liệu |
| ORM | Object-Relational Mapping – Ánh xạ đối tượng - quan hệ |
| CI/CD | Continuous Integration / Continuous Deployment – Tích hợp/Triển khai liên tục |
| TLS | Transport Layer Security – Giao thức bảo mật tầng truyền tải |
| FR | Functional Requirement – Yêu cầu chức năng |
| NFR | Non-Functional Requirement – Yêu cầu phi chức năng |
| PM | Project Manager – Quản lý dự án |

### 1.4.2. Thuật ngữ nghiệp vụ

|  |  |
| --- | --- |
| Thuật ngữ | Định nghĩa |
| Workspace | Không gian làm việc chung của một nhóm/tổ chức, là đơn vị tổ chức cấp cao nhất, chứa nhiều Project. |
| Project | Dự án cụ thể được tạo trong một Workspace, có thành viên, thời gian thực hiện và trạng thái riêng. |
| Sprint | Chu kỳ làm việc có thời hạn xác định trong một Project, dùng để tổ chức và theo dõi một tập hợp Task. |
| Task | Đơn vị công việc cơ bản trong hệ thống, có thể được gán người thực hiện, priority, deadline và trạng thái. |
| Subtask | Công việc con, thuộc về một Task cha, dùng để chia nhỏ khối lượng công việc. |
| Kanban Board | Giao diện trực quan hiển thị Task theo cột trạng thái, hỗ trợ thao tác kéo-thả để cập nhật trạng thái. |
| Assignee | Người dùng được phân công thực hiện một Task/Subtask cụ thể. |
| Blocker | Trở ngại khiến một Task không thể tiếp tục thực hiện như dự kiến. |
| Dependency | Mối quan hệ phụ thuộc giữa hai hoặc nhiều Task, trong đó một Task cần hoàn thành trước khi Task khác có thể bắt đầu. |
| Action Item | Việc cần làm được xác định trong quá trình trao đổi (Chat/Meeting), thường gắn với người thực hiện cụ thể. |
| AI Assistant | Phân hệ tích hợp mô hình ngôn ngữ lớn, có nhiệm vụ phân tích thông tin từ Chat/Meeting và hỗ trợ tạo/cập nhật Task, cũng như tổng hợp báo cáo tiến độ. |
| Chat Intelligence | Chức năng AI phân tích nội dung hội thoại Chat theo thời gian thực hoặc theo lô để nhận diện các tín hiệu nghiệp vụ. |
| Meeting Intelligence | Chức năng AI phân tích Recording/Transcript của cuộc họp sau khi kết thúc để nhận diện các tín hiệu nghiệp vụ. |
| AI Suggestion | Đề xuất do AI sinh ra (tạo Task, cập nhật thuộc tính, ghi nhận Decision/Risk...), chưa được ghi nhận chính thức vào hệ thống cho đến khi người dùng xác nhận. |
| Human-in-the-loop | Nguyên tắc thiết kế trong đó mọi đề xuất của AI đều cần có sự xác nhận của người dùng trước khi được ghi nhận chính thức vào hệ thống. |
| Traceability (Liên kết nguồn gốc) | Khả năng truy vết một Task/thông tin trong hệ thống về nguồn gốc phát sinh của nó (tin nhắn Chat cụ thể hoặc mốc thời gian trong Meeting Transcript). |
| Activity Log | Nhật ký ghi nhận các hoạt động quan trọng của người dùng trong Project (tạo Task, thay đổi trạng thái, phân công...). |
| Workspace Owner / Project Owner | Người dùng có quyền cao nhất trong phạm vi Workspace/Project tương ứng, thường là người tạo ra Workspace/Project đó. |
| System Administrator | Vai trò quản lý người dùng và cấu hình ở cấp hệ thống. |
| Project Manager | Vai trò quản lý Workspace, Project, thành viên và công việc. |
| Project Member | Vai trò thực hiện và cập nhật các công việc được phân công. |

### 1.4.3. Quy ước sử dụng trong tài liệu

* Các từ tiếng Anh chuyên ngành (Workspace, Task, Sprint, Kanban, Dashboard...) được giữ nguyên bản gốc xuyên suốt tài liệu, không dịch sang tiếng Việt, nhằm đảm bảo tính nhất quán với thuật ngữ sử dụng trong thiết kế và mã nguồn.
* Yêu cầu chức năng được đánh mã theo định dạng FR-[Mã phân hệ]-[Số thứ tự] (ví dụ: FR-AUTH-01, FR-AI-05), được quy định chi tiết tại Mục 9.1.
* Yêu cầu phi chức năng được đánh mã theo định dạng NFR-[Nhóm]-[Số thứ tự] (ví dụ: NFR-PERF-01).

## **1.5. Tài liệu tham khảo**

Loading....

# **2. MÔ TẢ TỔNG QUAN**

## **2.1. Bối cảnh và góc nhìn sản phẩm**

### 2.1.1. Bối cảnh phát sinh nhu cầu

Trong các nhóm phát triển phần mềm hiện nay, hoạt động quản lý dự án thường được thực hiện thông qua nhiều công cụ tách biệt: công cụ quản lý Task (Trello, Jira...), ứng dụng nhắn tin (Slack, Messenger, Zalo...), email và nền tảng họp trực tuyến (Google Meet, Zoom...). Việc phân tán thông tin trên nhiều nền tảng khác nhau dẫn đến một số vấn đề đã được xác định rõ trong quá trình phân tích hiện trạng:

* Người quản lý khó theo dõi toàn bộ tiến độ dự án khi thông tin nằm rải rác ở nhiều nơi.
* Nội dung trao đổi (chat, họp) và công việc thực tế không được liên kết chặt chẽ với nhau — một quyết định được đưa ra trong cuộc họp có thể không được cập nhật kịp thời vào công cụ quản lý Task.
* Việc tổng hợp tiến độ dự án phải thực hiện thủ công, tốn thời gian và dễ sai sót.
* Việc phân rã các yêu cầu nghiệp vụ lớn thành các Task/Subtask cụ thể phụ thuộc hoàn toàn vào thao tác thủ công của người quản lý.
* Nội dung cuộc họp và các công việc phát sinh sau cuộc họp thường không được ghi nhận và quản lý tập trung, dẫn đến thất thoát thông tin.

### 2.1.2. Góc nhìn sản phẩm (Product Perspective)

TnTask là một sản phẩm độc lập, mới hoàn toàn (standalone, greenfield product), không phải là phần mở rộng hay tích hợp thêm module vào một hệ thống đã tồn tại trước đó. Hệ thống được xây dựng như một nền tảng khép kín, tự cung cấp đầy đủ các chức năng quản lý dự án và cộng tác cốt lõi, đồng thời sử dụng một số dịch vụ bên ngoài (external services) thông qua các lớp tích hợp (integration layer) thay vì tự xây dựng lại từ đầu, cụ thể:

* Dịch vụ AI (Google Gemini / OpenAI API): cung cấp năng lực xử lý ngôn ngữ tự nhiên cho AI Assistant, thay vì tự huấn luyện mô hình.
* Dịch vụ họp trực tuyến (JaaS – Jitsi as a Service): cung cấp hạ tầng truyền tải video/audio nhiều người tham gia, thay vì tự xây dựng WebRTC/SFU/MCU.

Nói cách khác, TnTask đóng vai trò là lớp điều phối và quản lý nghiệp vụ (business orchestration layer), chịu trách nhiệm tổ chức dữ liệu Project/Task, quản lý người dùng, xử lý logic nghiệp vụ và kết nối các dịch vụ chuyên biệt bên ngoài lại với nhau trong một trải nghiệm thống nhất, thay vì tự xây dựng toàn bộ hạ tầng kỹ thuật chuyên sâu (AI Model, Media Server).

### 2.1.3. Vị trí của Chat và Meeting trong hệ thống

Khác với các công cụ quản lý dự án truyền thống — nơi chat/meeting (nếu có) chỉ đóng vai trò kênh trao đổi độc lập, tách rời khỏi dữ liệu quản lý công việc — trong TnTask, Chat và Meeting được xem là nguồn dữ liệu đầu vào trực tiếp cho AI Assistant. Cụ thể:

* Chat được nhóm tự xây dựng (không dùng thư viện/dịch vụ chat bên thứ ba) nhằm đảm bảo khả năng tích hợp sâu với AI Extraction Engine ngay trong luồng trao đổi thời gian thực.
* Meeting được tổ chức thông qua JaaS; sau khi cuộc họp kết thúc, Recording/Transcript được thu thập và đưa vào cùng pipeline AI Extraction như Chat.

Nhờ đó, góc nhìn sản phẩm của TnTask không chỉ là "công cụ quản lý Task có thêm chat/meeting", mà là một hệ thống trong đó các kênh trao đổi và hệ thống quản lý công việc được hợp nhất về mặt dữ liệu, thông qua lớp AI Assistant đóng vai trò cầu nối.

### 2.1.4. Sơ đồ góc nhìn tổng thể

Sơ đồ dưới đây minh họa mối quan hệ giữa TnTask và các thành phần/dịch vụ xung quanh:

![Sơ đồ góc nhìn tổng thể.drawio](data:image/png;base64...)

*Ghi chú: Project/Task, Chat, Meeting là dữ liệu nội bộ do TnTask quản lý.AI Provider và JaaS là dịch vụ bên ngoài, tích hợp qua Backend, không lộ khóa API ra Frontend.*

Sơ đồ trên minh họa TnTask đóng vai trò lớp điều phối trung tâm: nhận tương tác từ người dùng, quản lý dữ liệu nội bộ (Project/Task, Chat, Meeting), và giao tiếp với hai dịch vụ bên ngoài (AI Provider, JaaS) thông qua Backend — đúng với nguyên tắc đã nêu ở 2.1.2 rằng TnTask không tự xây AI Model hay hạ tầng video mà đóng vai trò điều phối.

## **2.2. Các chức năng của sản phẩm**

Mục này trình bày tổng quan các chức năng chính mà hệ thống TnTask cung cấp, được trình bày dưới dạng tóm lược nhằm giúp người đọc nắm được bức tranh tổng thể trước khi đi vào đặc tả chi tiết từng chức năng tại Mục 3. Các chức năng được nhóm theo 4 trụ cột đã giới thiệu tại Mục 1.3.4.

### 2.2.1. Nhóm chức năng Quản lý tổ chức và người dùng

* Đăng ký, đăng nhập, đăng xuất, quản lý thông tin cá nhân và mật khẩu.
* Phân quyền người dùng theo mô hình RBAC với 3 vai trò: System Administrator, Project Manager, Project Member.
* Tạo và quản lý Workspace; mời, loại bỏ và phân quyền thành viên trong Workspace.
* Tạo và quản lý Project trong phạm vi Workspace; thiết lập thông tin, thành viên và vai trò trong từng Project.

### 2.2.2. Nhóm chức năng Quản lý công việc

* Tạo, cấu hình, bắt đầu và kết thúc Sprint; theo dõi tiến độ và thống kê Task theo trạng thái trong Sprint.
* Tạo, xem, cập nhật, xóa Task và Subtask; phân công người thực hiện, thiết lập Priority, Deadline, trạng thái và mô tả chi tiết.
* Hiển thị và thao tác Task trên Kanban Board dạng kéo-thả, đồng bộ trạng thái thời gian thực giữa nhiều người dùng.
* Cung cấp chế độ xem Lịch biểu công việc (Calendar View) trực quan hóa các Task theo dòng thời gian hạn chót (Deadline), hỗ trợ lọc theo cá nhân và Sprint.
* Tìm kiếm và lọc Task/Project theo nhiều tiêu chí (trạng thái, người thực hiện, priority, sprint, deadline).

### 2.2.3. Nhóm chức năng Cộng tác

* Trao đổi thông tin qua Chat gắn với phạm vi Project/Task, hỗ trợ bình luận, trả lời, mention thành viên, chia sẻ file.
* Tạo, lên lịch và tổ chức cuộc họp trực tuyến tích hợp JaaS; mời thành viên, chia sẻ màn hình, ghi nhận lịch sử cuộc họp.
* Ghi nhận và lưu trữ Recording/Transcript sau khi cuộc họp kết thúc.

### 2.2.4. Nhóm chức năng Trợ lý trí tuệ nhân tạo

* Phân tích nội dung Chat (Chat Intelligence) để nhận diện yêu cầu, quyết định, action item, blocker, dependency và rủi ro.
* Phân tích Recording/Transcript cuộc họp (Meeting Intelligence) theo cùng cơ chế trích xuất như Chat.
* Đề xuất tạo Task, gán người thực hiện, thiết lập deadline/priority/dependency dựa trên kết quả trích xuất; người dùng xem xét, chỉnh sửa và xác nhận trước khi hệ thống ghi nhận chính thức.
* Liên kết ngược thông tin được AI trích xuất với nguồn gốc (tin nhắn Chat hoặc mốc thời gian trong Meeting) để đảm bảo khả năng truy vết.
* Hỗ trợ tổng hợp báo cáo tiến độ Project/Sprint dựa trên dữ liệu thực tế, có thể chỉnh sửa trước khi lưu.

### 2.2.5. Nhóm chức năng Giám sát và Quản trị

* Thông báo thời gian thực cho các sự kiện liên quan đến Task, Project, Mention, Comment và Deadline.
* Dashboard tổng quan tiến độ Project, thống kê Task theo trạng thái/priority/thành viên, theo dõi Sprint và Task quá hạn.
* Ghi nhận Activity Log cho các hoạt động quan trọng trong Project (tạo Task, phân công, thay đổi trạng thái...).
* Quản trị hệ thống: quản lý người dùng và cấu hình cấp hệ thống dành cho System Administrator.

### 2.2.6. Bảng tổng hợp chức năng theo vai trò người dùng

|  |  |  |  |
| --- | --- | --- | --- |
| Nhóm chức năng | System Admin | Project Manager | Project Member |
| Quản lý người dùng & hệ thống | ✓ | – | – |
| Quản lý Workspace/Project | – | ✓ | Chỉ xem |
| Quản lý Sprint/Task/Kanban | – | ✓ | Cập nhật Task được giao |
| Chat & Meeting | – | ✓ | ✓ |
| Xác nhận đề xuất AI | – | ✓ | – |
| Dashboard & báo cáo | – | ✓ | Chỉ xem giới hạn |

*Ghi chú: bảng trên mang tính tổng quan; quyền hạn chi tiết theo từng thao tác cụ thể được quy định tại Mục 7.1 (Quy tắc kiểm soát quyền truy cập).*

Đặc tả chi tiết về input/output, luồng xử lý và điều kiện của từng chức năng nêu trên được trình bày đầy đủ tại Mục 3 – Các chức năng và yêu cầu chức năng.

## **2.3. Các nhóm người dùng và đặc điểm**

Hệ thống TnTask phục vụ 3 nhóm người dùng chính, được phân biệt theo phạm vi quyền hạn và mục đích sử dụng hệ thống. Việc phân loại này là cơ sở cho thiết kế RBAC tại Mục 3.1 và các quy tắc kiểm soát truy cập tại Mục 7.1.

### 2.3.1. System Administrator

Mô tả: Là người chịu trách nhiệm vận hành và giám sát hệ thống ở cấp độ toàn cục, không tham gia trực tiếp vào hoạt động nghiệp vụ của từng Project.

Đặc điểm:

* Số lượng ít, thường là 1 hoặc một nhóm nhỏ trong phạm vi tiểu luận.
* Có kiến thức kỹ thuật, quen thuộc với việc quản trị hệ thống, tài khoản và cấu hình.
* Tần suất sử dụng thấp hơn so với Project Manager và Project Member, chủ yếu can thiệp khi có sự cố hoặc yêu cầu quản lý người dùng ở cấp hệ thống.

Phạm vi thao tác chính: Quản lý tài khoản người dùng toàn hệ thống (tạo, khóa, xóa), quản lý các thiết lập cấp hệ thống. Không có quyền thao tác trực tiếp vào dữ liệu nghiệp vụ bên trong một Project cụ thể trừ khi được cấp quyền bổ sung.

### 2.3.2. Project Manager (PM)

Mô tả: Là người chịu trách nhiệm tổ chức, điều phối và theo dõi tiến độ của một hoặc nhiều Project trong phạm vi Workspace mà họ quản lý. Đây là nhóm người dùng có tần suất tương tác cao nhất với các chức năng cốt lõi của hệ thống, đặc biệt là AI Assistant.

Đặc điểm:

* Có kiến thức về quản lý dự án phần mềm (Sprint, Task, phân công công việc), không nhất thiết có chuyên môn kỹ thuật sâu.
* Là người duy nhất có quyền xác nhận các đề xuất từ AI Assistant (tạo Task, cập nhật thuộc tính Task) trước khi được ghi nhận chính thức vào hệ thống , đây là điểm tương tác đặc thù, đòi hỏi giao diện xác nhận phải rõ ràng, dễ hiểu và không gây nhầm lẫn.
* Thường xuyên sử dụng Dashboard và báo cáo để theo dõi tình trạng dự án tổng thể.

Phạm vi thao tác chính: Tạo/quản lý Workspace và Project, quản lý thành viên và phân quyền trong phạm vi Project, quản lý Sprint và Task, xác nhận đề xuất AI, xem báo cáo và Dashboard, tổ chức cuộc họp.

### 2.3.3. Project Member

Mô tả: Là thành viên trực tiếp thực hiện các công việc được phân công trong Project, đồng thời tham gia trao đổi qua Chat và Meeting.

Đặc điểm:

* Nhóm người dùng đông đảo nhất trong hệ thống, tương tác chủ yếu với Kanban Board, Task được giao và Chat.
* Có thể không quan tâm đến các chức năng quản lý cấp Project (tạo Sprint, phân quyền...), chỉ tập trung vào công việc cá nhân.
* Là nguồn phát sinh dữ liệu chính cho AI Assistant thông qua hoạt động trao đổi trong Chat và phát biểu trong Meeting, nhưng không có quyền xác nhận đề xuất AI — quyền này thuộc về Project Manager.

Phạm vi thao tác chính: Xem thông tin Project mà mình là thành viên, cập nhật trạng thái/tiến độ Task được giao, bình luận và trao đổi trên Task, tham gia Chat và Meeting.

### 2.3.4. Bảng so sánh đặc điểm 3 nhóm người dùng

|  |  |  |  |
| --- | --- | --- | --- |
| Tiêu chí | System Administrator | Project Manager | Project Member |
| Phạm vi quản lý | Toàn hệ thống | Workspace/Project | Task được giao |
| Tần suất sử dụng | Thấp | Cao | Cao |
| Yêu cầu kỹ thuật | Có kiến thức kỹ thuật | Không bắt buộc | Không bắt buộc |
| Tương tác với AI Assistant | Không | Xác nhận đề xuất | Nguồn phát sinh dữ liệu |
| Chức năng chính sử dụng | Quản trị tài khoản | Sprint, Task, Dashboard, AI | Kanban, Chat, Meeting |

### 2.3.5. Đối tượng gián tiếp (không phải người dùng hệ thống)

Ngoài 3 nhóm trên, hệ thống còn tương tác gián tiếp với:

* Giảng viên hướng dẫn: không phải người dùng vận hành hệ thống, nhưng là đối tượng đánh giá sản phẩm theo quy trình nghiệm thu tại SOW Mục 5.2. Không có tài khoản hoặc quyền thao tác trong hệ thống.
* AI Provider và JaaS: không phải người dùng, mà là các hệ thống/dịch vụ bên ngoài mà TnTask giao tiếp thông qua API, được mô tả tại Mục 2.1.2 và Mục 4.4.

## **2.4. Môi trường vận hành**

Mục này mô tả môi trường phần cứng, phần mềm và hạ tầng mà hệ thống TnTask được vận hành, dựa trên định hướng triển khai đã xác định tại Project Charter & SOW.

### 2.4.1. Môi trường phía người dùng (Client-side)

Thiết bị truy cập: Máy tính cá nhân (Desktop/Laptop) chạy hệ điều hành Windows, macOS hoặc Linux. Hệ thống được thiết kế ưu tiên cho trình duyệt trên máy tính; khả năng hiển thị trên thiết bị di động (responsive) là mong muốn nhưng không phải yêu cầu bắt buộc trong phạm vi tiểu luận, do sản phẩm tập trung vào Web Application (theo giới hạn tại SOW Mục 2.2.5).

Trình duyệt hỗ trợ: Các trình duyệt phổ biến, cập nhật phiên bản gần đây, bao gồm Google Chrome, Mozilla Firefox, Microsoft Edge. Trình duyệt cần hỗ trợ các công nghệ nền tảng mà hệ thống sử dụng:

* WebSocket (cho Kanban, Chat, Notification thời gian thực).
* WebRTC (do JaaS/Jitsi yêu cầu để xử lý Audio/Video trong Meeting).
* LocalStorage/SessionStorage (lưu trạng thái phiên đăng nhập phía client, nếu áp dụng).
* Kết nối mạng: Yêu cầu kết nối Internet ổn định; băng thông đủ để hỗ trợ cập nhật thời gian thực qua WebSocket và truyền tải Audio/Video khi tham gia Meeting.

### 2.4.2. Môi trường phía máy chủ (Server-side)

| Thành phần | Công nghệ / Nền tảng | Vai trò |
| --- | --- | --- |
| Máy chủ | AWS EC2 (Ubuntu 24.04, t3.small 2GB RAM), vùng ap-southeast-1 | Chạy toàn bộ hệ thống bằng Docker Compose trên một máy ảo |
| HTTPS / tên miền | Caddy (tự lấy chứng chỉ Let's Encrypt) + tên miền DuckDNS | Kết thúc TLS, chuyển tiếp vào Nginx |
| Frontend Hosting | Nginx (trong container) | Phục vụ bản build ReactJS và reverse proxy `/api`, `/uploads`, WebSocket tới Backend, cùng một origin |
| Backend Runtime | Spring Boot (Java 21) trong container Docker | Chạy ứng dụng Backend |
| Cơ sở dữ liệu | PostgreSQL (container, volume riêng) | Lưu trữ dữ liệu nghiệp vụ chính |
| Caching | Redis (container) | Cache, rate limiting, dữ liệu tạm thời |
| Containerization | Docker, Docker Compose | Đóng gói và chạy Backend, Frontend, PostgreSQL, Redis, Caddy |
| Kho image | GitHub Container Registry (GHCR) | Lưu image Backend và Frontend để máy chủ chỉ cần `pull` |
| Source Control | GitHub | Lưu trữ mã nguồn, tích hợp CI/CD |

PostgreSQL và Redis chỉ nằm trong mạng nội bộ của Docker Compose, không mở cổng ra Internet. Chi tiết cấu hình và các bước triển khai nằm ở `docs/DEPLOY_RUNBOOK.md` và `docs/AWS_RESOURCES.md`; nội dung tại đây chỉ mô tả môi trường vận hành ở mức tổng quan phục vụ cho việc đặc tả yêu cầu. Phương án Vercel + Railway nêu tại SOW Mục 2.1.2 không còn là bắt buộc; kiến trúc trên thay thế để Frontend và Backend cùng một origin (không cần CORS, không mixed-content, WebSocket dùng `wss://`).

### 2.4.3. Môi trường dịch vụ bên ngoài (External Services)

| Dịch vụ | Nhà cung cấp dự kiến | Vai trò trong hệ thống |
| --- | --- | --- |
| AI Provider | Google Gemini API hoặc OpenAI API | Xử lý ngôn ngữ tự nhiên cho Chat Intelligence, Meeting Intelligence, AI Report |
| Video Conference | JaaS (Jitsi as a Service) | Hạ tầng truyền tải Audio/Video cho Meeting |

Các dịch vụ này được truy cập thông qua API/SDK, với thông tin xác thực (API Key) được quản lý riêng tại Backend, không được lộ ra môi trường Frontend (chi tiết tại Mục 3.2.7 của SOW và Mục 4.4 của tài liệu này).

### 2.4.4. Môi trường phát triển và kiểm thử

Trong quá trình phát triển, nhóm sử dụng môi trường local kết hợp Docker Compose để khởi chạy đồng thời Backend, PostgreSQL và Redis nhằm đảm bảo tính nhất quán giữa môi trường local và môi trường Cloud khi triển khai. Môi trường kiểm thử (testing/staging) sử dụng chung hạ tầng Cloud với môi trường trình diễn, do phạm vi tiểu luận không yêu cầu tách biệt nhiều môi trường (Development → Staging → Production) theo quy trình doanh nghiệp đầy đủ (theo giới hạn tại SOW Mục 2.2.4).

### 2.4.5. Giới hạn về quy mô vận hành

Phù hợp với SOW Mục 2.2.7, hệ thống được thiết kế và kiểm thử ở quy mô phù hợp với môi trường tiểu luận (số lượng người dùng đồng thời ở mức thử nghiệm/trình diễn), không đặt mục tiêu vận hành ở quy mô hàng nghìn hoặc hàng triệu người dùng đồng thời. Các bài toán tối ưu hạ tầng ở quy mô lớn (Distributed Cache, Message Queue, Database Sharding, Multi-Region Deployment) không thuộc phạm vi môi trường vận hành hiện tại.

# **2.5. Các ràng buộc về thiết kế và triển khai**

Mục này liệt kê các ràng buộc bắt buộc phải tuân thủ trong quá trình thiết kế và triển khai hệ thống, phát sinh từ định hướng kỹ thuật, giới hạn nguồn lực và các cam kết đã xác lập tại Project Charter & SOW.

## 2.5.1. Ràng buộc về kiến trúc

* Hệ thống bắt buộc áp dụng kiến trúc Modular Monolith, không triển khai theo mô hình Microservices/Kubernetes, nhằm phù hợp với nguồn lực 2 thành viên và thời gian thực hiện giới hạn (SOW Mục 2.2.1).
* Các module trong hệ thống (đặc biệt là module AI và module Meeting) phải được thiết kế theo hướng tách biệt rõ ràng về ranh giới nghiệp vụ (bounded context) ngay trong nội bộ Monolith, nhằm đảm bảo khả năng tách thành Microservices trong tương lai (định hướng khóa luận tốt nghiệp) mà không phải viết lại từ đầu.
* Không được tự xây dựng lại các thành phần hạ tầng đã bị loại khỏi phạm vi: hạ tầng truyền tải Audio/Video (SFU/MCU) và mô hình LLM riêng (SOW Mục 2.2.2, 2.2.3).

## **2.5.2. Ràng buộc về công nghệ bắt buộc sử dụng**

|  |  |
| --- | --- |
| Thành phần | Công nghệ bắt buộc |
| Frontend | TypeScript, ReactJS, Vite, TailwindCSS, React Query, Axios |
| Giao tiếp thời gian thực | WebSocket |
| Backend | Java, Spring Boot, Spring Security |
| Xác thực | JWT (JSON Web Token) |
| Truy cập dữ liệu | JPA/Hibernate |
| Tài liệu API | Swagger/OpenAPI |
| Cơ sở dữ liệu chính | PostgreSQL |
| Caching | Redis |
| AI | Gemini API hoặc OpenAI API (gọi qua Backend) |
| Video Conference | JaaS (Jitsi as a Service) |
| Đóng gói | Docker |
| Triển khai | Docker Compose trên một máy ảo Linux (AWS EC2): Nginx, Backend, PostgreSQL, Redis, Caddy (HTTPS) |

Việc thay đổi công nghệ khác với danh sách trên (nếu phát sinh trong quá trình phát triển) phải tuân theo quy trình Quản lý thay đổi được quy định tại SOW.

## **2.5.3. Ràng buộc về bảo mật**

* Mật khẩu người dùng phải được băm bằng thuật toán an toàn (BCrypt hoặc Argon2), không được sử dụng SHA-256 thuần hoặc các thuật toán băm không có salt.
* Toàn bộ thông tin nhạy cảm (API Key của AI Provider, JaaS, thông tin kết nối cơ sở dữ liệu...) phải được lưu trữ dưới dạng biến môi trường (Environment Variables), không được hard-code trong mã nguồn hoặc lưu trong repository.
* API Key của các dịch vụ bên ngoài (AI Provider, JaaS) chỉ được sử dụng ở phía Backend, không được truyền hoặc lộ ra phía Frontend dưới bất kỳ hình thức nào.
* Toàn bộ giao tiếp giữa Client và Server phải được mã hóa qua HTTPS/TLS.
* Phải áp dụng cơ chế kiểm soát truy cập RBAC hai tầng (Workspace/Project) kết hợp kiểm tra quyền theo từng resource cụ thể, nhằm ngăn chặn truy cập chéo dữ liệu giữa các Project khác nhau.

## **2.5.4. Ràng buộc liên quan đến AI**

* Mọi đề xuất do AI sinh ra (tạo Task, cập nhật thuộc tính...) không được tự động ghi nhận vào hệ thống; phải có bước xác nhận của Project Manager trước khi thay đổi được áp dụng chính thức (nguyên tắc Human-in-the-loop, chi tiết tại Mục 7.7).
* Kết quả trả về từ AI Provider phải được kiểm tra, xác thực định dạng (ví dụ: đúng cấu trúc JSON đã quy định) trước khi hiển thị cho người dùng hoặc lưu vào hệ thống, nhằm tránh lỗi phát sinh từ output không đúng định dạng của mô hình ngôn ngữ.
* Dữ liệu gửi đến AI Provider (nội dung Chat, Transcript cuộc họp) phải được kiểm soát về phạm vi — chỉ gửi dữ liệu trong phạm vi Project mà request có quyền truy cập, không gửi kèm dữ liệu của Project khác.
* Việc tích hợp AI Provider phải được thiết kế theo hướng có thể thay đổi nhà cung cấp (Gemini ↔ OpenAI) mà không ảnh hưởng đến logic nghiệp vụ xử lý kết quả, thông qua việc tách lớp giao tiếp AI thành module riêng.

## **2.5.5. Ràng buộc về nguồn lực và thời gian**

* Dự án được thực hiện bởi nhóm 2 thành viên trong khoảng thời gian 15 tuần theo kế hoạch tại SOW Mục 4, do đó thiết kế hệ thống phải ưu tiên tính khả thi khi triển khai trong thời gian giới hạn, tránh các giải pháp kỹ thuật phức tạp không cần thiết so với quy mô đồ án.
* Việc quyết định thứ tự ưu tiên phát triển các phân hệ (nếu phát sinh rủi ro tiến độ) phải tuân theo phương án cắt giảm đã xác định trước tại SOW Mục 7 (ưu tiên giữ lại các phân hệ lõi: Auth, Workspace/Project, Sprint/Task/Kanban; các phân hệ có thể cắt giảm gồm AI Report, Activity Log, Meeting).

## **2.5.6. Ràng buộc về khả năng bàn giao và trình bày**

* Hệ thống phải có khả năng triển khai và truy cập được qua Internet tại thời điểm bảo vệ đồ án (không chỉ chạy được ở môi trường local), nhằm phục vụ việc trình diễn trực tiếp cho giảng viên.
* Mã nguồn phải được tổ chức rõ ràng, có tài liệu đi kèm (README, hướng dẫn cài đặt) để phục vụ việc đánh giá và khả năng kế thừa cho định hướng khóa luận tốt nghiệp sau này.

# **2.6. Các giả định và phụ thuộc**

Mục này phân biệt rõ hai loại yếu tố có thể ảnh hưởng đến tính đúng đắn của các yêu cầu trong tài liệu này: giả định (assumption) — những điều được mặc định là đúng mà không có sự kiểm chứng chắc chắn tại thời điểm viết SRS, và phụ thuộc (dependency) — những yếu tố bên ngoài mà hệ thống cần dựa vào để hoạt động đúng như đặc tả. Việc phân định rõ ràng này quan trọng vì nếu một giả định sai, các yêu cầu liên quan trong Mục 3–7 có thể cần điều chỉnh; nếu một phụ thuộc không được đáp ứng, hệ thống có thể không vận hành được dù thiết kế đúng.

## **2.6.1. Các giả định (Assumptions)**

### Giả định về người dùng và ngữ cảnh sử dụng:

* Người dùng hệ thống có kiến thức cơ bản về sử dụng phần mềm Web thông thường (trình duyệt, thao tác kéo-thả, biểu mẫu), không cần đào tạo chuyên sâu.
* Người dùng truy cập hệ thống với thiết bị có kết nối Internet ổn định; hệ thống không được thiết kế để hoạt động ổn định trong điều kiện mạng chập chờn hoặc offline.
* Nội dung trao đổi trong Chat và Meeting chủ yếu bằng ngôn ngữ mà AI Provider được lựa chọn (Gemini/OpenAI) có khả năng xử lý tốt — cụ thể là tiếng Việt và tiếng Anh. Nếu người dùng trao đổi bằng ngôn ngữ khác, chất lượng trích xuất của AI Assistant có thể suy giảm mà không được đảm bảo trong phạm vi đặc tả này.
* Số lượng thành viên trong một Project và khối lượng tin nhắn Chat/thời lượng Meeting nằm trong giới hạn hợp lý cho môi trường thử nghiệm/trình diễn (không phải quy mô doanh nghiệp lớn), phù hợp với giới hạn giới thiệu tại Mục 2.4.5.

### Giả định về hành vi nghiệp vụ:

* Project Manager là người có trách nhiệm và đủ hiểu biết về nghiệp vụ để đưa ra quyết định xác nhận/từ chối các đề xuất của AI Assistant một cách hợp lý; hệ thống không chịu trách nhiệm kiểm tra tính đúng đắn nghiệp vụ của quyết định xác nhận đó.
* Các thông tin trao đổi trong Chat và Meeting được giả định là có liên quan đến hoạt động của Project (không lạm dụng cho mục đích trò chuyện ngoài phạm vi công việc ở mức độ ảnh hưởng nghiêm trọng đến chất lượng trích xuất của AI).
* Việc phân rã Task từ đề xuất AI được giả định là có thể chỉnh sửa bởi Project Manager trước khi xác nhận; AI không cần đạt độ chính xác tuyệt đối ngay từ lần trích xuất đầu tiên.

### Giả định về công nghệ và tích hợp:

* Các API bên ngoài (Gemini/OpenAI, JaaS) được giả định duy trì tính sẵn sàng (availability) ở mức chấp nhận được trong suốt thời gian phát triển và trình diễn dự án; hệ thống không tự triển khai giải pháp dự phòng (fallback) sang một AI Provider hoặc nền tảng Meeting khác nếu dịch vụ chính gặp sự cố kéo dài.
* Gói dịch vụ JaaS được sử dụng ở mức miễn phí hoặc mức cơ bản được giả định là đủ đáp ứng nhu cầu về số lượng cuộc họp và số người tham gia trong phạm vi trình diễn đồ án.
* Chi phí sử dụng API của AI Provider (tính theo lượng token xử lý) được giả định nằm trong ngân sách miễn phí hoặc mức chi phí thấp mà nhóm có thể tự chi trả trong suốt thời gian thực hiện đồ án.

### Giả định về nguồn lực thực hiện:

* Nhóm phát triển gồm 2 thành viên được giả định duy trì đủ thời gian và năng lực kỹ thuật cần thiết trong suốt 15 tuần thực hiện; SRS này không tính đến rủi ro thiếu hụt nhân sự giữa chừng.
* Cả 2 thành viên được giả định có khả năng đảm nhiệm đồng thời vai trò Dev và BA/QA như đã xác định tại SOW, không có sự phân công lại vai trò đáng kể trong quá trình thực hiện.

## **2.6.2. Các phụ thuộc (Dependencies)**

### Phụ thuộc vào dịch vụ AI Provider:

* Toàn bộ chức năng của AI Assistant (Chat Intelligence, Meeting Intelligence, AI Report) phụ thuộc hoàn toàn vào tính khả dụng và chất lượng phản hồi của API bên ngoài (Gemini hoặc OpenAI). Nếu dịch vụ này gián đoạn, ngừng cung cấp miễn phí, hoặc thay đổi chính sách sử dụng, các chức năng AI sẽ không hoạt động được cho đến khi có điều chỉnh kỹ thuật tương ứng.
* Chất lượng và độ chính xác của kết quả trích xuất (Requirement, Decision, Action Item, Blocker, Dependency, Risk) phụ thuộc vào năng lực xử lý ngôn ngữ tự nhiên của mô hình LLM được chọn — đây là yếu tố nằm ngoài khả năng kiểm soát trực tiếp của nhóm phát triển.
* Giới hạn về rate limit và độ dài context (token limit) của AI Provider ảnh hưởng trực tiếp đến khả năng xử lý các đoạn hội thoại Chat dài hoặc Transcript cuộc họp dài — đây là ràng buộc kỹ thuật phải được tính đến khi thiết kế cơ chế gửi dữ liệu cho AI (chia nhỏ, tóm tắt trước khi gửi...).

### Phụ thuộc vào JaaS (Jitsi as a Service):

* Toàn bộ chức năng Meeting (tổ chức cuộc họp, chia sẻ màn hình, ghi âm) phụ thuộc hoàn toàn vào tính khả dụng của nền tảng JaaS; hệ thống không có khả năng tổ chức cuộc họp nếu không có kết nối đến dịch vụ này.
* Khả năng lấy Recording/Transcript sau cuộc họp phụ thuộc vào việc gói dịch vụ JaaS đang sử dụng có hỗ trợ tính năng ghi âm và/hoặc chuyển giọng nói thành văn bản (Speech-to-Text) hay không. Đây là điểm cần xác minh kỹ thuật sớm trong giai đoạn phân tích/thiết kế (đã được ghi nhận là rủi ro kỹ thuật tại Mục cập nhật SOW liên quan đến Meeting Intelligence) — nếu JaaS không hỗ trợ sẵn, hệ thống sẽ phụ thuộc thêm vào một dịch vụ Speech-to-Text bên thứ ba (ví dụ Whisper API), kéo theo một phụ thuộc bổ sung cần được bổ sung vào tài liệu này khi được xác nhận.

### Phụ thuộc vào hạ tầng triển khai:

* Khả năng vận hành của hệ thống trong môi trường thử nghiệm/trình diễn phụ thuộc vào tính sẵn sàng của máy ảo AWS EC2 và hạn mức credit của tài khoản AWS (hết hạn khoảng tháng 7/2027), dịch vụ tên miền DuckDNS và Let's Encrypt; nếu các dịch vụ này thay đổi chính sách hoặc credit hết, có thể ảnh hưởng đến khả năng truy cập hệ thống khi bảo vệ.
* Chức năng thời gian thực (Kanban, Chat, Notification) phụ thuộc vào việc hạ tầng Backend hỗ trợ duy trì kết nối WebSocket ổn định; một số nền tảng Hosting miễn phí có giới hạn về số lượng kết nối đồng thời hoặc thời gian giữ kết nối, cần được kiểm tra trước khi triển khai chính thức.

### Phụ thuộc lẫn nhau giữa các phân hệ nội bộ:

* Chức năng AI Assistant (3.9) phụ thuộc vào dữ liệu đầu vào từ phân hệ Chat (3.7) và phân hệ Meeting (3.8); nếu hai phân hệ này bị trì hoãn hoặc thu hẹp phạm vi (theo phương án cắt giảm tại SOW Mục 7), chức năng AI Assistant tương ứng (Chat Intelligence, Meeting Intelligence) sẽ không có dữ liệu để hoạt động.
* Dashboard và Báo cáo (3.11) phụ thuộc vào dữ liệu đã được ghi nhận từ các phân hệ Task/Sprint (3.4, 3.5); độ chính xác của báo cáo phụ thuộc trực tiếp vào việc dữ liệu Task được cập nhật đầy đủ và kịp thời bởi người dùng.
* Notification (3.10) phụ thuộc vào các sự kiện phát sinh từ hầu hết các phân hệ khác (Task, Comment, Mention, Deadline...); cần đảm bảo cơ chế phát sự kiện (event) được thiết kế nhất quán xuyên suốt hệ thống để Notification hoạt động đầy đủ.

## **2.6.3. Ghi chú về việc theo dõi giả định và phụ thuộc**

Vì đây là tài liệu SRS phục vụ đồ án có thời gian thực hiện xác định, một số giả định ở trên (đặc biệt là khả năng JaaS hỗ trợ Recording/Transcript) cần được xác minh sớm trong giai đoạn phân tích/thiết kế (Tuần 2–3 theo WBS tại SOW). Nếu kết quả xác minh khác với giả định đã nêu, tài liệu SRS cần được cập nhật tương ứng, đồng thời có thể ảnh hưởng đến đặc tả chi tiết tại Mục 3.9.3 (AI phân tích cuộc họp) và Mục 4.4 (Các dịch vụ bên ngoài).

# **3. CÁC CHỨC NĂNG VÀ YÊU CẦU CHỨC NĂNG**

## **3.1. Xác thực và quản lý người dùng (Authentication & User Management)**

3.1.1. Mô tả tổng quan

Phân hệ này chịu trách nhiệm quản lý danh tính người dùng trong hệ thống, bao gồm việc đăng ký, xác thực đăng nhập, quản lý thông tin cá nhân và làm nền tảng cho cơ chế phân quyền RBAC được áp dụng xuyên suốt các phân hệ khác. Đây là phân hệ nền tảng — mọi chức năng khác trong hệ thống đều yêu cầu người dùng đã được xác thực (trừ các trang công khai như Đăng nhập/Đăng ký).

3.1.2. Danh sách yêu cầu chức năng

**FR-AUTH-01: Đăng ký tài khoản**

* Mô tả: Người dùng mới có thể tạo tài khoản bằng email và mật khẩu.
* Đầu vào: Họ tên, Email, Mật khẩu, Xác nhận mật khẩu.
* Xử lý: Hệ thống kiểm tra định dạng email hợp lệ, email chưa tồn tại trong hệ thống, mật khẩu đạt độ phức tạp tối thiểu (theo quy tắc tại 7.1), mật khẩu và xác nhận mật khẩu trùng khớp. Mật khẩu được băm bằng BCrypt/Argon2 trước khi lưu trữ (theo ràng buộc 2.5.3).
* Đầu ra: Tài khoản được tạo với trạng thái mặc định; hệ thống gửi email xác thực (nếu áp dụng cơ chế xác thực email) hoặc kích hoạt tài khoản ngay.
* Ngoại lệ: Email đã tồn tại → thông báo lỗi; mật khẩu không đạt yêu cầu → thông báo lỗi cụ thể theo từng điều kiện chưa đạt.

**FR-AUTH-02: Xác thực email (nếu áp dụng)**

* Mô tả: Người dùng xác thực địa chỉ email thông qua liên kết được gửi qua email sau khi đăng ký.
* Đầu vào: Token xác thực từ liên kết email.
* Xử lý: Hệ thống kiểm tra tính hợp lệ và thời hạn của token.
* Đầu ra: Tài khoản chuyển trạng thái đã xác thực, cho phép đăng nhập.

**FR-AUTH-03: Đăng nhập**

* Mô tả: Người dùng đã có tài khoản đăng nhập vào hệ thống bằng email và mật khẩu.
* Đầu vào: Email, Mật khẩu.
* Xử lý: Hệ thống xác thực thông tin đăng nhập, kiểm tra trạng thái tài khoản (đã xác thực, chưa bị khóa). Nếu hợp lệ, hệ thống sinh JWT Access Token và Refresh Token.
* Đầu ra: Access Token, Refresh Token, thông tin cơ bản của người dùng (id, họ tên, avatar, danh sách Workspace).
* Ngoại lệ: Sai email/mật khẩu → thông báo lỗi chung (không tiết lộ email có tồn tại hay không, nhằm tránh dò quét tài khoản); tài khoản bị khóa → thông báo tương ứng.

**FR-AUTH-04: Làm mới phiên đăng nhập (Refresh Token)**

* Mô tả: Hệ thống cấp lại Access Token mới khi Access Token hiện tại hết hạn, dựa trên Refresh Token còn hiệu lực, giúp người dùng không phải đăng nhập lại liên tục.
* Đầu vào: Refresh Token.
* Xử lý: Kiểm tra tính hợp lệ và thời hạn của Refresh Token.
* Đầu ra: Access Token mới. Nếu Refresh Token hết hạn/không hợp lệ → yêu cầu đăng nhập lại.

**FR-AUTH-05: Đăng xuất**

* Mô tả: Người dùng kết thúc phiên làm việc hiện tại.
* Xử lý: Hệ thống vô hiệu hóa Refresh Token hiện tại (thu hồi phía server) và xóa token phía client.

**FR-AUTH-06: Quên mật khẩu / Đặt lại mật khẩu**

* Mô tả: Người dùng quên mật khẩu có thể yêu cầu đặt lại thông qua email.
* Đầu vào: Email đăng ký.
* Xử lý: Hệ thống gửi liên kết đặt lại mật khẩu có thời hạn sử dụng giới hạn (ví dụ 15–30 phút) đến email đã đăng ký.
* Đầu ra: Người dùng truy cập liên kết, nhập mật khẩu mới, hệ thống cập nhật mật khẩu đã băm.
* Ngoại lệ: Liên kết hết hạn hoặc đã qua sử dụng → yêu cầu gửi lại.

**FR-AUTH-07: Xem và cập nhật thông tin cá nhân**

* Mô tả: Người dùng xem và chỉnh sửa thông tin hồ sơ cá nhân.
* Đầu vào: Họ tên, Avatar, các thông tin cá nhân khác (không bao gồm email — xem FR-AUTH-09).
* Đầu ra: Thông tin hồ sơ được cập nhật, phản ánh ngay trên giao diện (bao gồm cả những nơi hiển thị thông tin người dùng như Task Assignee, Chat, Comment).

**FR-AUTH-08: Đổi mật khẩu**

* Mô tả: Người dùng đã đăng nhập tự thay đổi mật khẩu.
* Đầu vào: Mật khẩu hiện tại, Mật khẩu mới, Xác nhận mật khẩu mới.
* Xử lý: Xác thực mật khẩu hiện tại trước khi cho phép đổi; áp dụng cùng quy tắc độ phức tạp mật khẩu như FR-AUTH-01.
* Đầu ra: Mật khẩu được cập nhật; các phiên đăng nhập khác (nếu có) nên được thu hồi để đảm bảo an toàn.

**FR-AUTH-09: Thay đổi email đăng nhập (tùy chọn mở rộng)**

* Mô tả: Người dùng có thể yêu cầu thay đổi email gắn với tài khoản.
* Xử lý: Yêu cầu xác thực qua email mới trước khi áp dụng thay đổi chính thức, nhằm tránh chiếm đoạt tài khoản.

*Ghi chú: đây là chức năng có thể cân nhắc cắt giảm nếu ảnh hưởng đến tiến độ, không thuộc nhóm lõi bắt buộc.*

**FR-AUTH-10: Phân quyền theo vai trò (RBAC)**

* Mô tả: Hệ thống xác định và kiểm soát quyền thao tác của người dùng dựa trên vai trò được gán, theo mô hình RBAC hai tầng:
* Tầng hệ thống: vai trò System Administrator, được gán ở cấp toàn hệ thống.
* Tầng Workspace/Project: vai trò Project Manager hoặc Project Member, được gán theo từng Workspace/Project cụ thể — nghĩa là một người dùng có thể là Project Manager ở Project A nhưng chỉ là Project Member ở Project B.
* Xử lý: Mỗi request đến các API yêu cầu quyền hạn phải được kiểm tra vai trò tương ứng với phạm vi Workspace/Project của resource đang thao tác, không chỉ dựa trên vai trò toàn cục của người dùng.
* Đầu ra: Cho phép hoặc từ chối thao tác (HTTP 403) kèm thông báo không đủ quyền.

*Đặc tả chi tiết về ma trận quyền theo từng vai trò được trình bày tại Mục 7.1.*

**FR-AUTH-11: Quản lý danh sách người dùng (dành cho System Administrator)**

* Mô tả: System Administrator xem danh sách toàn bộ người dùng trong hệ thống (kèm chi tiết danh mục Workspace/Project tham gia và vai trò tương ứng ở chế độ Chỉ đọc theo FR-ADMIN-01), khóa/mở khóa hoặc xóa tài khoản khi cần thiết.
* Đầu vào: Bộ lọc (theo trạng thái, thời gian tạo...).
* Đầu ra: Danh sách người dùng kèm trạng thái; thao tác khóa/mở khóa/xóa được ghi nhận vào Activity Log (liên kết Mục 3.13).

3.1.3. Luồng xử lý chính — Đăng nhập và xác thực token

![Luồng xử lý chính — Đăng nhập và xác thực token](data:image/png;base64...)

3.1.4. Ràng buộc và lưu ý bổ sung

* Toàn bộ mật khẩu bắt buộc băm bằng BCrypt hoặc Argon2 trước khi lưu, theo ràng buộc đã nêu tại Mục 2.5.3 — mục này không lặp lại chi tiết kỹ thuật mà chỉ tham chiếu.
* Access Token nên có thời gian sống ngắn (ví dụ 15–60 phút), Refresh Token có thời gian sống dài hơn (ví dụ 7 ngày) — thông số cụ thể sẽ được quyết định ở giai đoạn thiết kế, không cố định cứng trong SRS.
* Vai trò RBAC được gán tại thời điểm mời thành viên vào Workspace/Project (liên kết Mục 3.2, 3.3), không phải gán độc lập trong phân hệ này — phân hệ 3.1 chỉ định nghĩa cơ chế xác thực và kiểm tra quyền, còn việc gán vai trò cụ thể theo từng Workspace/Project được đặc tả tại 3.2 và 3.3.
* Quy tắc chi tiết về kiểm soát truy cập (ai được làm gì trên resource nào) được tách riêng và trình bày đầy đủ tại Mục 7.1, tránh trùng lặp nội dung giữa Mục 3.1 và Mục 7.1.

## **3.2. Quản lý không gian làm việc (Workspace Management)**

3.2.1. Mô tả tổng quan

Workspace là đơn vị tổ chức cấp cao nhất trong hệ thống (theo cấu trúc phân cấp Workspace → Project → Sprint → Task → Subtask đã giới thiệu tại Mục 1.3.3), đại diện cho một nhóm/tổ chức, chứa nhiều Project bên trong. Phân hệ này chịu trách nhiệm quản lý vòng đời của Workspace và thành viên trong phạm vi Workspace — là bước đầu tiên người dùng thực hiện sau khi đăng nhập để bắt đầu sử dụng các chức năng quản lý dự án.

3.2.2. Danh sách yêu cầu chức năng

**FR-WS-01: Tạo Workspace**

* Mô tả: Người dùng đã đăng nhập tạo một Workspace mới; người tạo tự động trở thành Workspace Owner (đồng thời mang vai trò Project Manager trong phạm vi Workspace này).
* Đầu vào: Tên Workspace, Mô tả (tùy chọn), Ảnh đại diện Workspace (tùy chọn).
* Xử lý: Hệ thống kiểm tra tên Workspace không được để trống; khởi tạo Workspace với người tạo là chủ sở hữu duy nhất ban đầu.
* Đầu ra: Workspace mới được tạo, hiển thị trong danh sách Workspace của người dùng.

**FR-WS-02: Xem danh sách Workspace**

* Mô tả: Người dùng xem danh sách các Workspace mà mình là thành viên.
* Đầu ra: Danh sách Workspace kèm thông tin cơ bản (tên, số lượng Project, vai trò của người dùng trong từng Workspace).

**FR-WS-03: Xem chi tiết Workspace**

* Mô tả: Xem thông tin chi tiết một Workspace cụ thể, bao gồm danh sách Project và danh sách thành viên.
* Điều kiện: Người dùng phải là thành viên của Workspace đó (theo quy tắc tại Mục 7.2).

**FR-WS-04: Cập nhật thông tin Workspace**

* Mô tả: Chỉnh sửa tên, mô tả, ảnh đại diện của Workspace.
* Điều kiện: Chỉ Workspace Owner hoặc Project Manager có quyền trong phạm vi Workspace mới được thực hiện (chi tiết ma trận quyền tại 7.1).

**FR-WS-05: Xóa Workspace**

* Mô tả: Xóa vĩnh viễn một Workspace cùng toàn bộ dữ liệu liên quan (Project, Sprint, Task, Chat, Meeting...).
* Điều kiện: Chỉ Workspace Owner được thực hiện; hệ thống phải hiển thị cảnh báo xác nhận rõ ràng trước khi xóa do đây là thao tác không thể hoàn tác (irreversible).
* Xử lý: Có thể áp dụng cơ chế xóa mềm (soft delete) trong một khoảng thời gian trước khi xóa vĩnh viễn, tùy quyết định thiết kế ở giai đoạn sau — nếu áp dụng, cần nêu rõ tại Mục 6.4/7.2.

**FR-WS-06: Mời thành viên vào Workspace**

* Mô tả: Workspace Owner/Project Manager mời người dùng khác tham gia Workspace.
* Đầu vào: Email hoặc danh sách người dùng cần mời, vai trò dự kiến gán (Project Manager hoặc Project Member).
* Xử lý: Nếu email đã có tài khoản trong hệ thống → gửi lời mời (thông báo trong hệ thống và/hoặc email); nếu email chưa có tài khoản → gửi lời mời kèm liên kết đăng ký.
* Đầu ra: Lời mời ở trạng thái "Đang chờ" cho đến khi người được mời chấp nhận.

**FR-WS-07: Chấp nhận / Từ chối lời mời tham gia Workspace**

* Mô tả: Người được mời xem và phản hồi lời mời.
* Đầu ra: Nếu chấp nhận → người dùng trở thành thành viên chính thức với vai trò đã được gán; nếu từ chối → lời mời bị hủy.

**FR-WS-08: Quản lý danh sách thành viên Workspace**

* Mô tả: Xem danh sách thành viên hiện có trong Workspace kèm vai trò tương ứng.
* Đầu ra: Danh sách thành viên, vai trò, trạng thái (đang hoạt động/đã rời).

**FR-WS-09: Thay đổi vai trò thành viên trong Workspace**

* Mô tả: Workspace Owner thay đổi vai trò của một thành viên (ví dụ nâng từ Project Member lên Project Manager).
* Điều kiện: Không thể tự hạ quyền hoặc xóa vai trò của chính Workspace Owner nếu đó là Owner duy nhất, nhằm tránh Workspace rơi vào trạng thái không ai có quyền quản lý (chi tiết quy tắc tại 7.2).

**FR-WS-10: Loại bỏ thành viên khỏi Workspace**

* Mô tả: Workspace Owner/Project Manager loại một thành viên ra khỏi Workspace.
* Xử lý: Thành viên bị loại mất quyền truy cập vào toàn bộ Project thuộc Workspace đó; các Task đang được gán cho thành viên này cần được xử lý theo quy tắc tại Mục 7.2 (ví dụ: giữ nguyên lịch sử nhưng đánh dấu cần phân công lại).

**FR-WS-11: Rời khỏi Workspace**

* Mô tả: Thành viên tự nguyện rời khỏi một Workspace mà mình đang tham gia.
* Điều kiện: Workspace Owner không thể tự rời khỏi Workspace nếu chưa chuyển quyền sở hữu cho người khác (tránh Workspace không có chủ sở hữu).

3.2.3. Bảng quyền hạn theo vai trò (tóm tắt)

|  |  |  |  |
| --- | --- | --- | --- |
| Chức năng | Workspace Owner | Project Manager (khác) | Project Member |
| Tạo/Xóa Workspace | ✓ | – | – |
| Cập nhật thông tin Workspace | ✓ | ✓ | – |
| Mời/Loại bỏ thành viên | ✓ | ✓ | – |
| Thay đổi vai trò thành viên | ✓ | Giới hạn\* | – |
| Xem thông tin Workspace | ✓ | ✓ | ✓ |

*Ghi chú: quyền hạn chi tiết và các trường hợp ngoại lệ (ví dụ Project Manager có được thay đổi vai trò của Project Manager khác hay không) được quy định đầy đủ tại Mục 7.1 và 7.2, bảng trên chỉ mang tính tóm lược.*

3.2.4. Lưu ý và các trường hợp đặc biệt cần làm rõ ở giai đoạn thiết kế

* Một người dùng có thể là thành viên của nhiều Workspace cùng lúc, với vai trò độc lập ở từng Workspace — cần đảm bảo giao diện chọn Workspace hiện tại (Workspace Switcher) rõ ràng để tránh nhầm lẫn ngữ cảnh khi thao tác.
* Việc xóa Workspace ảnh hưởng dây chuyền đến toàn bộ Project, Sprint, Task, Chat, Meeting, dữ liệu AI đã trích xuất bên trong — cần được đặc tả rõ về mức độ xóa cứng (hard delete) hay xóa mềm (soft delete) tại Mục 6.4, tránh mất dữ liệu ngoài ý muốn.
* Trường hợp Workspace chỉ còn duy nhất 1 thành viên (sau khi những người khác rời/bị loại) — cần xác định rõ hành vi mong đợi (Workspace vẫn tồn tại với 1 thành viên, hay có cảnh báo đặc biệt) ở Mục 7.2.

## **3.3. Quản lý dự án (Project Management)**

3.3.1. Mô tả tổng quan

Project là đơn vị tổ chức công việc cụ thể, tồn tại bên trong một Workspace (theo cấu trúc Workspace → Project → Sprint → Task → Subtask). Mỗi Project có phạm vi thành viên, dữ liệu (Sprint, Task, Chat, Meeting, dữ liệu AI trích xuất) độc lập với các Project khác trong cùng Workspace — đây là ranh giới quan trọng nhất cho việc kiểm soát truy cập chéo dữ liệu (đã nêu tại ràng buộc bảo mật Mục 2.5.3).

3.3.2. Danh sách yêu cầu chức năng

**FR-PRJ-01: Tạo Project**

* Mô tả: Project Manager tạo một Project mới trong phạm vi Workspace mà mình có quyền.
* Đầu vào: Tên Project, Mô tả, Ngày bắt đầu, Ngày kết thúc dự kiến (tùy chọn), Workspace chứa Project.
* Xử lý: Người tạo tự động trở thành Project Manager của Project này (không kế thừa tự động vai trò từ Workspace, ngoại trừ Workspace Owner — xem 3.3.6).
* Đầu ra: Project mới được tạo, ở trạng thái mặc định (ví dụ "Đang hoạt động").

**FR-PRJ-02: Xem danh sách Project**

* Mô tả: Xem danh sách các Project mà người dùng là thành viên, trong phạm vi một Workspace hoặc trên toàn bộ các Workspace mình tham gia.
* Đầu ra: Danh sách Project kèm thông tin tóm tắt (tên, tiến độ, số lượng Task, Sprint hiện tại, vai trò của người dùng trong Project).

**FR-PRJ-03: Xem chi tiết Project**

* Mô tả: Xem thông tin tổng quan của một Project, bao gồm danh sách Sprint, thành viên, và liên kết đến Kanban Board, Chat, Dashboard của Project đó.
* Điều kiện: Người dùng phải là thành viên của Project (theo quy tắc 7.3).

**FR-PRJ-04: Cập nhật thông tin Project**

* Mô tả: Chỉnh sửa tên, mô tả, thời gian dự kiến, trạng thái của Project.
* Điều kiện: Chỉ Project Manager của Project đó (hoặc Workspace Owner) được thực hiện.

**FR-PRJ-05: Lưu trữ / Đóng Project (Archive)**

* Mô tả: Đánh dấu một Project đã hoàn thành hoặc tạm dừng, chuyển sang trạng thái lưu trữ, không hiển thị trong danh sách hoạt động chính nhưng dữ liệu vẫn được giữ lại để tra cứu.
* Đầu ra: Project chuyển trạng thái "Đã lưu trữ"; các thao tác tạo mới (Sprint, Task) trên Project này bị hạn chế, nhưng vẫn xem được lịch sử.

**FR-PRJ-06: Xóa Project**

* Mô tả: Xóa vĩnh viễn một Project cùng toàn bộ dữ liệu liên quan (Sprint, Task, Chat, Meeting, dữ liệu AI đã trích xuất trong phạm vi Project).
* Điều kiện: Chỉ Project Manager của Project đó hoặc Workspace Owner; yêu cầu xác nhận rõ ràng do là thao tác không thể hoàn tác.

**FR-PRJ-07: Mời / Thêm thành viên vào Project**

* Mô tả: Thêm thành viên vào Project, chọn từ danh sách thành viên hiện có của Workspace (không mời trực tiếp người ngoài Workspace — người dùng phải là thành viên Workspace trước, theo cấu trúc phân cấp tại 1.3.3).
* Đầu vào: Danh sách người dùng (thuộc Workspace), vai trò trong Project (Project Manager hoặc Project Member).
* Đầu ra: Thành viên được thêm vào Project, có quyền truy cập dữ liệu Project tương ứng với vai trò.

**FR-PRJ-08: Quản lý danh sách và vai trò thành viên trong Project**

* Mô tả: Xem danh sách thành viên Project, thay đổi vai trò (Project Manager ↔ Project Member) trong phạm vi Project đó.
* Lưu ý quan trọng: Vai trò của một người dùng trong Project là độc lập với vai trò của họ ở Workspace hoặc ở các Project khác — ví dụ một người có thể là Project Manager ở Project A nhưng chỉ là Project Member ở Project B trong cùng Workspace.

**FR-PRJ-09: Loại bỏ thành viên khỏi Project**

* Mô tả: Loại một thành viên khỏi Project cụ thể (không ảnh hưởng đến tư cách thành viên Workspace của họ).
* Xử lý: Các Task đang gán cho thành viên bị loại cần được xử lý theo quy tắc tại Mục 7.3 (giữ lịch sử, đánh dấu cần phân công lại).

**FR-PRJ-10: Xem tổng quan tiến độ Project**

* Mô tả: Hiển thị thông tin tóm tắt tiến độ (số Task theo trạng thái, Sprint hiện tại, tỷ lệ hoàn thành) ngay tại trang chi tiết Project.
* Lưu ý: đây là bản tóm tắt nhanh; báo cáo/Dashboard chi tiết được đặc tả riêng tại Mục 3.11.

3.3.3. Trạng thái của một Project

|  |  |
| --- | --- |
| Trạng thái | Mô tả |
| Đang hoạt động (Active) | Trạng thái mặc định, cho phép đầy đủ thao tác |
| Đã lưu trữ (Archived) | Hạn chế tạo mới, vẫn xem được dữ liệu lịch sử |
| Đã xóa (Deleted) | Không còn truy cập được (nếu áp dụng soft-delete, xem 6.4) |

3.3.4. Bảng quyền hạn theo vai trò trong Project

|  |  |  |
| --- | --- | --- |
| Chức năng | Project Manager | Project Member |
| Tạo/Cập nhật/Xóa Project | ✓ | – |
| Lưu trữ Project | ✓ | – |
| Thêm/Loại bỏ thành viên | ✓ | – |
| Thay đổi vai trò thành viên | ✓ | – |
| Xem thông tin, tiến độ Project | ✓ | ✓ |
| Truy cập Sprint/Task/Kanban/Chat/Meeting của Project | ✓ | ✓ (giới hạn theo 7.4) |

3.3.5. Mối quan hệ với AI Assistant

Mỗi Project là phạm vi cô lập dữ liệu (data boundary) đối với AI Assistant: khi Chat Intelligence hoặc Meeting Intelligence xử lý dữ liệu, hệ thống chỉ được gửi cho AI Provider nội dung thuộc phạm vi Project đang xử lý, không được trộn lẫn dữ liệu giữa các Project khác nhau — đây là ràng buộc bảo mật quan trọng đã nêu tại Mục 2.5.4, được nhắc lại ở đây do liên quan trực tiếp đến phạm vi dữ liệu cấp Project. Tương tự, quyền xác nhận đề xuất AI (Mục 3.9.5) chỉ thuộc về Project Manager của chính Project đó, không áp dụng cho Project Manager của Project khác trong cùng Workspace.

3.3.6. Lưu ý về mối quan hệ Workspace – Project

* Workspace Owner có quyền truy cập vào mọi Project trong Workspace của mình theo mặc định (kể cả khi không được thêm trực tiếp làm thành viên Project), nhằm đảm bảo vai trò quản lý toàn Workspace theo đúng tinh thần tại Mục 2.3.2. Chi tiết cơ chế kế thừa quyền này cần được thống nhất rõ tại Mục 7.1/7.3 khi thiết kế chi tiết ma trận phân quyền.
* Một Project chỉ thuộc về duy nhất một Workspace, không hỗ trợ Project dùng chung giữa nhiều Workspace, nhằm giữ đơn giản mô hình dữ liệu phù hợp phạm vi đồ án.

## **3.4. Quản lý Sprint (Sprint Management)**

3.4.1. Mô tả tổng quan

* Sprint là chu kỳ làm việc có thời hạn xác định trong một Project, dùng để tổ chức và theo dõi một tập hợp Task cần hoàn thành trong khoảng thời gian đó (theo cấu trúc phân cấp Workspace → Project → Sprint → Task → Subtask). Phân hệ này chịu trách nhiệm quản lý vòng đời của Sprint, làm cơ sở tổ chức cho phân hệ Task/Subtask (Mục 3.5) và Kanban Board (Mục 3.6).

3.4.2. Danh sách yêu cầu chức năng

**FR-SPR-01: Tạo Sprint**

* Mô tả: Project Manager tạo một Sprint mới trong phạm vi Project.
* Đầu vào: Tên Sprint, Ngày bắt đầu, Ngày kết thúc, Mục tiêu Sprint (Sprint Goal – mô tả ngắn, tùy chọn).
* Xử lý: Kiểm tra ngày kết thúc phải sau ngày bắt đầu; kiểm tra không trùng lặp thời gian với Sprint khác đang ở trạng thái "Đang diễn ra" trong cùng Project (nếu quy tắc nghiệp vụ yêu cầu chỉ 1 Sprint hoạt động tại 1 thời điểm — xác nhận rule này tại Mục 7.3).
* Đầu ra: Sprint được tạo ở trạng thái "Chưa bắt đầu" (Planned).

**FR-SPR-02: Xem danh sách Sprint của Project**

* Mô tả: Hiển thị danh sách các Sprint thuộc một Project, sắp xếp theo thời gian, kèm trạng thái và tiến độ tóm tắt.

**FR-SPR-03: Xem chi tiết Sprint**

* Mô tả: Xem thông tin chi tiết một Sprint: mục tiêu, thời gian, danh sách Task thuộc Sprint, thống kê Task theo trạng thái.

**FR-SPR-04: Cập nhật thông tin Sprint**

* Mô tả: Chỉnh sửa tên, thời gian, mục tiêu Sprint.
* Điều kiện: Chỉ Project Manager của Project chứa Sprint đó được thực hiện.
* Lưu ý: Việc thay đổi ngày kết thúc của Sprint đang diễn ra cần cân nhắc ảnh hưởng đến các Task chưa hoàn thành — hành vi cụ thể (tự động dời Task hay giữ nguyên) cần quy định rõ tại Mục 7.3.

**FR-SPR-05: Bắt đầu Sprint (Start Sprint)**

* Mô tả: Chuyển Sprint từ trạng thái "Chưa bắt đầu" sang "Đang diễn ra".
* Xử lý: Hệ thống có thể kiểm tra Sprint phải có ít nhất một Task được gán trước khi cho phép bắt đầu (tùy quyết định nghiệp vụ, xác nhận tại 7.3).

**FR-SPR-06: Kết thúc Sprint (Complete Sprint)**

* Mô tả: Chuyển Sprint từ "Đang diễn ra" sang "Đã hoàn thành".
* Xử lý: Hệ thống tổng hợp số liệu cuối kỳ (số Task hoàn thành/chưa hoàn thành); các Task chưa hoàn thành cần được xử lý — chuyển sang Sprint kế tiếp hoặc đưa về Backlog (danh sách Task chưa gán Sprint), quy tắc cụ thể tại Mục 7.3.
* Đầu ra: Sprint chuyển trạng thái "Đã hoàn thành", dữ liệu được dùng làm đầu vào cho báo cáo tổng kết Sprint (liên kết Mục 3.11 và 3.9.7 — AI hỗ trợ tổng hợp báo cáo tiến độ).

**FR-SPR-07: Xóa Sprint**

* Mô tả: Xóa một Sprint (thường chỉ áp dụng cho Sprint ở trạng thái "Chưa bắt đầu" để tránh mất dữ liệu tiến độ đã ghi nhận).
* Xử lý: Các Task đang thuộc Sprint bị xóa cần được đưa về Backlog thay vì bị xóa theo.

**FR-SPR-08: Theo dõi tiến độ Sprint (Sprint Progress Tracking)**

* Mô tả: Hiển thị tiến độ hoàn thành Task trong Sprint theo thời gian thực (số Task theo từng trạng thái: To Do/In Progress/Review/Done/Blocked).
* Đầu ra: Biểu đồ hoặc số liệu tóm tắt tiến độ Sprint, cập nhật ngay khi trạng thái Task thay đổi (liên kết cơ chế realtime tại Mục 3.6).

3.4.3. Trạng thái vòng đời của Sprint

|  |  |  |
| --- | --- | --- |
| Trạng thái | Mô tả | Chuyển tiếp cho phép |
| Chưa bắt đầu (Planned) | Sprint mới tạo, đang lên kế hoạch | → Đang diễn ra, → Đã xóa |
| Đang diễn ra (Active) | Sprint đang được thực hiện | → Đã hoàn thành |
| Đã hoàn thành (Completed) | Sprint đã kết thúc | Không quay lại trạng thái trước |

3.4.4. Bảng quyền hạn

|  |  |  |
| --- | --- | --- |
| Chức năng | Project Manager | Project Member |
| Tạo/Cập nhật/Xóa Sprint | ✓ | – |
| Bắt đầu/Kết thúc Sprint | ✓ | – |
| Xem danh sách, chi tiết Sprint | ✓ | ✓ |
| Xem tiến độ Sprint | ✓ | ✓ |

3.4.5. Lưu ý và các điểm cần làm rõ ở giai đoạn thiết kế

* Cần xác định rõ liệu hệ thống có bắt buộc chỉ một Sprint được "Đang diễn ra" tại một thời điểm trong mỗi Project hay cho phép nhiều Sprint chạy song song (một số quy trình Agile hiện đại cho phép Sprint chồng lấp) — quyết định này ảnh hưởng trực tiếp đến FR-SPR-01 và cần chốt tại Mục 7.3.
* Cần xác định hành vi xử lý Task chưa hoàn thành khi Sprint kết thúc (FR-SPR-06): tự động chuyển sang Sprint tiếp theo, đưa về Backlog, hay để Project Manager quyết định thủ công từng Task — đây là điểm ảnh hưởng đến trải nghiệm người dùng cuối kỳ Sprint, nên chốt sớm.
* Dữ liệu Sprint là đầu vào quan trọng cho AI hỗ trợ tổng hợp báo cáo tiến độ (Mục 3.9.7) — cần đảm bảo các trường dữ liệu (ngày bắt đầu/kết thúc, số liệu Task theo trạng thái) được lưu trữ đầy đủ và nhất quán để phục vụ việc tổng hợp báo cáo tự động sau này.

## **3.5. Quản lý công việc và công việc con (Task and Subtask Management)**

3.5.1. Mô tả tổng quan

Task là đơn vị công việc cơ bản trong hệ thống, thuộc về một Sprint (hoặc Backlog nếu chưa được gán Sprint) trong phạm vi một Project. Subtask là công việc con thuộc về một Task cha, dùng để chia nhỏ khối lượng công việc phức tạp. Đây là phân hệ trung tâm của hệ thống — vừa là nơi người dùng thao tác trực tiếp nhiều nhất, vừa là đích đến cuối cùng của các đề xuất từ AI Assistant (Mục 3.9), đồng thời là nguồn dữ liệu chính cho Kanban Board (3.6) và Dashboard/Báo cáo (3.11).

3.5.2. Danh sách yêu cầu chức năng — Quản lý Task

**FR-TASK-01: Tạo Task**

* Mô tả: Project Manager hoặc Project Member (tùy quy tắc phân quyền tại 7.4) tạo một Task mới trong phạm vi Project.
* Đầu vào: Tiêu đề, Mô tả, Sprint (hoặc để trong Backlog), Người thực hiện (Assignee – tùy chọn), Priority, Deadline (tùy chọn), Nhãn/Label (tùy chọn), Tệp đính kèm (tùy chọn).
* Xử lý: Kiểm tra tiêu đề không được để trống; Task mới mặc định ở trạng thái To Do.
* Đầu ra: Task được tạo, xuất hiện trên Kanban Board và danh sách Task của Sprint/Project tương ứng.
* Nguồn tạo Task: Task có thể được tạo theo 2 cách: (1) người dùng nhập thủ công qua form, hoặc (2) được tạo từ đề xuất của AI Assistant sau khi Project Manager xác nhận (liên kết Mục 3.9.5) — trong trường hợp (2), Task cần lưu thêm liên kết nguồn gốc AI (xem 3.9.6).

**FR-TASK-02: Xem danh sách Task**

* Mô tả: Xem danh sách Task theo Sprint, theo Project, hoặc theo người thực hiện, có thể kết hợp với chức năng lọc/tìm kiếm (liên kết Mục 3.14).
* Đầu ra: Danh sách Task kèm thông tin tóm tắt (tiêu đề, trạng thái, priority, assignee, deadline).

**FR-TASK-03: Xem chi tiết Task**

* Mô tả: Xem đầy đủ thông tin một Task: mô tả, assignee, priority, deadline, trạng thái, danh sách Subtask, bình luận (liên kết 3.7), lịch sử thay đổi, và nguồn gốc AI nếu có (liên kết 3.9.6).

**FR-TASK-04: Cập nhật thông tin Task**

* Mô tả: Chỉnh sửa tiêu đề, mô tả, priority, deadline, nhãn của Task.
* Điều kiện: Project Manager có toàn quyền; Project Member chỉ được cập nhật Task mà mình là Assignee, và bị giới hạn một số trường (ví dụ không được tự đổi Assignee hoặc Priority — chi tiết ma trận quyền tại 7.4).

**FR-TASK-05: Gán / Thay đổi người thực hiện (Assignee)**

* Mô tả: Gán một hoặc nhiều thành viên Project làm người thực hiện Task.
* Xử lý: Chỉ có thể gán cho thành viên đang thuộc Project đó (không gán người ngoài Project); khi Assignee thay đổi, hệ thống phát sinh thông báo tương ứng (liên kết Mục 3.10).

**FR-TASK-06: Thiết lập Priority**

* Mô tả: Gán mức độ ưu tiên cho Task.
* Giá trị: Ví dụ Low / Medium / High / Urgent (số lượng mức cụ thể xác nhận tại thiết kế chi tiết).

**FR-TASK-07: Thiết lập Deadline**

* Mô tả: Gán ngày hết hạn cho Task.
* Xử lý: Hệ thống cần phát hiện Task quá hạn (Deadline đã qua nhưng trạng thái chưa "Done") để phục vụ Notification (3.10) và Dashboard (3.11).

**FR-TASK-08: Thay đổi trạng thái Task**

* Mô tả: Cập nhật trạng thái Task theo luồng công việc.
* Giá trị trạng thái: To Do → In Progress → Review → Done, và trạng thái đặc biệt Blocked (có thể áp dụng từ bất kỳ trạng thái nào khi phát sinh trở ngại).
* Xử lý: Thao tác này là trung tâm của Kanban Board (kéo-thả, liên kết Mục 3.6); mọi thay đổi trạng thái cần được đồng bộ thời gian thực đến tất cả người dùng đang xem Project đó.

**FR-TASK-09: Thiết lập Dependency giữa các Task**

* Mô tả: Khai báo mối quan hệ phụ thuộc giữa hai Task (Task A cần hoàn thành trước khi Task B có thể bắt đầu).
* Xử lý: Hệ thống nên cảnh báo (không nhất thiết chặn cứng) nếu người dùng cố chuyển Task B sang "In Progress" trong khi Task A (mà nó phụ thuộc) chưa "Done" — quy tắc cụ thể xác nhận tại Mục 7.4.
* Nguồn thiết lập: Có thể do người dùng khai báo thủ công, hoặc từ đề xuất AI Assistant khi phát hiện dependency qua Chat/Meeting (liên kết 3.9.2, 3.9.3).

**FR-TASK-10: Xóa Task**

* Mô tả: Xóa một Task khỏi hệ thống.
* Điều kiện: Chỉ Project Manager; nếu Task có Subtask, cần xử lý rõ (xóa theo hay chặn xóa cho đến khi Subtask được xử lý — xác nhận tại 7.4).

**FR-TASK-11: Bình luận trên Task**

* Mô tả: Thêm bình luận, trao đổi trực tiếp trong phạm vi một Task.
* Ghi chú: đây là điểm giao giữa 3.5 và 3.7 — nội dung bình luận trên Task được xem là một phần của phạm vi "Chat gắn với Task" đã nêu tại 3.7; đặc tả chi tiết cơ chế bình luận/mention được trình bày tại Mục 3.7 để tránh trùng lặp.

**FR-TASK-12: Chế độ xem Lịch biểu công việc (Calendar View)**

* Mô tả: Cung cấp giao diện trực quan hiển thị các Task và Cuộc họp trực tuyến (Meeting) của Project/Sprint theo dạng Lịch (theo tháng và theo tuần), ánh xạ các Task có Deadline và Cuộc họp đã lên lịch vào đúng các ô ngày tương ứng trên lưới lịch.
* Đầu vào: Project được chọn, khoảng thời gian xem (tháng/tuần), bộ lọc loại hiển thị (Tất cả / Chỉ Task / Chỉ Cuộc họp), bộ lọc Sprint, bộ lọc theo người thực hiện (Assignee), hoặc lọc nhanh "Việc của tôi" (My Tasks).
* Xử lý:
  * Hệ thống gom nhóm và phân bổ các Task có hạn chót và Cuộc họp đã lên lịch vào từng ngày trên lịch; hỗ trợ chuyển đổi linh hoạt giữa các tháng/tuần và nút quay về ngày hiện tại ("Hôm nay").
  * Phân biệt màu sắc trực quan theo trạng thái: Task theo trạng thái (Xanh lá cho Hoàn thành, Đỏ/Hồng cho Quá hạn, Vàng/Cam cho Đang duyệt, Xanh dương cho Đang làm), Cuộc họp hiển thị badge tím/indigo đặc trưng với icon camera và giờ họp cụ thể (chấm đỏ nhấp nháy khi đang diễn ra).
  * Nhấp vào một thẻ Task trên ô lịch sẽ mở Modal xem chi tiết hoặc chỉnh sửa thông tin Task (FR-TASK-03, FR-TASK-04).
  * Nhấp vào một thẻ Cuộc họp sẽ mở Modal chi tiết cuộc họp (Meeting Detail Modal) để xem người tham gia, biên bản, hoặc vào phòng họp trực tuyến ngay lập tức (FR-MEET-02, FR-MEET-03).
  * Tự động đồng bộ thời gian thực trạng thái Task và Cuộc họp qua WebSocket.
* Đầu ra: Giao diện lịch biểu trực quan, giúp thành viên và Project Manager nắm bắt nhanh mật độ công việc, các mốc thời gian quan trọng, giờ họp nhóm và phát hiện nguy cơ dồn ứ tiến độ.

3.5.3. Danh sách yêu cầu chức năng — Quản lý Subtask

**FR-SUBTASK-01: Tạo Subtask**

* Mô tả: Tạo một công việc con thuộc về một Task cha cụ thể.
* Đầu vào: Tiêu đề, Người thực hiện (tùy chọn), Deadline (tùy chọn).
* Xử lý: Subtask mặc định kế thừa Sprint/Project của Task cha, không tồn tại độc lập.

**FR-SUBTASK-02: Xem danh sách Subtask theo Task cha**

* Mô tả: Hiển thị danh sách Subtask trong giao diện chi tiết Task cha, kèm tỷ lệ hoàn thành (ví dụ "3/5 Subtask hoàn thành").

**FR-SUBTASK-03: Cập nhật thông tin Subtask**

* Mô tả: Chỉnh sửa tiêu đề, assignee, deadline, trạng thái của Subtask.
* Giá trị trạng thái: Áp dụng tập trạng thái đơn giản hơn Task cha (ví dụ: Chưa hoàn thành / Đã hoàn thành), hoặc dùng chung tập trạng thái với Task — quyết định cụ thể xác nhận ở giai đoạn thiết kế.

**FR-SUBTASK-04: Xóa Subtask**

* Mô tả: Xóa một Subtask khỏi Task cha, không ảnh hưởng đến Task cha hoặc các Subtask khác.

**FR-SUBTASK-05: Tự động cập nhật tiến độ Task cha theo Subtask**

* Mô tả: Khi tất cả Subtask của một Task đã hoàn thành, hệ thống có thể gợi ý (không tự động bắt buộc) chuyển trạng thái Task cha sang "Review" hoặc "Done".
* Lưu ý: đây là hành vi hỗ trợ (gợi ý), không nên tự động ép buộc thay đổi trạng thái Task cha mà không có xác nhận của người dùng, để tránh xung đột với FR-TASK-08 do người dùng có thể đang chờ Review độc lập với tiến độ Subtask.

3.5.4. Sơ đồ trạng thái Task

![Sơ đồ trạng thái task](data:image/png;base64...)

*Ghi chú: Blocked có thể phát sinh từ To Do hoặc In Progress (khi có trở ngại),và quay lại In Progress khi trở ngại được giải quyết.*

3.5.5. Bảng quyền hạn

|  |  |  |  |
| --- | --- | --- | --- |
| Chức năng | Project Manager | Project Member (Assignee) | Project Member (khác) |
| Tạo Task | ✓ | Tùy quy tắc 7.4 | – |
| Cập nhật đầy đủ thông tin Task | ✓ | Giới hạn trường | – |
| Thay đổi trạng thái Task | ✓ | ✓ (Task được giao) | – |
| Gán/Đổi Assignee | ✓ | – | – |
| Xóa Task | ✓ | – | – |
| Tạo/Cập nhật Subtask | ✓ | ✓ (nếu là Assignee Task cha) | – |
| Xem lịch biểu công việc (Calendar View) | ✓ | ✓ | ✓ |

*Ma trận quyền chi tiết đầy đủ, bao gồm các ngoại lệ, được quy định tại Mục 7.4.*

3.5.6. Mối liên hệ với AI Assistant

Phân hệ Task/Subtask là đích đến chính của toàn bộ pipeline AI Assistant (3.9): mọi đề xuất trích xuất từ Chat Intelligence (3.9.2) và Meeting Intelligence (3.9.3), sau khi được Project Manager xác nhận (3.9.5), sẽ được hiện thực hóa thành các thao tác cụ thể trên phân hệ này — cụ thể là FR-TASK-01 (tạo Task mới), FR-TASK-04/05/06/07 (cập nhật thuộc tính: mô tả, assignee, priority, deadline), và FR-TASK-09 (thiết lập dependency). Mỗi Task được tạo/cập nhật từ nguồn AI cần lưu kèm liên kết truy vết nguồn gốc theo đặc tả tại Mục 3.9.6, được hiển thị bổ sung trong giao diện chi tiết Task (FR-TASK-03).

3.5.7. Lưu ý và các điểm cần làm rõ ở giai đoạn thiết kế

* Cần xác định rõ liệu Project Member có được quyền tạo Task mới hay chỉ được cập nhật Task đã được gán (ảnh hưởng trực tiếp FR-TASK-01) — đây là quyết định nghiệp vụ quan trọng, nên chốt sớm và ghi rõ tại Mục 7.4 vì ảnh hưởng đến thiết kế UI và luồng xác nhận AI.
* Cần xác định số cấp lồng nhau tối đa (Subtask có được phép có Subtask con hay không) — theo mô tả hiện tại, hệ thống chỉ hỗ trợ 2 cấp (Task → Subtask), không lồng sâu hơn, cần ghi rõ ràng buộc này trong thiết kế dữ liệu (liên kết Mục 6.1).
* Cơ chế cảnh báo Dependency (FR-TASK-09) cần xác định là cảnh báo mềm (soft warning) hay chặn cứng (hard block) — quyết định này ảnh hưởng đến trải nghiệm người dùng và cần thống nhất với quy tắc tại Mục 7.4.

## **3.6. Bảng Kanban (Kanban Board)**

3.6.1. Mô tả tổng quan

Kanban Board là giao diện trực quan hóa dữ liệu Task theo cột trạng thái, cho phép thao tác kéo-thả để cập nhật trạng thái Task theo thời gian thực, đồng bộ giữa nhiều người dùng đang cùng xem một Project. Đây là lớp hiển thị và tương tác chính trên dữ liệu Task/Subtask đã đặc tả tại Mục 3.5 — phân hệ này không định nghĩa dữ liệu mới, mà tập trung vào hành vi hiển thị, thao tác và đồng bộ thời gian thực.

3.6.2. Danh sách yêu cầu chức năng

**FR-KANBAN-01: Hiển thị Task theo cột trạng thái**

* Mô tả: Hiển thị toàn bộ Task thuộc một Sprint (hoặc Backlog) dưới dạng các cột tương ứng với trạng thái đã định nghĩa tại 3.5 (To Do, In Progress, Review, Done, Blocked).
* Đầu vào: Project/Sprint đang được chọn xem.
* Đầu ra: Giao diện Board với các cột chứa thẻ Task tương ứng, số lượng Task hiển thị theo từng cột.

**FR-KANBAN-02: Kéo-thả để thay đổi trạng thái Task**

* Mô tả: Người dùng kéo thẻ Task từ cột này sang cột khác để cập nhật trạng thái tương ứng.
* Đầu vào: Task được kéo, cột đích.
* Xử lý: Hệ thống gọi cùng logic cập nhật trạng thái đã đặc tả tại FR-TASK-08 (Mục 3.5.2); kiểm tra quyền của người thực hiện thao tác theo ma trận tại 3.5.5 — Project Member chỉ được kéo-thả Task mà mình là Assignee.
* Đầu ra: Trạng thái Task được cập nhật; thẻ Task chuyển sang cột mới trên giao diện.
* Ngoại lệ: Nếu người dùng không đủ quyền, thao tác kéo-thả bị từ chối và thẻ Task trở lại vị trí ban đầu, kèm thông báo lỗi.

**FR-KANBAN-03: Đồng bộ thời gian thực giữa nhiều người dùng**

* Mô tả: Khi một người dùng thay đổi trạng thái/vị trí Task, tất cả người dùng khác đang mở cùng Board của Project đó phải thấy thay đổi ngay lập tức, không cần tải lại trang.
* Xử lý: Sử dụng kết nối WebSocket để phát sự kiện cập nhật đến toàn bộ client đang kết nối tới cùng phòng (room) của Project/Sprint.
* Đầu ra: Giao diện Board của tất cả người dùng liên quan được cập nhật đồng thời.
* Tiêu chí: Độ trễ đồng bộ tối đa dưới 1 giây (chi tiết tại NFR-PERF, Mục 5.1).

**FR-KANBAN-04: Lọc và sắp xếp Task trên Board**

* Mô tả: Lọc các thẻ Task hiển thị trên Board theo Assignee, Priority, hoặc Nhãn; sắp xếp trong từng cột theo Deadline hoặc Priority.
* Đầu vào: Tiêu chí lọc/sắp xếp do người dùng chọn.
* Đầu ra: Board chỉ hiển thị các Task thỏa điều kiện lọc, giữ nguyên cấu trúc cột trạng thái.
* Ghi chú: cơ chế lọc dùng chung nền tảng kỹ thuật với chức năng tìm kiếm/lọc tổng quát tại Mục 3.14, không xây dựng riêng biệt.

**FR-KANBAN-05: Xem nhanh thông tin Task trên thẻ (Card)**

* Mô tả: Mỗi thẻ Task trên Board hiển thị thông tin tóm tắt: tiêu đề, avatar Assignee, mức Priority (thể hiện bằng màu sắc/icon), Deadline, và dấu hiệu nhận biết nếu Task được tạo từ đề xuất AI (liên kết Mục 3.9.6).
* Đầu ra: Thẻ Task hiển thị đầy đủ thông tin tóm tắt mà không cần mở chi tiết Task.

**FR-KANBAN-06: Mở chi tiết Task từ thẻ**

* Mô tả: Nhấp vào thẻ Task trên Board để mở giao diện chi tiết Task (FR-TASK-03).
* Đầu ra: Hiển thị panel/modal chi tiết Task mà không rời khỏi giao diện Board, giúp người dùng thao tác nhanh không mất ngữ cảnh.

3.6.3. Bảng quyền hạn

|  |  |  |  |
| --- | --- | --- | --- |
| Chức năng | Project Manager | Project Member (Assignee) | Project Member (khác) |
| Xem Board | ✓ | ✓ | ✓ |
| Kéo-thả đổi trạng thái | ✓ (mọi Task) | ✓ (Task được giao) | – |
| Lọc/sắp xếp Board | ✓ | ✓ | ✓ |

3.6.4. Ràng buộc và lưu ý

* Kanban Board không lưu trữ dữ liệu Task riêng biệt — mọi thao tác trên Board đều tác động trực tiếp lên dữ liệu Task/Subtask đã đặc tả tại Mục 3.5; đây là ràng buộc quan trọng cần lưu ý khi thiết kế để tránh trùng lặp mô hình dữ liệu.
* Cơ chế đồng bộ thời gian thực (FR-KANBAN-03) là yêu cầu có tiêu chí nghiệm thu cụ thể (độ trễ <1 giây, theo SOW), cần được kiểm thử riêng trong giai đoạn UAT.

## **3.7. Trao đổi và cộng tác (Chat and Collaboration)**

3.7.1. Mô tả tổng quan

Phân hệ Chat được nhóm tự xây dựng (không sử dụng dịch vụ chat bên thứ ba), nhằm đảm bảo khả năng tích hợp trực tiếp với AI Extraction Engine ngay trong luồng trao đổi thời gian thực. Phạm vi của Chat trong TnTask giới hạn ở việc trao đổi gắn liền với Project và Task cụ thể — không phải một hệ thống nhắn tin độc lập với kênh riêng (channel), tin nhắn trực tiếp (DM) giữa các cá nhân ngoài phạm vi Project, như đã làm rõ tại Mục 2.2.3.

3.7.2. Danh sách yêu cầu chức năng

**FR-CHAT-01: Gửi tin nhắn trong kênh Chat của Project**

* Mô tả: Thành viên Project gửi tin nhắn văn bản vào kênh trao đổi chung của Project.
* Đầu vào: Nội dung tin nhắn, Project đang hoạt động.
* Xử lý: Tin nhắn được lưu trữ gắn với Project và người gửi; phát sự kiện qua WebSocket đến toàn bộ thành viên đang kết nối tới Project đó.
* Đầu ra: Tin nhắn hiển thị thời gian thực trên giao diện Chat của tất cả thành viên đang online.

**FR-CHAT-02: Bình luận trên Task**

* Mô tả: Gửi bình luận gắn trực tiếp với một Task cụ thể (tương ứng FR-TASK-11 đã đề cập tại Mục 3.5.2), tách biệt khỏi kênh Chat chung của Project.
* Đầu vào: Nội dung bình luận, Task đang xem.
* Đầu ra: Bình luận hiển thị theo luồng thời gian trong phần chi tiết Task, kèm thông tin người bình luận và thời điểm.

**FR-CHAT-03: Trả lời tin nhắn/bình luận (Reply/Thread)**

* Mô tả: Trả lời trực tiếp một tin nhắn hoặc bình luận cụ thể, tạo thành luồng hội thoại có ngữ cảnh (thread), hỗ trợ AI xác định đúng mạch trao đổi khi trích xuất thông tin (liên kết 3.9.2).
* Đầu ra: Tin nhắn trả lời hiển thị kèm liên kết đến tin nhắn gốc.

**FR-CHAT-04: Mention thành viên**

* Mô tả: Gắn thẻ (@tên thành viên) trong tin nhắn hoặc bình luận để thu hút sự chú ý của một thành viên cụ thể.
* Xử lý: Hệ thống nhận diện cú pháp mention, xác thực thành viên được nhắc đến thuộc Project hiện tại.
* Đầu ra: Người được mention nhận thông báo tương ứng (liên kết FR-NOTI tại Mục 3.10).

**FR-CHAT-05: Chia sẻ tệp đính kèm**

* Mô tả: Đính kèm tệp (hình ảnh, tài liệu) trong tin nhắn Chat hoặc bình luận Task.
* Xử lý: Kiểm tra định dạng và dung lượng tệp cho phép (giới hạn cụ thể xác nhận ở thiết kế chi tiết).
* Đầu ra: Tệp đính kèm hiển thị kèm tin nhắn, có thể xem trước (hình ảnh) hoặc tải xuống.

**FR-CHAT-06: Xem lịch sử trao đổi**

* Mô tả: Xem lại toàn bộ lịch sử tin nhắn của kênh Chat Project hoặc bình luận của một Task, hỗ trợ cuộn tải dần (pagination) khi lịch sử dài.
* Đầu ra: Danh sách tin nhắn/bình luận theo thứ tự thời gian, tải thêm khi cuộn lên.

3.7.3. Bảng quyền hạn

|  |  |  |
| --- | --- | --- |
| Chức năng | Project Manager | Project Member |
| Gửi tin nhắn / bình luận | ✓ | ✓ |
| Mention thành viên | ✓ | ✓ |
| Chia sẻ tệp | ✓ | ✓ |
| Xem lịch sử trao đổi | ✓ | ✓ |

*Ghi chú: không phân biệt quyền hạn giữa PM và Member trong phạm vi trao đổi Chat cơ bản, vì đây là kênh cộng tác chung; các quy tắc kiểm duyệt (nếu có, ví dụ xóa tin nhắn người khác) được quy định tại Mục 7.5.*

3.7.4. Ràng buộc và mối liên hệ với AI Assistant

Toàn bộ nội dung Chat thuộc phạm vi một Project là dữ liệu cô lập theo Project đó, không chia sẻ chéo giữa các Project (nguyên tắc tại 3.3.5). Đây đồng thời là nguồn dữ liệu đầu vào trực tiếp cho chức năng Chat Intelligence — cơ chế AI đọc, phân tích và trích xuất thông tin nghiệp vụ từ nội dung Chat được đặc tả chi tiết tại Mục 3.9.2, không lặp lại tại đây để tránh trùng lặp nội dung.

## **3.8. Quản lý cuộc họp (Meeting Management)**

3.8.1. Mô tả tổng quan

Phân hệ này quản lý nghiệp vụ tổ chức, tham gia và lưu trữ lịch sử cuộc họp trực tuyến trong phạm vi một Project, tích hợp nền tảng JaaS (Jitsi as a Service) để xử lý hạ tầng truyền tải Audio/Video thay vì tự xây dựng (ràng buộc tại Mục 2.5.1). Việc AI phân tích nội dung cuộc họp sau khi kết thúc (Meeting Intelligence) được đặc tả riêng tại Mục 3.9.3.

3.8.2. Danh sách yêu cầu chức năng

**FR-MEET-01: Tạo và lên lịch cuộc họp**

* Mô tả: Project Manager (hoặc thành viên được phép, xác nhận tại 7.6) tạo một cuộc họp mới trong phạm vi Project.
* Đầu vào: Tiêu đề cuộc họp, Thời gian bắt đầu (dự kiến hoặc ngay lập tức), Danh sách thành viên được mời (mặc định gợi ý toàn bộ thành viên Project).
* Đầu ra: Cuộc họp được tạo với liên kết phòng họp JaaS tương ứng; thành viên được mời nhận thông báo (liên kết Mục 3.10).

**FR-MEET-02: Tham gia cuộc họp**

* Mô tả: Thành viên được mời tham gia phòng họp trực tuyến thông qua giao diện được nhúng trực tiếp trong TnTask (JaaS SDK/iframe), không cần rời khỏi ứng dụng hoặc cài đặt phần mềm riêng.
* Đầu ra: Giao diện phòng họp hiển thị trong TnTask, kết nối Audio/Video giữa những người tham gia.

**FR-MEET-03: Điều khiển cơ bản trong cuộc họp**

* Mô tả: Bật/tắt camera, bật/tắt micro, chia sẻ màn hình trong quá trình họp.
* Xử lý: Các chức năng này do JaaS SDK cung cấp sẵn; TnTask nhúng và hiển thị lại giao diện điều khiển tương ứng, không tự cài đặt lại logic xử lý media.

**FR-MEET-04: Kết thúc cuộc họp**

* Mô tả: Người tổ chức (hoặc tự động khi tất cả rời phòng) kết thúc cuộc họp.
* Đầu ra: Cuộc họp chuyển trạng thái "Đã kết thúc", ghi nhận thời gian bắt đầu/kết thúc thực tế.

**FR-MEET-05: Thu thập Recording/Transcript sau cuộc họp**

* Mô tả: Sau khi cuộc họp kết thúc, hệ thống thu thập Recording và/hoặc Transcript từ JaaS (hoặc dịch vụ Speech-to-Text bổ sung nếu JaaS không hỗ trợ sẵn — theo phụ thuộc đã ghi nhận tại Mục 2.6.2).
* Xử lý: Xử lý bất đồng bộ (do việc tạo Transcript có thể mất thời gian); cuộc họp có trạng thái xử lý riêng: Đang xử lý (Processing) / Hoàn tất (Completed) / Thất bại (Failed).
* Đầu ra: Recording/Transcript được lưu trữ gắn với cuộc họp, sẵn sàng làm đầu vào cho Meeting Intelligence (Mục 3.9.3).
* Ngoại lệ: Nếu quá trình lấy Transcript thất bại (do lỗi ghi âm hoặc dịch vụ ngoài), cuộc họp vẫn được lưu lại thông tin cơ bản (thời gian, thành viên tham gia) nhưng đánh dấu không có dữ liệu cho AI phân tích.

**FR-MEET-06: Xem lịch sử cuộc họp**

* Mô tả: Xem danh sách các cuộc họp đã diễn ra trong Project.
* Đầu ra: Danh sách cuộc họp kèm thời gian, thành viên tham gia, trạng thái xử lý Recording/Transcript, và liên kết đến kết quả AI phân tích (nếu đã có, liên kết 3.9.3).

3.8.3. Bảng quyền hạn

|  |  |  |
| --- | --- | --- |
| Chức năng | Project Manager | Project Member |
| Tạo/Lên lịch cuộc họp | ✓ | Tùy quy tắc 7.6 |
| Tham gia cuộc họp | ✓ | ✓ (nếu được mời) |
| Kết thúc cuộc họp | ✓ (người tổ chức) | – |
| Xem lịch sử cuộc họp | ✓ | ✓ |

3.8.4. Ràng buộc và lưu ý

* TnTask không tự xây dựng hạ tầng truyền tải video (SFU/MCU) mà tích hợp hoàn toàn qua JaaS (ràng buộc tại Mục 2.5.1); mọi giới hạn về số người tham gia đồng thời, chất lượng cuộc gọi đều phụ thuộc vào gói dịch vụ JaaS đang sử dụng.
* Khả năng thu thập Transcript (FR-MEET-05) là điểm rủi ro kỹ thuật cần xác minh sớm, đã ghi nhận tại Mục 2.6.2 — nếu JaaS không hỗ trợ sẵn, cần bổ sung dịch vụ Speech-to-Text riêng và cập nhật lại đặc tả tại Mục 3.9.3 và 4.4.

## **3.9. Trợ lý trí tuệ nhân tạo (AI Assistant)**

### 3.9.1. Tổng quan kiến trúc AI Assistant

**Mô tả**

Đây là phân hệ trọng tâm của hệ thống TnTask, đóng vai trò chủ động phát hiện thông tin nghiệp vụ (yêu cầu, quyết định, action item, blocker, dependency, rủi ro) từ hai nguồn dữ liệu phát sinh tự nhiên trong quá trình làm việc — Chat (Mục 3.9.2) và Meeting (Mục 3.9.3) — thay vì chờ người dùng nhập liệu thủ công vào Task. Mục này mô tả kiến trúc luồng xử lý chung, làm nền tảng tham chiếu cho các mục con 3.9.2 → 3.9.7.

**Nguyên tắc thiết kế cốt lõi**

* Một pipeline xử lý duy nhất, hai nguồn đầu vào: Cả Chat và Meeting Transcript đều được đưa qua cùng một AI Extraction Engine và trả về kết quả theo cùng một cấu trúc dữ liệu chuẩn hóa (Mục 3.9.4), giúp các bước xử lý phía sau (xác nhận, liên kết Task) không cần phân biệt nguồn gốc dữ liệu.
* Con người xác nhận cuối cùng (Human-in-the-loop): AI chỉ sinh ra đề xuất (AI Suggestion); không có đề xuất nào được ghi nhận chính thức vào Project/Task nếu chưa qua bước xác nhận của Project Manager (Mục 3.9.5).
* Truy vết được nguồn gốc (Traceability): Mọi đề xuất và Task phát sinh từ AI đều lưu liên kết ngược về nội dung nguồn (tin nhắn Chat cụ thể hoặc mốc thời gian trong Meeting Transcript) — Mục 3.9.6.
* Modular theo nhà cung cấp AI: Lớp giao tiếp với AI Provider (Gemini/OpenAI) được tách biệt khỏi logic nghiệp vụ xử lý kết quả, cho phép thay đổi nhà cung cấp mà không ảnh hưởng các phân hệ khác (ràng buộc đã nêu tại Mục 2.5.4).

Sơ đồ luồng xử lý tổng quát

![Sơ đồ luồng xử lý tổng quát_AI.drawio](data:image/png;base64...)

*Ghi chú: mũi tên trái (Task → Extraction Engine) thể hiện liên kếttruy vết nguồn gốc (Traceability, Mục 3.9.6) được lưu song song.*

Các thành phần trong pipeline

|  |  |
| --- | --- |
| Thành phần | Vai trò |
| Chat / Meeting Transcript | Nguồn dữ liệu thô (raw text) đầu vào |
| AI Extraction Engine | Lớp gọi AI Provider, chuẩn hóa prompt và parse kết quả trả về |
| AI Suggestion | Kết quả trích xuất, ở trạng thái chờ xác nhận, chưa ảnh hưởng dữ liệu Project |
| Bước xác nhận (Human-in-the-loop) | Project Manager quyết định Chấp nhận/Chỉnh sửa/Từ chối từng đề xuất |
| Task/Project | Dữ liệu chính thức, chỉ thay đổi sau khi có xác nhận |

**Phạm vi kích hoạt**

AI Extraction Engine được kích hoạt theo hai cơ chế, tùy vào nguồn dữ liệu:

* Chat: theo thời gian thực khi có tin nhắn mới, hoặc theo lô (batch) khi người dùng chủ động yêu cầu phân tích — chi tiết tại 3.9.2.
* Meeting: kích hoạt một lần sau khi cuộc họp kết thúc và Transcript đã sẵn sàng — chi tiết tại 3.9.3.

**Ràng buộc chung áp dụng cho toàn bộ 3.9**

* Dữ liệu gửi đến AI Provider chỉ giới hạn trong phạm vi một Project (ràng buộc tại Mục 2.5.4, 3.3.5), không trộn dữ liệu giữa các Project khác nhau.
* Kết quả trả về từ AI Provider phải được xác thực đúng định dạng trước khi hiển thị hoặc lưu (ràng buộc tại 2.5.4); nếu không đúng định dạng, hệ thống ghi nhận lỗi và không hiển thị đề xuất sai lệch cho người dùng.
* Không có bất kỳ thao tác ghi/sửa/xóa nào trên Task/Project được thực hiện tự động bởi AI mà không qua bước xác nhận — quy tắc này được nhấn mạnh lại tại Mục 7.7 dưới dạng business rule bắt buộc.

### 3.9.2. AI phân tích hội thoại Chat (Chat Intelligence)

**Mô tả**

Chức năng này cho phép AI Assistant đọc và phân tích nội dung trao đổi trong kênh Chat của Project (đã đặc tả tại Mục 3.7) nhằm nhận diện các tín hiệu nghiệp vụ, theo đúng pipeline chung đã mô tả tại Mục 3.9.1.

**Danh sách yêu cầu chức năng**

**FR-AI-01: Kích hoạt phân tích Chat theo yêu cầu (Manual Trigger)**

* Mô tả: Người dùng (Project Manager) chủ động yêu cầu AI phân tích một đoạn hội thoại Chat cụ thể (ví dụ chọn khoảng thời gian hoặc toàn bộ tin nhắn chưa xử lý) trong Project.
* Đầu vào: Project, khoảng thời gian hoặc phạm vi tin nhắn cần phân tích.
* Xử lý: Hệ thống tổng hợp nội dung tin nhắn trong phạm vi được chọn (kèm ngữ cảnh: người gửi, thời gian, thread nếu có — theo FR-CHAT-03), gửi đến AI Extraction Engine.
* Đầu ra: Danh sách AI Suggestion được sinh ra (có thể rỗng nếu không phát hiện tín hiệu nào đáng chú ý), hiển thị cho Project Manager xem xét.

**FR-AI-02: Kích hoạt phân tích Chat tự động theo lô (Batch Trigger)**

* Mô tả: Hệ thống tự động phân tích các tin nhắn Chat mới phát sinh theo chu kỳ định kỳ (ví dụ cuối ngày, hoặc sau khi tích lũy đủ một số lượng tin nhắn nhất định), nhằm giảm số lượt gọi API và tối ưu chi phí AI Provider.
* Xử lý: Hệ thống theo dõi các tin nhắn chưa được phân tích (chưa gắn cờ "đã xử lý AI"), gom thành lô và gửi đến AI Extraction Engine theo chu kỳ.
* Đầu ra: Tương tự FR-AI-01; các tin nhắn sau khi phân tích được đánh dấu đã xử lý để tránh phân tích trùng lặp.
* Ghi chú: cơ chế realtime tức thời (phân tích ngay từng tin nhắn) không thuộc phạm vi bắt buộc do rủi ro chi phí/rate limit AI Provider đã ghi nhận tại Mục 2.6.2; batch theo chu kỳ là phương án khả thi hơn cho quy mô đồ án.

**FR-AI-03: Trích xuất và phân loại tín hiệu nghiệp vụ**

* Mô tả: Từ nội dung Chat đã gửi, AI nhận diện và phân loại các tín hiệu theo 6 nhóm:
* Requirement (Yêu cầu)
* Decision (Quyết định)
* Action Item (Việc cần làm, có thể kèm người được nhắc đến)
* Blocker (Trở ngại)
* Dependency (Phụ thuộc giữa các công việc)
* Risk (Rủi ro)
* Đầu ra: Mỗi tín hiệu được trả về dưới dạng một bản ghi theo cấu trúc Unified Extraction Schema (chi tiết tại Mục 3.9.4), bao gồm loại tín hiệu, nội dung tóm tắt, đoạn trích nguồn (evidence).

**FR-AI-04: Xem danh sách đề xuất AI phát sinh từ Chat**

* Mô tả: Project Manager xem danh sách các AI Suggestion đã được sinh ra từ Chat Intelligence, ở trạng thái "Chờ xác nhận".
* Đầu ra: Danh sách đề xuất kèm loại tín hiệu, nội dung tóm tắt, đoạn trích nguồn, thời điểm phát sinh. (Thao tác xác nhận/chỉnh sửa/từ chối được đặc tả chi tiết tại Mục 3.9.5, không lặp lại tại đây.)

**FR-AI-05: Bỏ qua tín hiệu không liên quan (Dismiss)**

* Mô tả: Cho phép Project Manager đánh dấu một đoạn Chat/tín hiệu là không liên quan đến nghiệp vụ, giúp AI (nếu áp dụng cơ chế học phản hồi ở giai đoạn mở rộng) hoặc chính người dùng tránh nhìn lại tín hiệu đã được xử lý.
* Ghi chú: đây là chức năng hỗ trợ, không bắt buộc có cơ chế học máy thực sự đằng sau — trong phạm vi đồ án, thao tác này chỉ đơn thuần cập nhật trạng thái tín hiệu, không huấn luyện lại mô hình (đúng ràng buộc "không tự train LLM" tại Mục 2.5.1).

**Ràng buộc**

* Dữ liệu Chat gửi cho AI Provider chỉ giới hạn trong phạm vi Project đang phân tích, không gộp dữ liệu từ Project khác (ràng buộc chung tại 3.9.1).
* Độ dài đoạn hội thoại gửi cho AI bị giới hạn bởi context window của mô hình LLM; nếu vượt ngưỡng, hệ thống cần chia nhỏ theo lô hoặc tóm tắt trước khi gửi — chi tiết kỹ thuật cụ thể được quyết định ở giai đoạn thiết kế, không thuộc phạm vi đặc tả yêu cầu này.
* Việc phân tích Chat không được làm gián đoạn hoặc làm chậm trải nghiệm gửi/nhận tin nhắn thông thường (FR-CHAT-01) — xử lý AI diễn ra bất đồng bộ, độc lập với luồng gửi nhận tin nhắn realtime.

### 3.9.3. AI phân tích cuộc họp (Meeting Intelligence)

**Mô tả**

Chức năng này cho phép AI Assistant phân tích nội dung cuộc họp đã kết thúc (Recording/Transcript, thu thập theo FR-MEET-05 tại Mục 3.8.2) nhằm nhận diện các tín hiệu nghiệp vụ, theo cùng pipeline và cùng schema kết quả với Chat Intelligence (Mục 3.9.1, 3.9.4). Điểm khác biệt cốt lõi so với 3.9.2 là cơ chế kích hoạt (sau khi họp kết thúc, không phải theo thời gian thực) và bản chất xử lý bất đồng bộ do phụ thuộc vào thời gian xử lý Transcript.

**Danh sách yêu cầu chức năng**

**FR-AI-06: Kích hoạt phân tích Meeting sau khi cuộc họp kết thúc**

* Mô tả: Khi Transcript của một cuộc họp đã sẵn sàng (trạng thái "Hoàn tất" theo FR-MEET-05), hệ thống tự động gửi nội dung Transcript đến AI Extraction Engine mà không cần thao tác thủ công của người dùng.
* Đầu vào: Transcript cuộc họp, thông tin ngữ cảnh (Project, danh sách người tham gia, thời gian diễn ra).
* Xử lý: Xử lý bất đồng bộ (background job) — không chặn người dùng chờ kết quả; hệ thống ghi nhận trạng thái xử lý AI riêng cho từng cuộc họp: Chưa xử lý / Đang xử lý / Hoàn tất / Thất bại.
* Đầu ra: Danh sách AI Suggestion tương ứng với cuộc họp đó, theo cùng schema với Chat Intelligence.

**FR-AI-07: Xử lý trường hợp Transcript không sẵn sàng**

* Mô tả: Nếu cuộc họp kết thúc nhưng không thu thập được Transcript (do lỗi ghi âm, do gói dịch vụ JaaS không hỗ trợ, hoặc dịch vụ Speech-to-Text bổ sung gặp sự cố — theo phụ thuộc đã ghi nhận tại Mục 2.6.2), hệ thống không kích hoạt AI Extraction Engine cho cuộc họp đó.
* Đầu ra: Cuộc họp được đánh dấu trạng thái "Không có dữ liệu phân tích", hiển thị rõ trên giao diện lịch sử cuộc họp (FR-MEET-06) để người dùng biết và có thể tự nhập thủ công các Task liên quan nếu cần.

**FR-AI-08: Giới hạn độ dài Transcript gửi cho AI**

* Mô tả: Đối với cuộc họp có Transcript dài (vượt ngưỡng context window của AI Provider), hệ thống cần chia nhỏ Transcript thành nhiều phần và xử lý tuần tự, hoặc tóm tắt sơ bộ trước khi trích xuất chi tiết.
* Đầu ra: Kết quả trích xuất từ các phần được gộp lại thành một danh sách AI Suggestion thống nhất cho toàn bộ cuộc họp.
* Ghi chú: cơ chế chia nhỏ/tóm tắt cụ thể (thuật toán, ngưỡng độ dài) là quyết định kỹ thuật ở giai đoạn thiết kế, không thuộc phạm vi đặc tả yêu cầu chức năng này.

**FR-AI-09: Trích xuất và phân loại tín hiệu nghiệp vụ từ Meeting**

* Mô tả: Áp dụng cùng 6 nhóm phân loại tín hiệu đã định nghĩa tại FR-AI-03 (Requirement, Decision, Action Item, Blocker, Dependency, Risk).
* Đầu ra: Mỗi tín hiệu kèm đoạn trích nguồn tham chiếu đến mốc thời gian (timestamp) trong Transcript, thay vì tin nhắn Chat cụ thể — phục vụ cho khả năng truy vết tại Mục 3.9.6.

**FR-AI-10: Xem danh sách đề xuất AI phát sinh từ Meeting**

* Mô tả: Project Manager xem danh sách AI Suggestion theo từng cuộc họp cụ thể, ở trạng thái "Chờ xác nhận".
* Đầu ra: Danh sách đề xuất kèm loại tín hiệu, nội dung tóm tắt, mốc thời gian trong Transcript. (Thao tác xác nhận/chỉnh sửa/từ chối dùng chung cơ chế với Chat Intelligence, đặc tả tại Mục 3.9.5.)

Sơ đồ luồng xử lý bất đồng bộ

![Sơ đồ luồng xử lý bất đồng bộ.drawio](data:image/png;base64...)

Bảng trạng thái xử lý AI của một cuộc họp

|  |  |
| --- | --- |
| Trạng thái | Mô tả |
| Chưa xử lý | Cuộc họp vừa kết thúc, Transcript chưa sẵn sàng |
| Đang xử lý | Transcript đã có, đang được AI Extraction Engine phân tích |
| Hoàn tất | Đã sinh ra danh sách AI Suggestion, sẵn sàng cho PM xem xét |
| Thất bại | Không có Transcript hoặc lỗi khi gọi AI Provider |

**Ràng buộc**

* Toàn bộ xử lý Meeting Intelligence diễn ra bất đồng bộ, không yêu cầu người dùng chờ đợi ngay sau khi cuộc họp kết thúc.
* Áp dụng cùng ràng buộc về phạm vi dữ liệu Project và xác thực định dạng kết quả đã nêu tại Mục 3.9.1.
* Trường hợp FR-AI-07 (không có Transcript) là ràng buộc quan trọng cần kiểm thử kỹ ở giai đoạn UAT, vì đây là rủi ro kỹ thuật đã được xác định sớm tại Mục 2.6.2.

### 3.9.4. Cơ chế trích xuất và chuẩn hóa thông tin (Unified Extraction Schema)

**Mô tả**

Vì Chat Intelligence (3.9.2) và Meeting Intelligence (3.9.3) cùng chia sẻ một AI Extraction Engine (theo kiến trúc tại 3.9.1), mục này đặc tả cấu trúc dữ liệu chuẩn hóa dùng chung cho kết quả trả về từ cả hai nguồn — gọi là AI Suggestion. Đây là phần đặc tả quan trọng vì nó quyết định khả năng hiển thị, xác nhận (3.9.5) và truy vết (3.9.6) một cách nhất quán, bất kể đề xuất đến từ Chat hay Meeting.

**Danh sách yêu cầu chức năng**

**FR-AI-11: Chuẩn hóa kết quả trích xuất theo cấu trúc thống nhất**

* Mô tả: Mọi kết quả trả về từ AI Extraction Engine — dù nguồn là Chat hay Meeting — đều phải được chuẩn hóa về cùng một cấu trúc dữ liệu AI Suggestion trước khi lưu và hiển thị.
* Xử lý: Lớp xử lý kết quả (response parser) kiểm tra và ánh xạ dữ liệu trả về từ AI Provider vào các trường bắt buộc của schema; nếu AI Provider trả về thiếu trường bắt buộc hoặc sai định dạng, bản ghi đó bị loại bỏ và ghi log lỗi thay vì hiển thị dữ liệu không đầy đủ cho người dùng.

**FR-AI-12: Các trường thông tin bắt buộc của một AI Suggestion**

|  |  |
| --- | --- |
| Trường | Mô tả |
| type | Loại tín hiệu: Requirement / Decision / Action Item / Blocker / Dependency / Risk |
| title | Tiêu đề ngắn gọn, tóm tắt nội dung tín hiệu |
| description | Mô tả chi tiết hơn về tín hiệu được phát hiện |
| suggested\_assignee | Người được đề xuất thực hiện (nếu AI xác định được từ ngữ cảnh, có thể để trống) |
| suggested\_priority | Mức ưu tiên được đề xuất (nếu xác định được) |
| suggested\_deadline | Deadline được đề xuất (nếu có đề cập trong nội dung nguồn) |
| related\_task\_id | Task hiện có mà tín hiệu này có thể liên quan (nếu AI phát hiện trùng khớp) |
| source | Nguồn phát sinh: chat hoặc meeting |
| source\_reference | Tham chiếu cụ thể: liên kết tin nhắn Chat, hoặc mốc thời gian trong Meeting Transcript |
| status | Trạng thái xử lý đề xuất: Chờ xác nhận / Đã chấp nhận / Đã chỉnh sửa / Đã từ chối |

**FR-AI-13: Gợi ý liên kết với Task hiện có (Duplicate/Related Detection)**

* Mô tả: Khi AI phát hiện một tín hiệu có nội dung liên quan đến một Task đã tồn tại trong Project (ví dụ một blocker được nhắc đến trong Chat có khả năng liên quan đến Task X đang thực hiện), hệ thống điền giá trị vào trường related\_task\_id thay vì chỉ đề xuất tạo Task hoàn toàn mới.
* Đầu ra: Khi hiển thị đề xuất cho Project Manager (3.9.5), nếu related\_task\_id có giá trị, giao diện cần làm rõ đây là đề xuất cập nhật Task hiện có, không phải tạo Task trùng lặp.

*Ghi chú: mức độ chính xác của việc phát hiện liên quan phụ thuộc vào khả năng của AI Provider và cách thiết kế prompt; đây không phải là thuật toán so khớp chính xác tuyệt đối, có thể cần Project Manager xác minh lại khi xác nhận.*

**FR-AI-14: Lưu trữ AI Suggestion độc lập với Task chính thức**

* Mô tả: AI Suggestion được lưu như một thực thể dữ liệu riêng biệt (không phải Task), ở trạng thái chờ, cho đến khi có quyết định xác nhận (3.9.5). Việc tách biệt này đảm bảo dữ liệu Task/Project (Mục 3.5, 3.3) không bị ảnh hưởng bởi các đề xuất chưa được duyệt.

**Ràng buộc**

* Schema tại FR-AI-12 là hợp đồng dữ liệu bắt buộc giữa AI Extraction Engine và các phân hệ tiêu thụ kết quả (xác nhận 3.9.5, liên kết 3.9.6); mọi thay đổi prompt hoặc nhà cung cấp AI trong tương lai không được phá vỡ cấu trúc này.
* Việc chuẩn hóa dữ liệu (FR-AI-11) phải diễn ra ở tầng Backend, không để Frontend tự xử lý dữ liệu thô từ AI Provider — nhằm đảm bảo tính nhất quán và dễ kiểm soát lỗi định dạng (liên kết ràng buộc bảo mật/kỹ thuật tại Mục 2.5.4).

### 3.9.5. Xác nhận và chuyển đổi thành Task chính thức (Human-in-the-loop)

**Mô tả**

Đây là bước bắt buộc trung gian giữa AI Suggestion (dữ liệu chờ, đặc tả tại 3.9.4) và Task/Project chính thức (Mục 3.3, 3.5). Mọi đề xuất từ AI — bất kể nguồn gốc Chat (3.9.2) hay Meeting (3.9.3) — đều phải đi qua bước xác nhận này trước khi có bất kỳ thay đổi nào được ghi nhận vào hệ thống, theo đúng nguyên tắc Human-in-the-loop đã nêu tại Mục 1.3.2 và 2.5.4.

**Danh sách yêu cầu chức năng**

**FR-AI-15: Xem danh sách đề xuất chờ xác nhận (tổng hợp)**

Mô tả: Project Manager xem danh sách tổng hợp toàn bộ AI Suggestion đang ở trạng thái "Chờ xác nhận" trong phạm vi Project mình quản lý, không phân biệt nguồn Chat hay Meeting (nhờ schema thống nhất tại 3.9.4).

Đầu vào: Project đang xem.

Đầu ra: Danh sách đề xuất, có thể lọc theo loại tín hiệu (type) hoặc nguồn (source), sắp xếp theo thời gian phát sinh.

**FR-AI-16: Xem chi tiết một đề xuất**

Mô tả: Xem đầy đủ thông tin một AI Suggestion: loại tín hiệu, mô tả, các giá trị đề xuất (assignee, priority, deadline), Task liên quan (nếu có), và đoạn trích nguồn gốc.

Đầu ra: Giao diện chi tiết đề xuất, kèm liên kết xem lại ngữ cảnh gốc (tin nhắn Chat hoặc mốc thời gian Meeting — chi tiết cơ chế hiển thị tại Mục 3.9.6).

**FR-AI-17: Chấp nhận đề xuất (Accept)**

* Mô tả: Project Manager chấp nhận một đề xuất mà không chỉnh sửa.
* Xử lý:
* Nếu related\_task\_id trống → hệ thống tạo Task mới (gọi FR-TASK-01, Mục 3.5.2) với thông tin lấy từ đề xuất (title, description, suggested\_assignee, suggested\_priority, suggested\_deadline).
* Nếu related\_task\_id có giá trị → hệ thống cập nhật Task hiện có tương ứng (gọi FR-TASK-04/05/06/07 tùy thuộc tính liên quan) thay vì tạo Task mới.
* Đề xuất chuyển trạng thái (status) thành "Đã chấp nhận".
* Đầu ra: Task được tạo/cập nhật, kèm liên kết truy vết nguồn gốc AI (theo 3.9.6).

**FR-AI-18: Chỉnh sửa trước khi chấp nhận (Edit & Accept)**

* Mô tả: Project Manager chỉnh sửa nội dung đề xuất (ví dụ đổi assignee, priority, deadline, hoặc nội dung mô tả) trước khi xác nhận, do AI có thể không xác định chính xác 100% các giá trị đề xuất.
* Xử lý: Áp dụng giá trị đã chỉnh sửa (thay vì giá trị gốc AI đề xuất) khi tạo/cập nhật Task; đề xuất chuyển trạng thái thành "Đã chỉnh sửa".
* Đầu ra: Task được tạo/cập nhật theo nội dung đã chỉnh sửa, vẫn giữ liên kết truy vết về nguồn gốc AI ban đầu.

**FR-AI-19: Từ chối đề xuất (Reject)**

* Mô tả: Project Manager xác định đề xuất không có giá trị hoặc không chính xác, từ chối không đưa vào hệ thống.
* Xử lý: Đề xuất chuyển trạng thái "Đã từ chối"; không có Task nào được tạo/cập nhật.
* Đầu ra: Đề xuất được lưu lại ở trạng thái từ chối (phục vụ tra cứu lịch sử), không còn hiển thị trong danh sách chờ xử lý (FR-AI-15).

**FR-AI-20: Xử lý hàng loạt đề xuất (Bulk Action) — tùy chọn mở rộng**

* Mô tả: Cho phép Project Manager chấp nhận hoặc từ chối nhiều đề xuất *Ghi chú: đây là chức năng hỗ trợ trải nghiệm, không thuộc nhóm lõi bắt buộc; có thể cắt giảm nếu ảnh hưởng tiến độ (liên kết phương án cắt giảm tại SOW Mục 7).*

Bảng quyền hạn

|  |  |  |
| --- | --- | --- |
| Chức năng | Project Manager | Project Member |
| Xem danh sách đề xuất | ✓ | – |
| Chấp nhận / Chỉnh sửa / Từ chối đề xuất | ✓ | – |

*Lưu ý: quyền xác nhận đề xuất AI thuộc độc quyền của Project Manager trong phạm vi Project tương ứng — Project Member không có quyền này, kể cả khi tín hiệu được trích xuất từ chính nội dung họ trao đổi trong Chat/Meeting. Đây là quy tắc nghiệp vụ cố định, được nhấn mạnh lại tại Mục 7.7.*

**Ràng buộc**

* Không có cơ chế "tự động chấp nhận" (auto-accept) đề xuất AI dưới bất kỳ điều kiện nào (kể cả ngưỡng độ tin cậy cao) trong phạm vi đồ án — mọi đề xuất đều yêu cầu thao tác xác nhận thủ công, đúng ràng buộc tại Mục 2.5.4.
* Một đề xuất chỉ có thể chuyển sang một trong ba trạng thái cuối (Đã chấp nhận / Đã chỉnh sửa / Đã từ chối) và không thể quay lại trạng thái "Chờ xác nhận" sau khi đã xử lý.

### 3.9.6. Liên kết thông tin AI với Project/Task (Traceability & Linking)

**Mô tả**

Mục này đặc tả khả năng truy vết ngược (traceability) — cho phép người dùng, từ một Task bất kỳ được tạo hoặc cập nhật bởi AI, xem lại chính xác nội dung nguồn đã sinh ra đề xuất đó (tin nhắn Chat cụ thể hoặc mốc thời gian trong Meeting Transcript). Đây là yêu cầu thể hiện trực tiếp giá trị cốt lõi của TnTask đã nêu tại Mục 1.3.6 — giảm thao tác chuyển thông tin thủ công giữa các công cụ, đồng thời giúp người dùng tin tưởng vào đề xuất của AI vì luôn xác minh được ngữ cảnh gốc.

**Danh sách yêu cầu chức năng**

**FR-AI-21: Lưu liên kết nguồn gốc khi tạo/cập nhật Task từ AI**

* Mô tả: Khi một Task được tạo mới hoặc cập nhật thông qua bước xác nhận đề xuất AI (FR-AI-17/18, Mục 3.9.5), hệ thống lưu lại thông tin liên kết nguồn gốc gồm: nguồn (source: chat/meeting) và tham chiếu cụ thể (source\_reference) đã có sẵn trong AI Suggestion (theo schema tại 3.9.4).
* Đầu ra: Task lưu kèm một hoặc nhiều bản ghi liên kết nguồn gốc (một Task có thể được cập nhật nhiều lần từ nhiều đề xuất AI khác nhau theo thời gian).

**FR-AI-22: Hiển thị "Nguồn gốc AI" trên giao diện chi tiết Task**

* Mô tả: Tại giao diện chi tiết Task (FR-TASK-03, Mục 3.5.2), hiển thị một khu vực riêng liệt kê các nguồn gốc AI liên quan đến Task đó (nếu có), phân biệt rõ với phần mô tả/bình luận thông thường.
* Đầu ra: Danh sách các lần Task được tạo/cập nhật từ AI, mỗi mục kèm thời điểm, loại tín hiệu gốc (Requirement/Decision/...), và liên kết để xem ngữ cảnh gốc (FR-AI-23).

**FR-AI-23: Điều hướng đến ngữ cảnh gốc**

* Mô tả: Từ một liên kết nguồn gốc hiển thị trên Task, người dùng có thể nhấp để xem lại nội dung gốc:
* Nếu nguồn là Chat → điều hướng đến đúng vị trí tin nhắn trong lịch sử Chat của Project (FR-CHAT-06).
* Nếu nguồn là Meeting → điều hướng đến bản ghi cuộc họp, hiển thị đoạn Transcript quanh mốc thời gian tương ứng (liên kết FR-MEET-06).
* Đầu ra: Người dùng xem được đúng ngữ cảnh đã sinh ra đề xuất, không cần tìm kiếm thủ công trong toàn bộ lịch sử Chat/Meeting.

**FR-AI-24: Gắn dấu hiệu nhận biết Task có nguồn gốc AI trên Kanban Board**

* Mô tả: Các thẻ Task trên Kanban Board (FR-KANBAN-05, Mục 3.6.2) có nguồn gốc từ AI hiển thị một biểu tượng/nhãn nhận diện riêng, giúp phân biệt trực quan với Task được tạo thủ công.

**Ràng buộc**

* Liên kết truy vết là thông tin chỉ đọc đối với người dùng — không cho phép chỉnh sửa hoặc xóa lịch sử nguồn gốc AI đã ghi nhận, nhằm đảm bảo tính toàn vẹn của dữ liệu truy vết.
* Nếu nội dung Chat/Meeting gốc bị xóa sau này (trường hợp hiếm, ví dụ xóa Project), liên kết truy vết có thể không còn dẫn đến dữ liệu gốc — hành vi cụ thể khi đó (ẩn liên kết, hiển thị thông báo "nội dung không còn tồn tại") cần thống nhất ở giai đoạn thiết kế chi tiết.
* Cơ chế này áp dụng như nhau cho cả Chat Intelligence (3.9.2) và Meeting Intelligence (3.9.3), tận dụng đúng cấu trúc source/source\_reference đã chuẩn hóa tại Mục 3.9.4 — không cần logic hiển thị riêng biệt cho từng nguồn ngoài phần điều hướng tại FR-AI-23.

### 3.9.7. AI hỗ trợ tổng hợp báo cáo tiến độ

**Mô tả**

Khác với 3.9.2 và 3.9.3 (trích xuất tín hiệu từ hội thoại), chức năng này sử dụng AI để tổng hợp và diễn giải bằng ngôn ngữ tự nhiên dữ liệu tiến độ đã có sẵn trong hệ thống (Sprint, Task, trạng thái hoàn thành — theo dữ liệu tại Mục 3.4, 3.5), giúp Project Manager có báo cáo nhanh mà không cần tự tổng hợp thủ công. Đây là chức năng độc lập, không phụ thuộc vào Chat/Meeting, tương ứng với Phân hệ 10 trong SOW.

**Danh sách yêu cầu chức năng**

**FR-AI-25: Yêu cầu tạo báo cáo tiến độ theo Sprint/Project**

* Mô tả: Project Manager chọn một Sprint hoặc toàn bộ Project, yêu cầu AI tổng hợp báo cáo tiến độ.
* Đầu vào: Sprint hoặc Project được chọn, khoảng thời gian báo cáo (nếu áp dụng).
* Xử lý: Hệ thống tổng hợp dữ liệu định lượng có sẵn (số Task theo trạng thái, Task quá hạn, phân bố theo Assignee — dữ liệu này không cần AI để tính toán) và gửi kèm ngữ cảnh cho AI Provider để sinh phần diễn giải bằng văn bản tự nhiên (ví dụ nhận xét về tốc độ hoàn thành, các điểm nghẽn đáng chú ý).
* Đầu ra: Bản báo cáo gồm hai phần: số liệu định lượng (do hệ thống tính toán trực tiếp, độ chính xác tuyệt đối) và phần nhận xét/diễn giải do AI sinh ra (mang tính hỗ trợ tham khảo).

**FR-AI-26: Chỉnh sửa báo cáo trước khi lưu/xuất**

* Mô tả: Project Manager có thể chỉnh sửa nội dung phần diễn giải do AI sinh ra trước khi lưu chính thức hoặc chia sẻ, vì đây là nội dung mang tính gợi ý, không bắt buộc giữ nguyên.
* Đầu ra: Báo cáo ở phiên bản cuối cùng theo chỉnh sửa của người dùng, được lưu lại trong hệ thống.

**FR-AI-27: Xem lịch sử báo cáo đã tạo**

* Mô tả: Xem lại danh sách các báo cáo tiến độ đã được tạo trước đó cho một Project, theo thời gian.
* Đầu ra: Danh sách báo cáo kèm thời điểm tạo, Sprint/khoảng thời gian tương ứng.

Bảng quyền hạn

|  |  |  |
| --- | --- | --- |
| Chức năng | Project Manager | Project Member |
| Yêu cầu tạo báo cáo | ✓ | – |
| Chỉnh sửa / Lưu báo cáo | ✓ | – |
| Xem lịch sử báo cáo | ✓ | Xem giới hạn (tùy 7.7) |

**Ràng buộc**

* Phần số liệu định lượng trong báo cáo phải được tính toán trực tiếp từ dữ liệu hệ thống, không được để AI tự suy diễn hoặc làm tròn số liệu — AI chỉ đảm nhiệm phần diễn giải bằng ngôn ngữ tự nhiên, nhằm tránh sai lệch số liệu quan trọng phục vụ quản lý.
* Chức năng này không phụ thuộc vào Chat/Meeting nên không bị ảnh hưởng nếu hai phân hệ đó gặp sự cố hoặc bị cắt giảm theo phương án tại SOW Mục 7 — đây là điểm khác biệt quan trọng so với 3.9.2/3.9.3 cần lưu ý khi đánh giá rủi ro tiến độ dự án.

## **3.10. Quản lý thông báo (Notification)**

3.10.1. Mô tả tổng quan

Phân hệ này chịu trách nhiệm phát sinh và hiển thị thông báo thời gian thực cho người dùng khi có sự kiện đáng chú ý xảy ra trong phạm vi Project mà họ tham gia. Notification là phân hệ tiêu thụ sự kiện (event consumer) từ hầu hết các phân hệ khác trong hệ thống, không tự phát sinh nghiệp vụ riêng.

3.10.2. Danh sách yêu cầu chức năng

**FR-NOTI-01: Phát sinh thông báo theo sự kiện hệ thống**

* Mô tả: Hệ thống tự động tạo thông báo khi phát sinh một trong các sự kiện sau:

|  |  |
| --- | --- |
| Nhóm sự kiện | Ví dụ |
| Task | Được gán làm Assignee, Task sắp đến/quá Deadline, trạng thái Task thay đổi |
| Chat/Comment | Được mention trong tin nhắn hoặc bình luận |
| Meeting | Được mời tham gia cuộc họp, cuộc họp sắp diễn ra |
| AI Assistant | Có đề xuất AI mới đang chờ xác nhận (chỉ gửi cho Project Manager) |
| Workspace/Project | Được mời tham gia Workspace/Project, được thay đổi vai trò |

* Đầu vào: Sự kiện phát sinh từ phân hệ tương ứng (Task, Chat, Meeting, AI, Workspace/Project).
* Đầu ra: Bản ghi thông báo được tạo, gắn với người nhận cụ thể.

**FR-NOTI-02: Đẩy thông báo thời gian thực**

* Mô tả: Thông báo được đẩy đến người dùng ngay khi phát sinh, thông qua kết nối WebSocket, hiển thị dưới dạng biểu tượng/số đếm chưa đọc trên giao diện mà không cần tải lại trang.

**FR-NOTI-03: Xem danh sách thông báo**

* Mô tả: Người dùng xem danh sách thông báo của mình, sắp xếp theo thời gian gần nhất, phân biệt trực quan giữa thông báo đã đọc/chưa đọc.

**FR-NOTI-04: Đánh dấu đã đọc**

* Mô tả: Đánh dấu một hoặc toàn bộ thông báo là đã đọc.

**FR-NOTI-05: Điều hướng từ thông báo đến nội dung liên quan**

* Mô tả: Nhấp vào một thông báo sẽ điều hướng trực tiếp đến Task, Chat, Meeting hoặc đề xuất AI tương ứng đã phát sinh thông báo đó.

**FR-NOTI-06: Tùy chỉnh loại thông báo nhận (tùy chọn mở rộng)**

* Mô tả: Cho phép người dùng bật/tắt nhận thông báo theo từng nhóm sự kiện (ví dụ tắt thông báo Mention nhưng vẫn giữ thông báo Deadline).
* Ghi chú: không thuộc nhóm chức năng lõi bắt buộc, có thể cắt giảm nếu ảnh hưởng tiến độ.

3.10.3. Bảng quyền hạn

|  |  |  |
| --- | --- | --- |
| Chức năng | Project Manager | Project Member |
| Nhận thông báo Task/Chat/Meeting | ✓ | ✓ |
| Nhận thông báo đề xuất AI chờ xác nhận | ✓ | – |
| Xem/Đánh dấu đã đọc thông báo của mình | ✓ | ✓ |

3.10.4. Ràng buộc

Notification không lưu trữ lại dữ liệu nghiệp vụ gốc (nội dung Task, tin nhắn...) mà chỉ giữ tham chiếu đến đối tượng phát sinh sự kiện, nhằm tránh trùng lặp dữ liệu với các phân hệ nguồn (Task – 3.5, Chat – 3.7, Meeting – 3.8, AI Assistant – 3.9).

## **3.11. Bảng điều khiển và báo cáo (Dashboard and Reporting)**

3.11.1. Mô tả tổng quan

Phân hệ này cung cấp cái nhìn tổng quan trực quan về tình trạng dự án, tổng hợp dữ liệu đã có từ các phân hệ Sprint (3.4), Task (3.5) và Kanban (3.6). Đây là phân hệ chỉ đọc và tổng hợp (read/aggregate), không định nghĩa dữ liệu nghiệp vụ mới. (Chức năng AI hỗ trợ tổng hợp báo cáo bằng ngôn ngữ tự nhiên đã đặc tả riêng tại Mục 3.9.7, không lặp lại tại đây.)

3.11.2. Danh sách yêu cầu chức năng

**FR-DASH-01: Dashboard tổng quan Project**

* Mô tả: Hiển thị số liệu tổng hợp của một Project: tổng số Task theo từng trạng thái, số Task quá hạn, số Sprint đang hoạt động, tỷ lệ hoàn thành tổng thể.
* Đầu ra: Giao diện tổng quan dạng số liệu/biểu đồ, cập nhật theo dữ liệu Task/Sprint hiện có.

**FR-DASH-02: Thống kê Task theo thành viên**

* Mô tả: Hiển thị khối lượng công việc của từng thành viên trong Project (số Task đang thực hiện, đã hoàn thành, quá hạn), giúp Project Manager cân đối phân công.

**FR-DASH-03: Thống kê tiến độ theo Sprint**

* Mô tả: Biểu đồ hoặc số liệu thể hiện tiến độ hoàn thành Task qua từng Sprint, hỗ trợ so sánh hiệu suất giữa các Sprint (liên kết dữ liệu FR-SPR-08, Mục 3.4.2).

**FR-DASH-04: Bộ lọc theo thời gian và phạm vi**

* Mô tả: Cho phép chọn khoảng thời gian hoặc Sprint cụ thể để xem số liệu tương ứng, thay vì chỉ xem tổng toàn bộ Project.

**FR-DASH-05: Xuất báo cáo (Export)**

* Mô tả: Xuất số liệu Dashboard ra định dạng tệp (ví dụ PDF/Excel) để lưu trữ hoặc chia sẻ ngoài hệ thống.

*Ghi chú: đây là chức năng hỗ trợ, có thể cân nhắc cắt giảm theo phương án ưu tiên tại SOW Mục 7 nếu ảnh hưởng tiến độ.*

3.11.3. Bảng quyền hạn

|  |  |  |
| --- | --- | --- |
| Chức năng | Project Manager | Project Member |
| Xem Dashboard tổng quan Project | ✓ | Xem giới hạn\* |
| Xem thống kê theo thành viên | ✓ | Chỉ xem số liệu của bản thân |
| Xuất báo cáo | ✓ | – |

Chi tiết mức độ "xem giới hạn" của Project Member (ví dụ có thấy khối lượng công việc của thành viên khác hay không) cần xác nhận cụ thể tại Mục 7.3/7.4 ở giai đoạn thiết kế chi tiết.

3.11.4. Ràng buộc

Toàn bộ số liệu hiển thị tại Dashboard được tính toán trực tiếp từ dữ liệu Task/Sprint hiện có trong hệ thống (không qua AI), đảm bảo độ chính xác tuyệt đối — nhất quán với nguyên tắc đã nêu tại Mục 3.9.7 rằng AI chỉ đảm nhiệm phần diễn giải văn bản, không đảm nhiệm tính toán số liệu.

## **3.12. Quản trị hệ thống (Administration)**

3.12.1. Mô tả tổng quan

Phân hệ này dành riêng cho vai trò System Administrator (Mục 2.3.1), phục vụ việc quản lý người dùng và cấu hình ở cấp toàn hệ thống, tách biệt hoàn toàn khỏi phạm vi nghiệp vụ của từng Workspace/Project.

3.12.2. Danh sách yêu cầu chức năng

**FR-ADMIN-01: Xem danh sách và chi tiết người dùng hệ thống (kèm vai trò dự án)**

* Mô tả: System Administrator xem danh sách tất cả tài khoản đã đăng ký, kèm trạng thái (đang hoạt động/bị khóa), thời gian tạo, hỗ trợ tìm kiếm/lọc theo email, họ tên, trạng thái. Khi xem chi tiết một tài khoản, hệ thống cho phép xem danh sách các Workspace và Project mà người dùng đó đang tham gia cùng vai trò tương ứng (ở chế độ Chỉ đọc – Read-only Audit View) nhằm phục vụ kiểm toán phân quyền và quy trình bàn giao/thu hồi tài khoản (Offboarding).

Đầu ra: Danh sách người dùng; giao diện xem chi tiết tài khoản kèm danh mục Workspace/Project tham gia và vai trò tương ứng (Read-only).

**FR-ADMIN-02: Khóa / Mở khóa tài khoản người dùng**

* Mô tả: Vô hiệu hóa tạm thời khả năng đăng nhập của một tài khoản (ví dụ vi phạm quy định), hoặc khôi phục lại.
* Xử lý: Tài khoản bị khóa không thể đăng nhập (FR-AUTH-03 từ chối) nhưng dữ liệu liên quan (Task, Chat...) vẫn được giữ nguyên.

**FR-ADMIN-03: Xóa tài khoản người dùng**

* Mô tả: Xóa vĩnh viễn một tài khoản khỏi hệ thống.
* Điều kiện: Cần xác nhận rõ ràng; hành vi đối với dữ liệu người dùng đã tạo trước đó (Task, tin nhắn Chat...) cần được quy định cụ thể (giữ lại dưới dạng "người dùng đã xóa" hay xóa toàn bộ) tại giai đoạn thiết kế dữ liệu (liên kết Mục 6.4).

**FR-ADMIN-04: Xem tổng quan hệ thống (System Overview)**

* Mô tả: Hiển thị số liệu tổng quan ở cấp hệ thống: tổng số người dùng, tổng số Workspace/Project đang hoạt động.

*Ghi chú: đây là dashboard cấp hệ thống, khác với Dashboard cấp Project tại Mục 3.11.*

3.12.3. Bảng quyền hạn

|  |  |  |  |
| --- | --- | --- | --- |
| Chức năng | System Administrator | Project Manager | Project Member |
| Quản lý tài khoản người dùng toàn hệ thống | ✓ | – | – |
| Xem tổng quan hệ thống | ✓ | – | – |

3.12.4. Ràng buộc

System Administrator không có quyền mặc định truy cập hoặc can thiệp vào nội dung dữ liệu nghiệp vụ bên trong một Workspace/Project cụ thể (chi tiết Task, tin nhắn Chat, biên bản cuộc họp, đề xuất AI...) trừ khi được cấp quyền bổ sung theo cơ chế thành viên. Tuy nhiên, System Administrator được phép xem siêu dữ liệu phân quyền (Metadata: danh sách Workspace/Project tham gia và vai trò được gán) ở chế độ Chỉ đọc (Read-only) nhằm phục vụ công tác quản trị, bảo mật và kiểm toán tài khoản — đảm bảo đúng ranh giới RBAC hai tầng đã thiết lập tại Mục 2.3.1 và 7.1.

## **3.13. Activity Log**

3.13.1. Mô tả tổng quan

Phân hệ này ghi nhận nhật ký các hoạt động quan trọng diễn ra trong phạm vi một Project, phục vụ mục đích theo dõi minh bạch và tra cứu lịch sử thao tác — khác với Notification (3.10) ở chỗ Activity Log là bản ghi lịch sử đầy đủ, không có tính chất "đẩy" theo thời gian thực đến người dùng cụ thể.

3.13.2. Danh sách yêu cầu chức năng

**FR-LOG-01: Ghi nhận hoạt động vào nhật ký**

* Mô tả: Hệ thống tự động ghi lại các hành động quan trọng trong Project, bao gồm (không giới hạn): tạo/xóa Task, thay đổi trạng thái Task, gán/đổi Assignee, tạo/kết thúc Sprint, thêm/loại bỏ thành viên, xác nhận đề xuất AI (liên kết 3.9.5).
* Đầu vào: Sự kiện phát sinh từ các phân hệ nghiệp vụ tương ứng.
* Đầu ra: Bản ghi log gồm: người thực hiện, hành động, đối tượng bị tác động, thời gian.

**FR-LOG-02: Xem nhật ký hoạt động theo Project**

* Mô tả: Xem danh sách hoạt động theo thứ tự thời gian trong phạm vi một Project.
* Đầu ra: Danh sách log, hỗ trợ lọc theo loại hành động, người thực hiện, khoảng thời gian.

**FR-LOG-03: Xem nhật ký hoạt động theo Task cụ thể**

* Mô tả: Xem lịch sử thay đổi của riêng một Task (đã có đề cập tại FR-TASK-03, Mục 3.5.2 — mục này bổ sung góc nhìn tổng hợp toàn Project).

3.13.3. Bảng quyền hạn

|  |  |  |
| --- | --- | --- |
| Chức năng | Project Manager | Project Member |
| Xem nhật ký hoạt động toàn Project | ✓ | Xem giới hạn (tùy 7.3) |
| Xem nhật ký của Task cụ thể | ✓ | ✓ (Task liên quan) |

3.13.4. Ràng buộc

Activity Log là dữ liệu chỉ ghi, không cho chỉnh sửa hoặc xóa bởi người dùng thông thường, nhằm đảm bảo tính toàn vẹn phục vụ tra cứu và minh bạch trách nhiệm.

## **3.14. Search & Filter**

3.14.1. Mô tả tổng quan

Phân hệ này cung cấp cơ chế tìm kiếm và lọc dữ liệu dùng chung cho các phân hệ khác (Task/Kanban tại 3.5/3.6, Chat tại 3.7...), tránh việc mỗi phân hệ tự xây dựng cơ chế tìm kiếm riêng biệt.

3.14.2. Danh sách yêu cầu chức năng

**FR-SEARCH-01: Tìm kiếm Task theo từ khóa**

* Mô tả: Tìm kiếm Task theo tiêu đề hoặc mô tả trong phạm vi một Project.
* Đầu ra: Danh sách Task khớp từ khóa.

**FR-SEARCH-02: Lọc Task theo nhiều tiêu chí kết hợp**

* Mô tả: Lọc Task theo trạng thái, Assignee, Priority, Sprint, khoảng Deadline — có thể kết hợp nhiều tiêu chí cùng lúc.

*Ghi chú: đây là nền tảng kỹ thuật dùng chung với FR-KANBAN-04 (Mục 3.6.2), tránh xây dựng trùng lặp.*

**FR-SEARCH-03: Tìm kiếm Project**

* Mô tả: Tìm kiếm Project theo tên trong phạm vi Workspace mà người dùng tham gia.

**FR-SEARCH-04: Tìm kiếm trong Chat**

* Mô tả: Tìm kiếm tin nhắn theo từ khóa trong phạm vi lịch sử Chat của một Project.

3.14.3. Ràng buộc

Kết quả tìm kiếm/lọc luôn bị giới hạn trong phạm vi dữ liệu mà người dùng có quyền truy cập (theo RBAC tại 7.1) — không trả về kết quả từ Project mà người dùng không phải thành viên.

# **4. YÊU CẦU VỀ GIAO DIỆN BÊN NGOÀI**

## **4.1. Giao diện người dùng**

Hệ thống cung cấp giao diện Web, thiết kế theo hướng đơn giản, trực quan, phù hợp với người dùng không chuyên về kỹ thuật (đặc biệt là Project Manager và Project Member, theo đặc điểm tại Mục 2.3). Một số nguyên tắc chính:

* Giao diện chia theo ngữ cảnh làm việc: Workspace → Project → Sprint/Kanban, giúp người dùng luôn xác định rõ mình đang thao tác trong phạm vi nào (liên kết cấu trúc phân cấp tại 1.3.3).
* Các khu vực có cập nhật thời gian thực (Kanban, Chat, Notification) cần có chỉ báo trực quan khi dữ liệu thay đổi (không yêu cầu người dùng tải lại trang).
* Giao diện xác nhận đề xuất AI (Mục 3.9.5) cần trình bày rõ ràng, phân biệt dễ dàng giữa dữ liệu do AI đề xuất và dữ liệu đã được xác nhận chính thức, tránh gây nhầm lẫn cho Project Manager.
* Ưu tiên hiển thị tốt trên trình duyệt máy tính (Desktop); khả năng đáp ứng trên thiết bị di động là mong muốn nhưng không bắt buộc (theo Mục 2.4.1).

## **4.2. Giao diện phần mềm**

Hệ thống được xây dựng theo mô hình Client – Server, giao tiếp giữa Frontend và Backend thông qua RESTful API (dữ liệu dạng JSON) cho các thao tác nghiệp vụ thông thường, và WebSocket cho các chức năng cần cập nhật thời gian thực (Kanban – 3.6, Chat – 3.7, Notification – 3.10). Tài liệu API được cung cấp thông qua Swagger/OpenAPI để phục vụ phát triển và kiểm thử (theo công nghệ đã xác định tại Mục 2.5.2). *Đặc tả chi tiết từng endpoint không thuộc phạm vi tài liệu SRS này mà thuộc tài liệu thiết kế kỹ thuật riêng.*

## **4.3. Giao diện giao tiếp**

* HTTPS/TLS: toàn bộ giao tiếp giữa Client và Server được mã hóa (ràng buộc tại Mục 2.5.3).
* WebSocket (WSS): phục vụ giao tiếp hai chiều thời gian thực cho Kanban, Chat, Notification.
* Giao tiếp với dịch vụ bên ngoài: hệ thống gọi API của AI Provider và JaaS thông qua giao thức HTTPS, được thực hiện từ phía Backend, không lộ thông tin xác thực ra Frontend (ràng buộc tại Mục 2.5.3).

## **4.4. Các dịch vụ bên ngoài**

4.4.1. Giao diện với AI Provider

Hệ thống tích hợp với Google Gemini API hoặc OpenAI API để cung cấp năng lực xử lý ngôn ngữ tự nhiên cho AI Assistant (Mục 3.9). Việc gọi API được thực hiện hoàn toàn từ Backend; kết quả trả về được kiểm tra định dạng trước khi sử dụng (ràng buộc tại Mục 2.5.4). Lớp giao tiếp này được thiết kế theo hướng có thể thay thế nhà cung cấp mà không ảnh hưởng đến logic nghiệp vụ xử lý kết quả.

4.4.2. Giao diện với dịch vụ Video Conference (JaaS)

Hệ thống tích hợp JaaS (Jitsi as a Service) thông qua SDK/iframe được nhúng trực tiếp trong giao diện TnTask, phục vụ chức năng Meeting (Mục 3.8). Việc thu thập Recording/Transcript sau cuộc họp phụ thuộc vào khả năng của gói dịch vụ JaaS đang sử dụng (phụ thuộc đã ghi nhận tại Mục 2.6.2).

# **5. YÊU CẦU PHI CHỨC NĂNG**

## **5.1. Hiệu năng**

|  |  |
| --- | --- |
| Mã | Yêu cầu |
| NFR-PERF-01 | Độ trễ đồng bộ trạng thái Task trên Kanban Board giữa các người dùng không vượt quá 1 giây (theo tiêu chí nghiệm thu tại SOW). |
| NFR-PERF-02 | Thời gian phản hồi cho các thao tác CRUD cơ bản (Task, Sprint, Project) không vượt quá 2 giây trong điều kiện mạng và tải bình thường. |
| NFR-PERF-03 | Thời gian AI Assistant trả về kết quả trích xuất (Chat/Meeting Intelligence) nằm trong ngưỡng chấp nhận được đối với xử lý bất đồng bộ (không yêu cầu thời gian thực tuyệt đối, do phụ thuộc vào độ trễ của AI Provider — Mục 2.6.2). |
| NFR-PERF-04 | Hệ thống đáp ứng tốt với số lượng người dùng đồng thời ở quy mô thử nghiệm/trình diễn (theo giới hạn tại Mục 2.4.5), không yêu cầu tối ưu cho quy mô lớn. |

## **5.2. Bảo mật**

|  |  |
| --- | --- |
| Mã | Yêu cầu |
| NFR-SEC-01 | Mật khẩu người dùng được băm bằng BCrypt hoặc Argon2 trước khi lưu trữ. |
| NFR-SEC-02 | Xác thực người dùng qua JWT (Access Token + Refresh Token); toàn bộ API yêu cầu xác thực đều phải kiểm tra token hợp lệ. |
| NFR-SEC-03 | Áp dụng RBAC hai tầng (Workspace/Project), kiểm tra quyền theo từng resource cụ thể, ngăn chặn truy cập chéo dữ liệu giữa các Project (ràng buộc tại 2.5.3, 3.3.5). |
| NFR-SEC-04 | Toàn bộ giao tiếp Client–Server được mã hóa qua HTTPS/TLS. |
| NFR-SEC-05 | Thông tin nhạy cảm (API Key AI Provider, JaaS, thông tin kết nối CSDL) được lưu trữ dưới dạng biến môi trường, không hard-code trong mã nguồn. |
| NFR-SEC-06 | Dữ liệu gửi đến AI Provider được kiểm soát phạm vi theo Project, không rò rỉ dữ liệu giữa các Project khác nhau (ràng buộc tại 2.5.4). |

## **5.3. Tính dễ sử dụng**

|  |  |
| --- | --- |
| Mã yêu cầu | Yêu cầu |
| NFR-USA-01 | Giao diện trực quan, không yêu cầu người dùng phải đào tạo chuyên sâu để sử dụng các chức năng cơ bản (Task, Kanban, Chat). |
| NFR-USA-02 | Giao diện xác nhận đề xuất AI (Mục 3.9.5) trình bày rõ ràng, dễ phân biệt giữa dữ liệu đề xuất và dữ liệu đã xác nhận. |
| NFR-USA-03 | Thông báo lỗi hiển thị rõ ràng, dễ hiểu, hướng dẫn người dùng cách khắc phục khi có thể. |

## **5.4. Độ tin cậy**

|  |  |
| --- | --- |
| Mã | Yêu cầu |
| NFR-REL-01 | Tại thời điểm nghiệm thu cuối cùng, hệ thống không tồn tại lỗi ở mức Critical hoặc High (theo tiêu chí nghiệm thu tại SOW). |
| NFR-REL-02 | Các thao tác ghi dữ liệu quan trọng (tạo/cập nhật Task, xác nhận đề xuất AI) phải đảm bảo tính toàn vẹn — không để dữ liệu ở trạng thái không nhất quán nếu thao tác thất bại giữa chừng. |
| NFR-REL-03 | Khi AI Provider hoặc JaaS gặp sự cố, hệ thống ghi nhận lỗi rõ ràng và không làm ảnh hưởng đến các chức năng cốt lõi khác (Task, Sprint, Kanban) — đúng nguyên tắc tách biệt module tại Mục 2.5.1. |

## **5.5. Tính sẵn sàng**

|  |  |
| --- | --- |
| Mã | Yêu cầu |
| NFR-AVA-01 | Hệ thống có khả năng truy cập được qua Internet trong suốt thời gian trình diễn/bảo vệ đồ án (theo Mục 2.5.6). |
| NFR-AVA-02 | Không yêu cầu tỷ lệ uptime ở mức doanh nghiệp (ví dụ 99.9%); mức sẵn sàng phù hợp môi trường thử nghiệm là đủ đáp ứng (theo giới hạn tại Mục 2.4.5). |

## **5.6. Khả năng bảo trì**

|  |  |
| --- | --- |
| Mã | Yêu cầu |
| NFR-MAINT-01 | Mã nguồn tổ chức theo kiến trúc Modular Monolith với ranh giới module rõ ràng (đặc biệt module AI và Meeting), hỗ trợ khả năng tách thành Microservices trong tương lai (Mục 2.5.1). |
| NFR-MAINT-02 | Lớp tích hợp AI Provider và JaaS được tách biệt khỏi logic nghiệp vụ, cho phép thay đổi nhà cung cấp mà không ảnh hưởng các phân hệ khác. |
| NFR-MAINT-03 | Có tài liệu hướng dẫn cài đặt và vận hành (README) đi kèm mã nguồn. |
| NFR-MAINT-04 | Mỗi thay đổi đưa vào nhánh phát hành (`main`) phải tự động qua kiểm thử backend, build frontend (kiểm tra kiểu), kiểm tra i18n và build Docker trước khi tạo bản phát hành (GitHub Actions). |
| NFR-MAINT-05 | Bản phát hành được đóng gói thành image gắn tag theo commit và tự động triển khai lên máy chủ; sau triển khai có smoke test qua URL công khai (health + trang chủ). |
| NFR-MAINT-06 | Khi triển khai hoặc smoke test thất bại, hệ thống tự rollback về image trước đó; có thể triển khai lại thủ công một tag cũ. Migration CSDL phải tương thích ngược một phiên bản vì rollback không hoàn tác schema. |

## **5.7. Khả năng mở rộng**

|  |  |
| --- | --- |
| Mã | Yêu cầu |
| NFR-SCAL-01 | Thiết kế dữ liệu và module cho phép bổ sung thêm loại tín hiệu AI mới (ngoài 6 loại đã định nghĩa tại 3.9.4) mà không phải thay đổi cấu trúc lõi. |
| NFR-SCAL-02 | Hệ thống không đặt mục tiêu mở rộng quy mô lớn (hàng nghìn/triệu người dùng đồng thời) trong phạm vi đồ án hiện tại (theo giới hạn tại Mục 1.2.4). |

# **6. YÊU CẦU VỀ DỮ LIỆU**

## **6.1. Các thực thể dữ liệu**

Dưới đây là các thực thể dữ liệu chính của hệ thống, tổng hợp từ các phân hệ đã đặc tả tại Mục 3. Mục này chỉ liệt kê ở mức khái niệm (tên thực thể và mô tả ngắn gọn); thiết kế chi tiết thuộc tính, kiểu dữ liệu, khóa chính/khóa ngoại thuộc về tài liệu thiết kế CSDL (ERD) riêng, không thuộc phạm vi SRS.

|  |  |  |
| --- | --- | --- |
| Thực thể | Mô tả | Phân hệ liên quan |
| User | Tài khoản người dùng | 3.1 |
| Workspace | Không gian làm việc | 3.2 |
| Project | Dự án trong Workspace | 3.3 |
| ProjectMember | Quan hệ thành viên – vai trò trong Project | 3.3 |
| Sprint | Chu kỳ làm việc trong Project | 3.4 |
| Task | Đơn vị công việc | 3.5 |
| Subtask | Công việc con thuộc Task | 3.5 |
| ChatMessage | Tin nhắn/bình luận | 3.7 |
| Meeting | Cuộc họp | 3.8 |
| MeetingTranscript | Nội dung ghi âm/chuyển văn bản của cuộc họp | 3.8, 3.9.3 |
| AISuggestion | Đề xuất do AI trích xuất, chờ xác nhận | 3.9.4 |
| AITraceLink | Liên kết truy vết giữa Task và nguồn gốc AI | 3.9.6 |
| Notification | Thông báo | 3.10 |
| ActivityLog | Nhật ký hoạt động | 3.13 |

## **6.2. Mối quan hệ giữa các dữ liệu**

Mối quan hệ giữa các thực thể tuân theo đúng cấu trúc phân cấp và nghiệp vụ đã mô tả xuyên suốt Mục 3:

* Workspace (1) – (n) Project: một Workspace chứa nhiều Project; một Project thuộc duy nhất một Workspace (3.3.6).
* Project (1) – (n) Sprint, (n) ProjectMember: một Project có nhiều Sprint và nhiều thành viên với vai trò độc lập theo từng Project (3.3.2).
* Sprint (1) – (n) Task: một Task thuộc một Sprint hoặc chưa gán Sprint (Backlog).
* Task (1) – (n) Subtask: quan hệ 2 cấp, không lồng sâu hơn (3.5.7).
* Task (n) – (n) Task (Dependency): quan hệ phụ thuộc giữa các Task (FR-TASK-09).
* Project (1) – (n) ChatMessage, (n) Meeting: dữ liệu Chat và Meeting cô lập theo từng Project (3.3.5).
* ChatMessage / MeetingTranscript (1) – (n) AISuggestion: một đoạn Chat/Transcript có thể sinh ra nhiều đề xuất AI (3.9.2, 3.9.3).
* AISuggestion (1) – (0..1) Task, (1) – (1) AITraceLink: một đề xuất, sau khi xác nhận, liên kết đến đúng một Task và lưu lại đường dẫn truy vết nguồn gốc (3.9.5, 3.9.6).
* User (1) – (n) Notification, (n) ActivityLog: một người dùng có nhiều thông báo và là chủ thể của nhiều bản ghi nhật ký hoạt động.

## **6.3. Kiểm tra và ràng buộc dữ liệu**

* Email của User phải duy nhất trong toàn hệ thống (liên kết FR-AUTH-01).
* Ngày kết thúc Sprint phải sau ngày bắt đầu (FR-SPR-01).
* Một Task chỉ thuộc về đúng một Project; Subtask chỉ thuộc về đúng một Task cha.
* Vai trò của một User trong một Project/Workspace là duy nhất tại một thời điểm (không giữ đồng thời hai vai trò khác nhau trong cùng phạm vi).
* AISuggestion bắt buộc phải có đầy đủ các trường quy định tại Unified Extraction Schema (Mục 3.9.4) trước khi được lưu và hiển thị cho người dùng.
* Mọi bản ghi dữ liệu nghiệp vụ quan trọng (Task, Sprint, Project...) cần lưu thời điểm tạo/cập nhật để phục vụ Activity Log (3.13) và báo cáo (3.11).

## **6.4. Lưu trữ dữ liệu**

Dữ liệu nghiệp vụ chính được lưu trữ trong PostgreSQL; dữ liệu tạm thời/cache (ví dụ phiên WebSocket, rate limit AI) sử dụng Redis — theo công nghệ đã xác định tại Mục 2.5.2. Đối với việc xóa các thực thể cấp cao (Workspace, Project – FR-WS-05, FR-PRJ-06), cơ chế xóa mềm (soft delete) hay xóa cứng (hard delete) cụ thể được quyết định ở giai đoạn thiết kế CSDL chi tiết, không thuộc phạm vi SRS; nguyên tắc chung là ưu tiên xóa mềm đối với dữ liệu có giá trị tra cứu lịch sử (Task, ActivityLog, AITraceLink) nhằm không phá vỡ khả năng truy vết đã đặc tả tại Mục 3.9.6.

## **6.5. Sao lưu và phục hồi dữ liệu**

Do hệ thống vận hành ở quy mô thử nghiệm/trình diễn (Mục 2.4.5), cơ chế sao lưu áp dụng ở mức cơ bản: sao lưu PostgreSQL bằng `pg_dump` mỗi đêm và trước mỗi lần triển khai (kèm thư mục `uploads/`), xoay vòng 7 bản ngày + 4 bản tuần trên máy chủ EC2, đồng thời mã hoá bằng `age` và đẩy lên Amazon S3 riêng tư (khoá giải mã giữ ngoài máy chủ, cảnh báo qua healthchecks.io). Quy trình khôi phục đã được diễn tập (RPO ≤ 24 giờ, RTO ≤ 30 phút) và mô tả tại `docs/RUNBOOK.md`; không yêu cầu xây dựng hệ thống backup/disaster-recovery riêng ở mức doanh nghiệp. Dữ liệu quan trọng cần ưu tiên khả năng phục hồi bao gồm: Task/Sprint/Project (dữ liệu nghiệp vụ cốt lõi) và AITraceLink (đảm bảo tính toàn vẹn truy vết).

# **QUY TẮC NGHIỆP VỤ VÀ RÀNG BUỘC HỆ THỐNG**

Mục này tổng hợp và làm rõ các quy tắc nghiệp vụ đã được tham chiếu rải rác trong Mục 3, trình bày dưới dạng quy tắc tường minh (business rule), có mã định danh riêng để phục vụ tra cứu và Ma trận truy vết (Mục 9). Các quy tắc tại đây không lặp lại đặc tả luồng xử lý đã có ở Mục 3, mà tập trung trả lời câu hỏi "được phép / không được phép làm gì trong trường hợp nào".

## **Quy tắc kiểm soát quyền truy cập**

**BR-ACL-01:** Hệ thống áp dụng RBAC hai tầng: (1) vai trò cấp hệ thống — System Administrator; (2) vai trò cấp Workspace/Project — Project Manager hoặc Project Member, được gán độc lập theo từng Workspace/Project cụ thể (một người có thể là PM ở Project này, Member ở Project khác — theo 3.3.2).

**BR-ACL-02:** Mọi request đến tài nguyên (Task, Sprint, Chat, Meeting...) phải được kiểm tra quyền theo đúng phạm vi Project/Workspace chứa tài nguyên đó, không dựa trên vai trò toàn cục của người dùng.

**BR-ACL-03:** System Administrator không có quyền mặc định truy cập vào nội dung dữ liệu nghiệp vụ bên trong một Project cụ thể (nội dung Task, tin nhắn Chat, biên bản cuộc họp, đề xuất AI). Tuy nhiên, System Administrator được phép xem siêu dữ liệu phân quyền (Metadata: danh sách dự án tham gia và vai trò tương ứng) ở chế độ Chỉ đọc (Read-only) phục vụ kiểm toán bảo mật và hỗ trợ kỹ thuật (3.12.2, 3.12.4).

**BR-ACL-04:** Workspace Owner có quyền truy cập mặc định vào mọi Project trong Workspace của mình, kể cả khi không được thêm trực tiếp làm thành viên Project (3.3.6).

**BR-ACL-05:** Người dùng không phải thành viên của một Project thì không được truy cập bất kỳ dữ liệu nào thuộc Project đó (Task, Sprint, Chat, Meeting, Dashboard, AI Suggestion) — áp dụng cho cả truy vấn trực tiếp lẫn kết quả tìm kiếm (3.14.3).

## **Quy tắc về không gian làm việc**

**BR-WS-01:** Người tạo Workspace mặc định là Workspace Owner và không thể bị hạ quyền hoặc loại bỏ nếu là Owner duy nhất, nhằm tránh Workspace không có người chịu trách nhiệm quản lý (3.2.2).

**BR-WS-02:** Workspace Owner phải chuyển quyền sở hữu cho thành viên khác trước khi tự rời khỏi Workspace (FR-WS-11).

**BR-WS-03:** Khi một thành viên bị loại khỏi Workspace, họ đồng thời mất quyền truy cập vào toàn bộ Project thuộc Workspace đó; các Task đang gán cho họ vẫn giữ nguyên trong lịch sử nhưng cần được đánh dấu "cần phân công lại" (FR-WS-10).

**BR-WS-04:** Xóa Workspace là thao tác không thể hoàn tác, kéo theo xóa toàn bộ Project, Sprint, Task, Chat, Meeting và dữ liệu AI liên quan (FR-WS-05); hệ thống bắt buộc yêu cầu xác nhận rõ ràng trước khi thực hiện.

## **Quy tắc về dự án**

**BR-PRJ-01:** Vai trò của một người dùng trong một Project là độc lập với vai trò của họ ở Workspace hoặc ở các Project khác trong cùng Workspace (3.3.2).

**BR-PRJ-02:** Chỉ thành viên đã thuộc Workspace mới có thể được thêm vào Project trong Workspace đó (FR-PRJ-07) — không mời trực tiếp người ngoài Workspace vào một Project.

**BR-PRJ-03:** Khi một thành viên bị loại khỏi Project, các Task đang gán cho họ được giữ nguyên trong lịch sử (phục vụ Activity Log, 3.13) nhưng cần đánh dấu cần phân công lại Assignee.

**BR-PRJ-04:** Project ở trạng thái "Đã lưu trữ" (Archived) không cho phép tạo mới Sprint/Task, nhưng vẫn cho phép xem toàn bộ dữ liệu lịch sử (3.3.3).

**BR-PRJ-05:** Dữ liệu của một Project (Task, Chat, Meeting, AI Suggestion) là ranh giới cô lập tuyệt đối — không được truy vấn, hiển thị hay gửi lẫn sang AI Provider cùng dữ liệu của Project khác (3.3.5).

## **Quy tắc về công việc**

**BR-TASK-01:** Project Manager có toàn quyền trên mọi Task trong Project mình quản lý; Project Member chỉ được cập nhật Task mà mình là Assignee, và bị giới hạn một số trường (không tự đổi Assignee hoặc Priority của chính mình) (3.5.5).

**BR-TASK-02:** Chỉ Project Manager có quyền gán/thay đổi Assignee và thiết lập Dependency giữa các Task (FR-TASK-05, FR-TASK-09).

**BR-TASK-03:** Task có Subtask chưa hoàn thành không bị chặn cứng khi chuyển trạng thái "Done" — quyết định là gợi ý mềm (soft suggestion) từ hệ thống, không tự động ép buộc (FR-SUBTASK-05, đã nêu rõ lý do tại 3.5.3).

**BR-TASK-04:** Khi Task B phụ thuộc vào Task A (Dependency) mà Task A chưa "Done", hệ thống cảnh báo (không chặn cứng) nếu người dùng cố chuyển Task B sang "In Progress" (FR-TASK-09).

**BR-TASK-05:** Subtask chỉ tồn tại tối đa 2 cấp (Task → Subtask), không cho phép Subtask có Subtask con (3.5.7).

**BR-TASK-06:** Task được tạo/cập nhật từ đề xuất AI phải tuân theo đúng quy trình xác nhận tại 3.9.5, không có ngoại lệ bỏ qua bước xác nhận dù nội dung đề xuất có vẻ rõ ràng đến đâu.

## **Quy tắc về trao đổi**

**BR-CHAT-01:** Chat và bình luận Task chỉ tồn tại trong phạm vi một Project, không có kênh trao đổi liên-Project hoặc tin nhắn trực tiếp (DM) ngoài phạm vi Project (2.2.3, 3.7.1).

**BR-CHAT-02:** Mọi thành viên Project có quyền ngang nhau trong việc gửi tin nhắn/bình luận, mention, chia sẻ tệp (3.7.3) — không phân biệt PM/Member ở mức thao tác cơ bản này.

**BR-CHAT-03:** Nội dung Chat trong phạm vi một Project là nguồn dữ liệu hợp lệ duy nhất được phép gửi cho AI Extraction Engine khi phân tích Chat Intelligence của Project đó (3.9.2).

## **Quy tắc về cuộc họp**

**BR-MEET-01:** Chỉ thành viên được mời mới có quyền tham gia một cuộc họp cụ thể (FR-MEET-02).

**BR-MEET-02:** Việc thu thập Recording/Transcript diễn ra tự động sau khi cuộc họp kết thúc, không yêu cầu thao tác thủ công; nếu thất bại, cuộc họp vẫn được lưu thông tin cơ bản nhưng đánh dấu "không có dữ liệu phân tích AI" (FR-MEET-05, FR-AI-07).

**BR-MEET-03:** Meeting Intelligence chỉ được kích hoạt sau khi Transcript ở trạng thái "Hoàn tất"; không phân tích khi Transcript đang xử lý hoặc thất bại (3.9.3).

## **Quy tắc về AI**

**BR-AI-01 (Human-in-the-loop — quy tắc trung tâm):** Mọi đề xuất do AI Assistant sinh ra (tạo Task, cập nhật thuộc tính, ghi nhận Decision/Risk...) không được tự động ghi nhận vào hệ thống dưới bất kỳ điều kiện nào, kể cả khi AI báo cáo độ tin cậy cao. Chỉ có hành động xác nhận thủ công của Project Manager (Chấp nhận/Chỉnh sửa/Từ chối — 3.9.5) mới làm thay đổi dữ liệu chính thức.

**BR-AI-02:** Quyền xác nhận đề xuất AI là độc quyền của Project Manager trong đúng phạm vi Project phát sinh đề xuất đó; Project Member không có quyền này kể cả khi chính họ là người tạo ra nội dung Chat/phát biểu trong Meeting làm phát sinh đề xuất.

**BR-AI-03**: Dữ liệu gửi đến AI Provider (nội dung Chat, Meeting Transcript) chỉ giới hạn trong phạm vi một Project tại một thời điểm, tuyệt đối không trộn dữ liệu giữa các Project khác nhau (đồng nhất với BR-PRJ-05).

**BR-AI-04:** Kết quả trả về từ AI Provider phải được xác thực đúng cấu trúc Unified Extraction Schema (3.9.4) trước khi hiển thị; kết quả sai định dạng bị loại bỏ, không hiển thị cho người dùng dưới dạng dữ liệu không đầy đủ.

**BR-AI-05:** Một đề xuất AI, sau khi đã được xử lý (Chấp nhận/Chỉnh sửa/Từ chối), không thể quay lại trạng thái "Chờ xác nhận" (3.9.5).

**BR-AI-06:** Liên kết truy vết nguồn gốc AI (AITraceLink) gắn với một Task là dữ liệu chỉ đọc, không được chỉnh sửa hoặc xóa bởi người dùng thông thường (3.9.6).

**BR-AI-07:** Phần số liệu định lượng trong báo cáo tiến độ (3.9.7) phải được tính toán trực tiếp từ dữ liệu hệ thống, AI chỉ đảm nhiệm phần diễn giải bằng văn bản — không cho phép AI tự sinh hoặc làm tròn số liệu thống kê.

# **8. CÁC TRƯỜNG HỢP SỬ DỤNG**

## **8.1. Tác nhân (Actors)**

## **8.2. Biểu đồ trường hợp sử dụng (Use Case Diagram)**

## **8.3. Đặc tả trường hợp sử dụng (Use Case Specifications)**

## **8.4. Các kịch bản sử dụng chính**

# **9. MA TRẬN TRUY VẾT YÊU CẦU**

## **9.1. Mã định danh yêu cầu**

## **9.2. Ma trận truy vết yêu cầu**

# **10. PHỤ LỤC**

## **10.1. Bảng thuật ngữ**

## **10.2. Tài liệu tham khảo**

Nếu thầy hỏi:

“SRS của em dựa trên chuẩn nào?”

Bạn có thể trả lời:

“Dạ, SRS của nhóm em được xây dựng tham khảo theo ISO/IEC/IEEE 29148 về Requirements Engineering. Về cấu trúc tài liệu, nhóm em sử dụng cách tổ chức phổ biến của SRS như Introduction, Overall Description, Functional Requirements, Non-functional Requirements, External Interfaces và các yêu cầu dữ liệu, đồng thời điều chỉnh cho phù hợp với phạm vi của đề tài.”