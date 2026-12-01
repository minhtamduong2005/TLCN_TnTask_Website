#!/usr/bin/env bash
# Cổng quy ước mã máy (docs/CODING_CONVENTION.md, mã C-*; sổ cái docs/CONVENTION_AUDIT.md).
# Chạy từ bất kỳ đâu trong repo; thoát 0 khi mọi quy tắc đạt. Chỉ dùng git/grep/find/awk để chạy được trên runner CI.
# Phần phân lớp Java nằm ở tntask-backend/src/test/java/com/tntask/ConventionArchTest.java (chạy trong mvn test).
set -u
cd "$(git rev-parse --show-toplevel)"

BE=tntask-backend
BM=$BE/src/main/java
BT=$BE/src/test/java
MIG=$BE/src/main/resources/db/migration
FE=tntask-frontend/src
FAIL=0

ok()  { printf 'OK    %-10s %s (%s/%s)\n' "$1" "$2" "$3" "$3"; }
bad() { printf 'LOI   %-10s %s\n' "$1" "$2"; if [ -n "${3:-}" ]; then printf '%s\n' "$3" | sed 's/^/        /' | head -15; fi; FAIL=1; }

# Đếm số dòng của một đầu ra (rỗng = 0)
cnt() { if [ -z "$1" ]; then echo 0; else printf '%s\n' "$1" | wc -l | tr -d ' '; fi; }

# rule_zero <mã> <mô tả> <tổng áp dụng> <đầu ra vi phạm>: đạt khi không có dòng vi phạm
rule_zero() {
  local v
  v=$(cnt "$4")
  if [ "$v" -eq 0 ]; then ok "$1" "$2" "$3"; else bad "$1" "$2 — $v vi phạm" "$4"; fi
}

# ---------------------------------------------------------------- Backend
CTRL_FILES=$(git ls-files "$BM" | grep -E '/controller/[^/]+\.java$')

# C-BE-01: endpoint trả ResponseEntity<BaseResponse<..>>; ngoại lệ duy nhất: tải tệp trả byte[]
total=$(git grep -hE '^\s*public ResponseEntity<' -- $CTRL_FILES | wc -l | tr -d ' ')
v=$(git grep -nE '^\s*public ResponseEntity<' -- $CTRL_FILES | grep -v 'BaseResponse' | grep -v 'ResponseEntity<byte\[\]>')
rule_zero C-BE-01 "Controller trả ResponseEntity<BaseResponse<T>> (trừ tải tệp byte[])" "$total" "$v"

# C-BE-05: Optional của repository không dùng .get()
v=$(git grep -nE '(findBy|findAll|find)[A-Za-z]*\([^;]*\)\.get\(\)' -- "$BM")
rule_zero C-BE-05 "Không dùng .get() trên Optional của repository" "$(git ls-files "$BM" | wc -l | tr -d ' ')" "$v"

# C-BE-07: đường dẫn route chữ thường kebab-case (biến {x} bỏ qua)
routes=$(git grep -hE '^\s*@(Get|Post|Put|Patch|Delete|Request)Mapping\(' -- "$BM" | grep -oE '"[^"]*"' | sed -E 's/\{[^}]*\}//g' | tr -d '"')
total=$(cnt "$routes")
v=$(printf '%s\n' "$routes" | grep -E '[A-Z_]' || true)
rule_zero C-BE-07 "Route literal chữ thường kebab-case" "$total" "$v"

# C-BE-08: @Enumerated luôn EnumType.STRING
total=$(git grep -hE '@Enumerated' -- "$BM" | wc -l | tr -d ' ')
v=$(git grep -nE '@Enumerated' -- "$BM" | grep -v 'EnumType.STRING')
rule_zero C-BE-08 "Cột enum lưu @Enumerated(EnumType.STRING)" "$total" "$v"

# C-BE-09: entity không dùng @Data
ENT=$(git ls-files "$BM" | grep -E '/entity/[^/]+\.java$')
total=$(git grep -lE '^@Entity' -- $ENT | wc -l | tr -d ' ')
v=$(git grep -nE '^@Data\b' -- $ENT)
rule_zero C-BE-09 "Entity không dùng @Data" "$total" "$v"

# C-BE-11: tiêm phụ thuộc bằng constructor; @Autowired chỉ ở EmailServiceImpl (bean tùy chọn)
v=$(git grep -nE '@Autowired' -- "$BM" | grep -v 'auth/service/EmailServiceImpl.java')
rule_zero C-BE-11 "Không @Autowired (trừ bean tùy chọn ở EmailServiceImpl)" "$(git ls-files "$BM" | wc -l | tr -d ' ')" "$v"

# C-BE-12: không System.out/err, printStackTrace ngoài TnTaskApplication (bootstrap)
v=$(git grep -nE 'System\.(out|err)|printStackTrace' -- "$BM" | grep -v 'TnTaskApplication.java')
rule_zero C-BE-12 "Không System.out/printStackTrace (trừ TnTaskApplication)" "$(git ls-files "$BM" | wc -l | tr -d ' ')" "$v"

# C-BE-06: @RequestBody của DTO có ràng buộc đi kèm @Valid. Ngoại lệ đã ghi: body tùy chọn (required = false) và UpdateMeetingRequest (#123)
total=$(git grep -hE '@RequestBody' -- "$BM" | wc -l | tr -d ' ')
v=$(git grep -nE '@RequestBody' -- "$BM" | grep -v '@Valid' | grep -v 'required = false' | grep -v 'MeetingController.java')
rule_zero C-BE-06 "@RequestBody đi kèm @Valid (ngoại lệ: required=false, UpdateMeetingRequest #123)" "$total" "$v"

# C-BE-16/17: thông báo và nhật ký chỉ ghi qua NotificationService/ActivityLogService, không save repository ở module khác
v=$(git grep -nE 'notificationRepository\.save' -- "$BM" | grep -v 'modules/notification/')
rule_zero C-BE-16 "Thông báo tạo qua NotificationService, không notificationRepository.save ngoài module notification" "$(git grep -hE 'notificationRepository\.save' -- "$BM" | wc -l | tr -d ' ')" "$v"
v=$(git grep -nE 'activityLogRepository\.save' -- "$BM" | grep -v 'modules/activitylog/')
rule_zero C-BE-17 "Nhật ký ghi qua ActivityLogService, không activityLogRepository.save ngoài module activitylog" "$(git grep -hE 'activityLogRepository\.save' -- "$BM" | wc -l | tr -d ' ')" "$v"

# C-SEC-18: khóa API của nhà cung cấp AI chỉ gửi bằng header, không nằm trong URL
v=$(git grep -nE '[?&]key=' -- "$BM/com/tntask/modules/ai")
rule_zero C-SEC-18 "Khóa API dịch vụ AI không nằm trong URL (?key=)" "$(git ls-files "$BM/com/tntask/modules/ai" | wc -l | tr -d ' ')" "$v"

# ---------------------------------------------------------------- Test backend
TESTS=$(git ls-files "$BT")
total=$(printf '%s\n' "$TESTS" | wc -l | tr -d ' ')
v=$(printf '%s\n' "$TESTS" | grep -v 'Test\.java$')
rule_zero C-TEST-01 "Tệp test kết thúc Test.java" "$total" "$v"

v=$(git grep -lE '@SpringBootTest|@DataJpaTest|@WebMvcTest|@Autowired|@AutoConfigureMockMvc' -- "$BT")
rule_zero C-TEST-02 "Test đơn vị không khởi động Spring/DB" "$total" "$v"

v=$(git grep -nE 'UUID\.fromString' -- "$BT")
rule_zero C-TEST-04 "Id test sinh bằng UUID.randomUUID()" "$total" "$v"

# ---------------------------------------------------------------- Migration
MIGS=$(git ls-files "$MIG")
total=$(printf '%s\n' "$MIGS" | wc -l | tr -d ' ')
v=$(printf '%s\n' "$MIGS" | sed 's|.*/||' | grep -vE '^V[0-9]+__[a-z0-9_]+\.sql$')
rule_zero C-DB-01 "Migration đặt tên V{n}__mo_ta_snake_case.sql" "$total" "$v"

nums=$(printf '%s\n' "$MIGS" | sed -E 's|.*/V([0-9]+)__.*|\1|' | sort -n | tr '\n' ' ')
expect=$(seq 1 "$total" | tr '\n' ' ')
if [ "$nums" = "$expect" ]; then ok C-DB-01b "Số phiên bản migration liên tục từ 1" "$total"; else bad C-DB-01b "Số phiên bản migration có hở: $nums"; fi

v=$(git grep -niE 'DROP[[:space:]]+(TABLE|COLUMN)|RENAME[[:space:]]+(TO|COLUMN)|SET[[:space:]]+NOT[[:space:]]+NULL' -- "$MIG")
rule_zero C-DB-02 "Migration chỉ thêm: không DROP TABLE/COLUMN, RENAME, SET NOT NULL" "$total" "$v"

# C-DB-05: cột thời điểm là TIMESTAMPTZ
v=$(git grep -niE '\bTIMESTAMP\b' -- "$MIG" | grep -v '"timestamp"' | grep -viE 'TIMESTAMP[[:space:]]+WITH[[:space:]]+TIME[[:space:]]+ZONE|TIMESTAMPTZ')
rule_zero C-DB-05 "Cột thời điểm dùng TIMESTAMPTZ" "$total" "$v"

# C-DB-06: chỉ mục thường đặt tên idx_
v=$(git grep -niE 'CREATE[[:space:]]+INDEX' -- "$MIG" | grep -viE 'CREATE[[:space:]]+INDEX[[:space:]]+(IF NOT EXISTS[[:space:]]+)?idx_')
rule_zero C-DB-06 "Chỉ mục thường đặt tên idx_<bảng>_<cột>" "$total" "$v"

# ---------------------------------------------------------------- Cấu hình
v=$(git grep -nE '\$\{[A-Z_]*(SECRET|PASSWORD|API_KEY|_KEY|TOKEN)[A-Z_]*:[^}]+\}' -- "$BE/src/main/resources/application.yml" || true)
rule_zero C-CFG-02 "Khóa bí mật trong application.yml không có giá trị mặc định thật" 1 "$v"

# ---------------------------------------------------------------- Frontend
FEFILES=$(git ls-files "$FE" | grep -E '\.(ts|tsx)$')
nfe=$(printf '%s\n' "$FEFILES" | wc -l | tr -d ' ')

# C-FE-05: không export default (trừ App.tsx, i18n/index.ts)
v=$(git grep -nE '^\s*export default' -- $FEFILES | grep -vE 'src/app/App.tsx|src/i18n/index.ts')
rule_zero C-FE-05 "Không export default (trừ App.tsx, i18n/index.ts)" "$nfe" "$v"

# C-FE-03: axios chỉ trong api-client (và isAxiosError ở MeetingRoomModal); không fetch()
v=$(git grep -nE "from ['\"]axios['\"]" -- $FEFILES | grep -vE 'shared/lib/api-client.ts|features/meeting/components/MeetingRoomModal.tsx')
rule_zero C-FE-03 "axios chỉ import ở api-client (ngoại lệ MeetingRoomModal: isAxiosError)" "$nfe" "$v"
v=$(git grep -nE '(^|[^A-Za-z0-9_.])fetch\(' -- $FEFILES)
rule_zero C-FE-03b "Không gọi fetch() trực tiếp" "$nfe" "$v"

# C-FE-04: không dùng enum của TypeScript (dùng union type + hằng)
v=$(git grep -nE '^\s*(export )?(const )?enum ' -- $FEFILES)
rule_zero C-FE-04 "Không dùng enum TypeScript" "$nfe" "$v"

# C-FE-06: không @ts-ignore/@ts-nocheck/@ts-expect-error
v=$(git grep -nE '@ts-(ignore|nocheck|expect-error)' -- $FEFILES)
rule_zero C-FE-06 "Không @ts-ignore/@ts-nocheck/@ts-expect-error" "$nfe" "$v"

# C-FE-07: mọi eslint-disable có lý do sau ' -- '
total=$(git grep -hE 'eslint-disable' -- $FEFILES | wc -l | tr -d ' ')
v=$(git grep -nE 'eslint-disable' -- $FEFILES | grep -v ' -- ')
rule_zero C-FE-07 "Mọi eslint-disable có lý do sau ' -- '" "$total" "$v"

# C-FE-25: không dùng confirm()/window.confirm() của trình duyệt (dùng useConfirmDialog)
v=$(git grep -nE "window\.confirm\(|(^|[^A-Za-z0-9_.])confirm\(['\"\`]" -- $FEFILES)
rule_zero C-FE-25 "Không dùng confirm() của trình duyệt" "$nfe" "$v"

# C-FE-01: tên tệp component PascalCase.tsx trong components/, hook useXxx trong hooks/
v=$(git ls-files "$FE" | grep -E '/components/[^/]+\.tsx?$' | sed 's|.*/||' | grep -vE '^[A-Z][A-Za-z0-9]*\.tsx$')
total=$(git ls-files "$FE" | grep -cE '/components/[^/]+\.tsx?$' || true)
rule_zero C-FE-01 "Tệp trong components/ là PascalCase.tsx" "$total" "$v"
v=$(git ls-files "$FE" | grep -E '/hooks/[^/]+\.tsx?$' | sed 's|.*/||' | grep -vE '^use[A-Z][A-Za-z0-9]*\.tsx?$')
total=$(git ls-files "$FE" | grep -cE '/hooks/[^/]+\.tsx?$' || true)
rule_zero C-FE-02 "Tệp trong hooks/ là useXxx.ts(x)" "$total" "$v"

# ---------------------------------------------------------------- Git
if [ "$(git rev-parse --is-shallow-repository)" = "true" ]; then
  printf 'BO QUA C-GIT-03   lịch sử git bị cắt (shallow), không kiểm được Co-Authored-By\n'
else
  total=$(git rev-list --count HEAD)
  v=$(git log --format=%B HEAD | grep -iE '^co-authored-by:' || true)
  rule_zero C-GIT-03 "Không có Co-Authored-By trong lịch sử của nhánh hiện tại" "$total" "$v"
fi

# C-SEC-25: không theo dõi .env, target/, dist/, node_modules/. uploads/ còn 3 tệp (#132): ngoại lệ chờ sửa
tracked=$(git ls-files | grep -E '(^|/)(\.env$|\.env\.(local|prod|production)$|target/|dist/|node_modules/)' || true)
rule_zero C-SEC-25 "Git không theo dõi .env, target/, dist/, node_modules/" "$(git ls-files | wc -l | tr -d ' ')" "$tracked"
up=$(git ls-files | grep -cE '(^|/)uploads/' || true)
if [ "$up" -gt 3 ]; then
  bad C-SEC-25b "uploads/ có $up tệp được theo dõi, ngưỡng hiện tại là 3 (#132): không được tăng"
else
  ok C-SEC-25b "uploads/ không tăng so với ngưỡng 3 của #132" "$up"
fi

# C-SEC-24: mỗi khối trong .gitleaksignore (cách nhau bằng dòng trống) bắt đầu bằng chú thích lý do
if [ -f .gitleaksignore ]; then
  v=$(awk 'BEGIN{prev="#"} /^[[:space:]]*$/ {prev="";next} /^#/ {prev="#";next} { if (prev=="") print NR": "$0; prev="d" }' .gitleaksignore | cut -c1-120)
  first=$(grep -m1 -vE '^[[:space:]]*$' .gitleaksignore | cut -c1)
  if [ "$first" != "#" ]; then v="${v}"$'\n'"dòng đầu tiên của tệp không phải chú thích"; fi
  rule_zero C-SEC-24 ".gitleaksignore: mỗi khối có chú thích lý do" "$(grep -cvE '^[[:space:]]*(#|$)' .gitleaksignore)" "$(printf '%s' "$v" | sed '/^$/d')"
fi

# C-SEC-26: mọi biến ${VAR} của docker-compose.prod.yml có trong .env.example
vars=$(grep -oE '\$\{[A-Z][A-Z0-9_]+' docker-compose.prod.yml | sed 's/\${//' | sort -u)
missing=""
for x in $vars; do grep -qE "^$x=" .env.example || missing="$missing$x"$'\n'; done
rule_zero C-SEC-26 "Biến của docker-compose.prod.yml có trong .env.example" "$(printf '%s\n' "$vars" | wc -l | tr -d ' ')" "$(printf '%s' "$missing" | sed '/^$/d')"

echo
if [ "$FAIL" -eq 0 ]; then echo "check-convention: DAT"; else echo "check-convention: CO LOI"; fi
exit "$FAIL"
