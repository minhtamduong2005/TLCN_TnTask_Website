#!/usr/bin/env python3
"""Đo KPI-01 và KPI-02 của TnTask qua API (không bấm giao diện).

KPI-01: thời gian hệ thống xử lý chuỗi gửi tin nhắn giao việc -> AI trích xuất -> PM duyệt tạo Task.
KPI-02: tỷ lệ cuộc họp đã kết thúc có biên bản (AUDIO hoặc nhập tay).

Chạy (PowerShell), mật khẩu chỉ nằm trong biến môi trường của bạn:
    $env:KPI_EMAIL = "email-cua-ban"
    $env:KPI_PASSWORD = "mat-khau"
    python docs/minh-chung/5.1/do_kpi.py

Biến tuỳ chọn: KPI_BASE (mặc định https://tntask.duckdns.org/api/v1), KPI_PROJECT (tên project, mặc định Core Platform V2),
KPI_RUNS (số lượt đo KPI-01, mặc định 5), KPI_SKIP_WRITE=1 (chỉ đo KPI-02, không ghi gì lên hệ thống).

Script KHÔNG in token hay mật khẩu. Tài khoản cần là thành viên project; KPI-01 cần quyền Project Manager (duyệt task).
KPI-01 ghi tin nhắn có tiền tố "[Đo KPI-01]" vào chat của project (hệ thống chưa có API xóa tin nhắn) và tạo task rồi xóa ngay.
"""
import json
import os
import statistics
import sys
import time
import urllib.error
import urllib.request

BASE = os.environ.get("KPI_BASE", "https://tntask.duckdns.org/api/v1").rstrip("/")
EMAIL = os.environ.get("KPI_EMAIL")
PASSWORD = os.environ.get("KPI_PASSWORD")
PROJECT = os.environ.get("KPI_PROJECT", "Core Platform V2")
RUNS = int(os.environ.get("KPI_RUNS", "5"))
SKIP_WRITE = os.environ.get("KPI_SKIP_WRITE") == "1"
TOKEN = None

if not EMAIL or not PASSWORD:
    sys.exit("Thiếu KPI_EMAIL hoặc KPI_PASSWORD (đặt biến môi trường rồi chạy lại).")


def call(method, path, body=None, retries=3):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    headers = {"Content-Type": "application/json", "Accept": "application/json"}
    if TOKEN:
        headers["Authorization"] = "Bearer " + TOKEN
    for attempt in range(retries):
        req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=120) as resp:
                raw = resp.read().decode("utf-8")
                return json.loads(raw) if raw else {}
        except urllib.error.HTTPError as e:
            if e.code == 429 and attempt < retries - 1:
                wait = int(e.headers.get("Retry-After", "10"))
                print(f"  (429, chờ {wait}s rồi thử lại)")
                time.sleep(wait)
                continue
            detail = e.read().decode("utf-8", "replace")[:200]
            raise SystemExit(f"{method} {path} -> HTTP {e.code}: {detail}")
    raise SystemExit(f"{method} {path} thất bại")


def items(payload):
    d = payload.get("data", payload)
    if isinstance(d, dict):
        for k in ("content", "items", "meetings"):
            if k in d:
                return d[k]
    return d


# --- đăng nhập
auth = call("POST", "/auth/login", {"email": EMAIL, "password": PASSWORD})
TOKEN = auth["data"]["accessToken"]
print("Đăng nhập thành công.")

# --- tìm project
project = None
for ws in items(call("GET", "/workspaces")):
    for p in items(call("GET", f"/workspaces/{ws['id']}/projects")):
        if p.get("name", "").strip().lower() == PROJECT.strip().lower():
            project = p
            break
    if project:
        break
if not project:
    sys.exit(f"Không thấy project '{PROJECT}' mà tài khoản này tham gia.")
pid = project["id"]
print(f"Project: {project['name']}")

result = {"project": project["name"], "base": BASE, "measuredAt": time.strftime("%Y-%m-%d %H:%M:%S")}

# --- KPI-02 (chỉ đọc)
meetings = items(call("GET", f"/projects/{pid}/meetings"))
ended = [m for m in meetings if m.get("status") == "ENDED"]
with_minutes = [m for m in ended if m.get("hasTranscript")]
rows = [
    {
        "title": m.get("title"),
        "endedAt": m.get("endedAt"),
        "hasTranscript": bool(m.get("hasTranscript")),
        "transcriptSource": m.get("transcriptSource"),
        "transcriptStatus": m.get("transcriptStatus"),
        "aiStatus": m.get("aiStatus"),
    }
    for m in ended
]
result["kpi02"] = {
    "totalMeetings": len(meetings),
    "ended": len(ended),
    "endedWithMinutes": len(with_minutes),
    "rate": round(100 * len(with_minutes) / len(ended), 1) if ended else None,
    "meetings": rows,
}
print(f"\nKPI-02: {len(with_minutes)}/{len(ended)} cuộc họp đã kết thúc có biên bản"
      + (f" ({result['kpi02']['rate']}%)" if ended else ""))
for r in rows:
    print(f"  - {r['title']}: biên bản={r['hasTranscript']} nguồn={r['transcriptSource']} AI={r['aiStatus']}")

# --- KPI-01 (ghi tạm, có dọn)
if not SKIP_WRITE:
    runs = []
    msg_text = "[Đo KPI-01] Nhờ Minh hoàn thành báo cáo tiến độ tuần này trước thứ Sáu, ưu tiên cao"
    for i in range(1, RUNS + 1):
        t0 = time.perf_counter()
        msg = call("POST", f"/projects/{pid}/messages",
                   {"projectId": pid, "content": f"{msg_text} (lượt {i})"})["data"]
        t1 = time.perf_counter()
        sugg = call("POST", f"/chat/messages/{msg['id']}/extract-tasks")["data"]
        t2 = time.perf_counter()
        if not sugg:
            print(f"  lượt {i}: AI không sinh gợi ý nào (bị Guardrail chặn?), bỏ qua lượt này")
            continue
        task = call("POST", f"/ai-suggestions/{sugg[0]['id']}/convert-to-task", {})["data"]
        t3 = time.perf_counter()
        call("DELETE", f"/tasks/{task['id']}")
        run = {
            "run": i,
            "sendMessageS": round(t1 - t0, 2),
            "aiExtractS": round(t2 - t1, 2),
            "approveCreateTaskS": round(t3 - t2, 2),
            "totalS": round(t3 - t0, 2),
            "suggestionSource": sugg[0].get("source"),
        }
        runs.append(run)
        print(f"  lượt {i}: gửi {run['sendMessageS']}s + AI {run['aiExtractS']}s + duyệt {run['approveCreateTaskS']}s = {run['totalS']}s")
        time.sleep(7)  # tránh chạm giới hạn AI mỗi phút
    totals = [r["totalS"] for r in runs]
    result["kpi01"] = {
        "runs": runs,
        "avgS": round(statistics.mean(totals), 2) if totals else None,
        "maxS": max(totals) if totals else None,
        "note": "Chỉ đo thời gian hệ thống xử lý qua API, chưa gồm thao tác của người dùng trên giao diện.",
    }
    if totals:
        print(f"\nKPI-01: trung bình {result['kpi01']['avgS']}s, lớn nhất {result['kpi01']['maxS']}s (mục tiêu ≤ 60s)")

out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "kpi-ket-qua.json")
with open(out, "w", encoding="utf-8") as f:
    json.dump(result, f, ensure_ascii=False, indent=2)
print(f"\nĐã lưu kết quả: {out}")
