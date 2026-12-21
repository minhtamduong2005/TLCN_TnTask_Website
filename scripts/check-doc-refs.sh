#!/usr/bin/env bash
# Kiểm tham chiếu tài liệu (mã C-DOC-01..03):
#  1. mọi đường dẫn, tên lớp, tên hàm trong dấu backtick của docs/CODING_CONVENTION.md tồn tại trong repo;
#  2. mã C-… trong CODING_CONVENTION.md và CONVENTION_AUDIT.md khớp hai chiều;
#  3. 12 CLAUDE.md module có đủ hai dòng "Phụ thuộc:" / "Được dùng bởi:" và khớp import thật giữa các module;
#  4. không CLAUDE.md nào chứa danh sách lỗi ("known bug").
# Chỉ dùng git/grep/sed/awk. Thoát 0 khi đạt.
set -u
cd "$(git rev-parse --show-toplevel)"

DOC=docs/CODING_CONVENTION.md
AUDIT=docs/CONVENTION_AUDIT.md
MODS="auth workspace project sprint task chat ai meeting notification activitylog dashboard admin"
BMOD=tntask-backend/src/main/java/com/tntask/modules
FMOD=tntask-frontend/src/features
FAIL=0
fail() { printf 'LOI   %s\n' "$1"; FAIL=1; }
ok()   { printf 'OK    %s\n' "$1"; }

# Tên ngoài repo (thư viện, JDK, công cụ) được phép nhắc trong quy ước
EXTERNAL=" DATE hashCode noFallthroughCasesInSwitch noUnusedLocals noUnusedParameters Optional Instant Date LocalDateTime UUID Mockito AssertJ JUnit ArchUnit Lombok Slf4j Spring Checkstyle PMD ESLint TypeScript React Tailwind Flyway Cloudinary Postgres Docker GHCR Jitsi JaaS Gemini Groq STOMP SockJS TanStack Jackson Maven Vite Node Redis Caddy Nginx GitHub Conventional Commits AppException_ orElseThrow convertAndSend createNotification isAxiosError isTrustedFileUrl gen_random_uuid PageRequest TransactionTemplate SimpMessagingTemplate AuthenticationPrincipal EnumType Transactional RestController RequestBody Valid Getter Setter Builder Operation Tag PreAuthorize RequiredArgsConstructor Autowired Scheduled Enumerated Entity ResponseEntity assertThrows assertThatThrownBy randomUUID fromString verify never save get getStatus ok "

is_external() { case "$EXTERNAL" in *" $1 "*) return 0;; esac; return 1; }

# ---------------------------------------------------------------- 1. Tham chiếu trong CODING_CONVENTION.md
[ -f "$DOC" ] || { fail "thiếu $DOC"; exit 1; }
tokens=$(grep -oE '`[^`]+`' "$DOC" | tr -d '`' | sort -u)
nref=0; nbad=0
path_exists() {
  local p="$1" base
  for base in "" tntask-backend/ tntask-frontend/ tntask-frontend/src/ tntask-backend/src/main/java/com/tntask/ tntask-backend/src/test/java/com/tntask/ docs/ tntask-backend/src/main/resources/ scripts/ tntask-frontend/src/shared/ ; do
    [ -e "${base}${p}" ] && return 0
    ls "${base}${p}".* >/dev/null 2>&1 && return 0   # tên không đuôi (vd ConfirmModal -> ConfirmModal.tsx)
  done
  # tên tệp trần (vd checkstyle.xml): tìm theo tên trong git
  case "$p" in */*) ;; *) git ls-files | grep -qE "(^|/)$(printf '%s' "$p" | sed 's/[.[\*^$]/\\&/g')\$" && return 0;; esac
  # đường dẫn một phần (vd features/task/...): khớp hậu tố
  git ls-files | grep -qE "(^|/)$(printf '%s' "$p" | sed 's/[.[\*^$]/\\&/g')(/|\$)" && return 0
  return 1
}
# Tập mọi định danh có trong mã/script/tài liệu (trừ chính quy ước và sổ cái), tính một lần cho nhanh
IDS=$(mktemp); trap 'rm -f "$IDS"' EXIT
git grep -hoE '[A-Za-z_][A-Za-z0-9_]*' -- '*.java' '*.ts' '*.tsx' '*.sh' '*.yml' '*.xml' '*.mjs' '*.js' '*.md' ':!docs/CODING_CONVENTION.md' ':!docs/CONVENTION_AUDIT.md' 2>/dev/null | sort -u > "$IDS"
sym_exists() { grep -qxF -- "$1" "$IDS"; }

while IFS= read -r t; do
  [ -z "$t" ] && continue
  case "$t" in
    C-*|@*|PascalCase.tsx|Test.java|useXxx.ts|useXxx.ts\(x\)|console.*|react-hooks/*|*' '*|*'='*|*'<'*|*'>'*|*'{'*|*'$'*|*'*'*|*'…'*|*'...'*|*'|'*|*'['*|*"'"*|*'"'*|*'--'*|*'%'*|*'+'*|*'!'*|*'&'*) continue;;
  esac
  t=${t%%\(*}                         # bỏ (...) ở cuối
  t=$(printf '%s' "$t" | sed -E 's/:[0-9]+([–-][0-9]+)?$//; s#/$##')
  [ -z "$t" ] && continue
  if printf '%s' "$t" | grep -qE '^(java|javax|jakarta|org|com|io)\.[a-z]+\.'; then continue; fi   # tên gói đầy đủ của thư viện
  if printf '%s' "$t" | grep -qE '^(npm|mvn|git|bash|cd)$'; then continue; fi
  if printf '%s' "$t" | grep -qE '/|\.(md|sh|yml|yaml|json|xml|java|tsx?|mjs|js|sql|example)$'; then
    nref=$((nref+1))
    case "$t" in tntask-*|docs/*|scripts/*|deploy/*|.github/*|.gitleaksignore|.gitignore|.env.example) ;; esac
    # bỏ tên miền/URL ngoài và tên tệp ngoài repo
    case "$t" in http*|www.*) continue;; esac
    path_exists "$t" || { fail "đường dẫn không tồn tại: $t"; nbad=$((nbad+1)); }
    continue
  fi
  # Lớp.phương_thức hoặc Lớp
  head=${t%%.*}
  if printf '%s' "$head" | grep -qE '^[A-Z][A-Za-z0-9]+$'; then
    nref=$((nref+1))
    if ! is_external "$head"; then
      sym_exists "$head" || { fail "tên lớp không tìm thấy: $head"; nbad=$((nbad+1)); continue; }
    fi
    if [ "$t" != "$head" ]; then
      m=${t#*.}
      if printf '%s' "$m" | grep -qE '^[a-z][A-Za-z0-9]+$' && ! is_external "$m"; then
        sym_exists "$m" || { fail "hàm không tìm thấy: $t"; nbad=$((nbad+1)); }
      fi
    fi
    continue
  fi
  # lowerCamelCase có chữ hoa bên trong (tên hàm/hook): kiểm theo tên
  if printf '%s' "$t" | grep -qE '^[a-z][a-z0-9]*[A-Z][A-Za-z0-9]*$'; then
    nref=$((nref+1))
    is_external "$t" || sym_exists "$t" || { fail "hàm/biến không tìm thấy: $t"; nbad=$((nbad+1)); }
  fi
done <<EOF
$tokens
EOF
[ "$nbad" -eq 0 ] && ok "C-DOC-01: $nref tham chiếu trong $DOC đều tồn tại"

# ---------------------------------------------------------------- 2. Mã quy tắc khớp hai chiều
codes_doc=$(grep -oE '^- `C-[A-Z]+-[0-9]+' "$DOC" | sed 's/^- `//' | sort -u)
codes_aud=$(grep -oE '^\| `C-[A-Z]+-[0-9]+' "$AUDIT" | sed 's/^| `//' | sort -u)
d1=$(comm -23 <(printf '%s\n' "$codes_doc") <(printf '%s\n' "$codes_aud"))
d2=$(comm -13 <(printf '%s\n' "$codes_doc") <(printf '%s\n' "$codes_aud"))
if [ -z "$d1" ] && [ -z "$d2" ]; then ok "mã quy tắc: $(printf '%s\n' "$codes_doc" | wc -l | tr -d ' ') mã khớp hai chiều giữa quy ước và sổ cái"
else
  [ -n "$d1" ] && fail "mã có trong quy ước nhưng thiếu trong sổ cái: $(echo $d1)"
  [ -n "$d2" ] && fail "mã có trong sổ cái nhưng thiếu trong quy ước: $(echo $d2)"
fi
# mọi mã của sổ cái nhắc mã script (C-xx-nn trong cột cách kiểm) phải có trong check-convention.sh
for c in $(grep -oE 'check-convention\.sh`? \(C-[A-Z]+-[0-9]+[a-z]?' "$AUDIT" | grep -oE 'C-[A-Z]+-[0-9]+[a-z]?' | sort -u); do
  grep -qE "(rule_zero|ok|bad) +$c " scripts/check-convention.sh || fail "sổ cái nhắc $c nhưng check-convention.sh không có"
done
# mọi test ArchUnit nhắc trong sổ cái phải tồn tại
for m in $(grep -oE 'ConventionArchTest\.[a-zA-Z]+' "$AUDIT" "$DOC" | sed 's/.*ConventionArchTest\.//' | sort -u); do
  grep -q "void $m()" tntask-backend/src/test/java/com/tntask/ConventionArchTest.java || fail "test ArchUnit không tồn tại: $m"
done

# ---------------------------------------------------------------- 3. CLAUDE.md module: hai dòng + import thật
DEPS_DIR=$(mktemp -d); trap 'rm -rf "$DEPS_DIR" "$IDS"' EXIT
for m in $MODS; do   # module -> các module khác nó import (backend + frontend), tính một lần
  { git grep -hoE 'import com\.tntask\.modules\.[a-z]+' -- "$BMOD/$m" 2>/dev/null | sed 's/.*modules\.//'
    git grep -hoE "from '@/features/[a-z]+" -- "$FMOD/$m" 2>/dev/null | sed 's#.*features/##'
  } | sort -u | grep -vx "$m" > "$DEPS_DIR/$m" || true
done
deps_real() { cat "$DEPS_DIR/$1"; }
n_ok=0
for m in $MODS; do
  f="$BMOD/$m/CLAUDE.md"
  [ -f "$f" ] || { fail "thiếu $f"; continue; }
  dep_line=$(grep -E '^Phụ thuộc:' "$f" | head -1)
  use_line=$(grep -E '^Được dùng bởi:' "$f" | head -1)
  [ -n "$dep_line" ] || { fail "$m: thiếu dòng 'Phụ thuộc:'"; continue; }
  [ -n "$use_line" ] || { fail "$m: thiếu dòng 'Được dùng bởi:'"; continue; }
  bad=0
  for x in $(deps_real "$m"); do
    case " $MODS " in *" $x "*) ;; *) continue;; esac
    printf '%s' "$dep_line" | grep -qwE "$x" || { fail "$m: import $x nhưng dòng 'Phụ thuộc:' không nhắc"; bad=1; }
  done
  for x in $MODS; do
    [ "$x" = "$m" ] && continue
    if deps_real "$x" | grep -qx "$m"; then
      printf '%s' "$use_line" | grep -qwE "$x" || { fail "$m: module $x import $m nhưng dòng 'Được dùng bởi:' không nhắc"; bad=1; }
    fi
  done
  [ "$bad" -eq 0 ] && n_ok=$((n_ok+1))
done
[ "$n_ok" -eq 12 ] && ok "C-DOC-02: 12/12 CLAUDE.md module có đủ hai dòng và khớp import thật"

# ---------------------------------------------------------------- 4. Không ghi lỗi vào CLAUDE.md
bugs=$(git grep -liE 'known bug' -- 'CLAUDE.md' '**/CLAUDE.md' | grep -v '^docs/' || true)
if [ -z "$bugs" ]; then ok "C-DOC-03: 0 CLAUDE.md chứa danh sách lỗi"; else fail "C-DOC-03: CLAUDE.md có 'known bug': $bugs"; fi

echo
if [ "$FAIL" -eq 0 ]; then echo "check-doc-refs: DAT"; else echo "check-doc-refs: CO LOI"; fi
exit "$FAIL"
