#!/usr/bin/env python3
"""Đo lại trích xuất AI trên bản chạy thật bằng tài khoản thử riêng, ghi mốc thời gian từng lượt để đối chiếu log."""
import json, os, secrets, sys, time, urllib.request, urllib.error, datetime

BASE = "https://tntask.duckdns.org/api/v1"
OUT = os.path.dirname(os.path.abspath(__file__))
TOKEN = None


def call(method, path, body=None, retries=4):
    data = json.dumps(body).encode() if body is not None else None
    h = {"Content-Type": "application/json", "Accept": "application/json"}
    if TOKEN:
        h["Authorization"] = "Bearer " + TOKEN
    for a in range(retries):
        req = urllib.request.Request(BASE + path, data=data, headers=h, method=method)
        try:
            with urllib.request.urlopen(req, timeout=150) as r:
                raw = r.read().decode()
                return json.loads(raw) if raw else {}
        except urllib.error.HTTPError as e:
            if e.code == 429 and a < retries - 1:
                w = int(e.headers.get("Retry-After", "15"))
                print(f"  429, chờ {w}s")
                time.sleep(w + 1)
                continue
            raise RuntimeError(f"{method} {path} -> HTTP {e.code}: {e.read().decode('utf-8','replace')[:300]}")


def now():
    return datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="milliseconds")


stamp = time.strftime("%Y%m%d%H%M%S")
email = f"do.ai.{stamp}@example.com"
password = secrets.token_urlsafe(18)
state = {"email": email}

call("POST", "/auth/register", {"email": email, "password": password, "fullName": "Tài khoản đo AI"})
TOKEN = call("POST", "/auth/login", {"email": email, "password": password})["data"]["accessToken"]
ws = call("POST", "/workspaces", {"name": f"Đo AI {stamp}", "description": "Không gian thử để đo AI, sẽ xóa"})["data"]
proj = call("POST", f"/workspaces/{ws['id']}/projects",
            {"name": f"Đo AI {stamp}", "description": "Thử", "startDate": time.strftime("%Y-%m-%d")})["data"]
state.update(workspaceId=ws["id"], projectId=proj["id"])
json.dump(state, open(os.path.join(OUT, "do_ai_state.json"), "w"), indent=2)
print("Đã tạo tài khoản, workspace, project thử")
pid = proj["id"]

WORK = [
    "Nhờ Minh hoàn thành báo cáo tiến độ tuần này trước thứ Sáu, ưu tiên cao",
    "Thụy cập nhật giao diện lịch Calendar trước ngày 30/12 nhé",
    "Tâm tối ưu query Dashboard giúp mình, gấp, hạn ngày mai",
    "Cần viết thêm test cho module Chat trước cuối tuần",
    "An sửa lỗi đăng nhập Google trên bản chạy thật ngay hôm nay, mức khẩn cấp",
    "Bình chuẩn bị slide báo cáo sprint cho buổi họp thứ Hai tuần sau",
    "Nhớ deploy bản mới lên máy chủ sau khi merge nhé, hạn thứ Năm",
    "Cường rà soát lại tài liệu API Swagger trong tuần này",
]
CHAT = [("WORK", t) for t in WORK] + [("CHITCHAT", t) for t in [
    "Chào cả nhóm, chúc mọi người buổi sáng vui vẻ",
    "Trưa nay ăn gì nhỉ?",
    "Haha cái meme này hài quá",
    "Cảm ơn bạn nhé, mình đã nhận được rồi",
]]

TRANSCRIPTS = [
    ("Họp sprint tuần 1", 4, """[00:05] Minh: Chào mọi người, mình bắt đầu họp sprint.
[00:30] Lan: Mình sẽ hoàn thành màn hình đăng nhập trước thứ Sáu.
[01:10] Minh: Quyết định dùng PostgreSQL cho toàn bộ dữ liệu, không đổi nữa.
[01:45] Hùng: Mình nhận việc viết API tạo task, hạn ngày 30/12.
[02:20] Lan: Cần có người kiểm thử luồng thanh toán trước khi phát hành, Nam đảm nhận nhé.
[03:00] Minh: Rủi ro là server staging đang chậm, cần xử lý sớm.
"""),
    ("Họp rà soát thiết kế", 3, """[00:10] Thu: Hôm nay mình rà soát thiết kế giao diện Dashboard.
[00:50] Bảo: Mình sẽ chỉnh lại màu sắc biểu đồ theo góp ý, xong trước thứ Tư.
[01:30] Thu: Quyết định giữ phương án hai cột cho trang tổng quan.
[02:10] Bảo: Cần bổ sung tài liệu hướng dẫn cho người dùng mới, Mai làm trước cuối tuần.
"""),
    ("Họp ngắn có tán gẫu", 2, """[00:05] Dũng: Chào cả nhà, hôm nay trời đẹp nhỉ.
[00:20] Hà: Ừ, cuối tuần đi đâu chơi không?
[00:45] Dũng: Việc chính là Hà cập nhật số liệu báo cáo tháng trước thứ Sáu.
[01:10] Hà: Ok, mình làm. Còn Dũng cần gửi hợp đồng cho khách hàng trong tuần này.
"""),
]

results = {"measuredAt": now(), "chat": [], "meeting": []}
for i, (kind, text) in enumerate(CHAT, 1):
    t0 = now(); p0 = time.perf_counter()
    msg = call("POST", f"/projects/{pid}/messages", {"projectId": pid, "content": text})["data"]
    p1 = time.perf_counter()
    try:
        sugg = call("POST", f"/chat/messages/{msg['id']}/extract-tasks")["data"] or []
        err = None
    except RuntimeError as e:
        sugg, err = [], str(e)
    p2 = time.perf_counter(); t1 = now()
    row = {"n": i, "kind": kind, "text": text, "start": t0, "end": t1,
           "extractS": round(p2 - p1, 2), "count": len(sugg), "error": err,
           "titles": [s.get("title") or s.get("suggestedTitle") for s in sugg]}
    results["chat"].append(row)
    print(f"chat {i:2d} {kind:8s} gợi ý={len(sugg)} {row['extractS']}s {row['titles']} {err or ''}")
    time.sleep(7)

for name, expected, content in TRANSCRIPTS:
    t0 = now()
    row = {"name": name, "expectedAtLeast": expected, "start": t0}
    try:
        m = call("POST", f"/projects/{pid}/meetings",
                 {"title": name, "scheduledTime": datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds"),
                  "invitedUserIds": []})["data"]
        mid = m["id"]
        for step in ("join", "end"):
            try:
                call("POST", f"/meetings/{mid}/{step}")
            except RuntimeError as e:
                row[f"{step}Error"] = str(e)[:160]
        call("POST", f"/meetings/{mid}/transcript", {"content": content})
        p1 = time.perf_counter()
        sig = call("POST", f"/meetings/{mid}/extract-signals")["data"]
        row["extractS"] = round(time.perf_counter() - p1, 2)
        sig = sig if isinstance(sig, list) else (sig or {}).get("signals", sig)
        row["count"] = len(sig) if isinstance(sig, list) else None
        row["titles"] = [(s.get("title") or s.get("content")) for s in sig] if isinstance(sig, list) else str(sig)[:200]
    except RuntimeError as e:
        row["error"] = str(e)[:300]
    row["end"] = now()
    results["meeting"].append(row)
    print("họp", name, row.get("count"), row.get("extractS"), row.get("error") or "", row.get("titles"))
    time.sleep(8)

json.dump(results, open(os.path.join(OUT, "do_ai_ketqua.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=2)
print("Xong")
