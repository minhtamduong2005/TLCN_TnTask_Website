"""Công cụ tạo tải và quan sát cho demo seminar Chủ đề 8 (chạy với backend TnTask ở localhost).

Lệnh:
    python demo/seminar-ch8/tntask_demo.py probe            # 2 giây đo 1 lần: API thường + health
    python demo/seminar-ch8/tntask_demo.py storm --n 12     # 12 sinh viên cùng bấm "trích xuất AI"
    python demo/seminar-ch8/tntask_demo.py one              # gửi đúng 1 request trích xuất AI, đo thời gian

Mặc định đăng nhập bằng tài khoản mẫu (V3__sample_seed_data.sql) và dùng dự án "Core Platform V2".
Đổi bằng --email / --password / --project / --base.
Chỉ dùng thư viện chuẩn Python 3.
"""
import argparse
import json
import sys
import threading
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime

sys.stdout.reconfigure(encoding="utf-8")

DEFAULT_BASE = "http://localhost:8080/api/v1"
DEFAULT_EMAIL = "alex.chen@tntask.dev"
DEFAULT_PASSWORD = "Password123!"
DEFAULT_PROJECT = "d1111111-1111-1111-1111-111111111111"

print_lock = threading.Lock()


def say(text):
    with print_lock:
        print(f"{datetime.now().strftime('%H:%M:%S')}  {text}", flush=True)


def call(method, url, token=None, body=None, timeout=60):
    """Trả về (status, ms, json|None, lỗi|None). status = 0 khi không kết nối được / timeout phía client."""
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    start = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read()
            ms = (time.perf_counter() - start) * 1000
            return resp.status, ms, _json(raw), None
    except urllib.error.HTTPError as e:
        ms = (time.perf_counter() - start) * 1000
        return e.code, ms, _json(e.read()), None
    except Exception as e:  # mất kết nối, timeout phía client, server đang tắt...
        ms = (time.perf_counter() - start) * 1000
        return 0, ms, None, f"{type(e).__name__}: {e}"


def _json(raw):
    try:
        return json.loads(raw.decode("utf-8"))
    except Exception:
        return None


def login(args):
    status, ms, body, err = call("POST", f"{args.base}/auth/login", body={"email": args.email, "password": args.password})
    if status != 200 or not body:
        sys.exit(f"Đăng nhập thất bại (status {status}, {err or body}). Backend đã chạy và DB đã lên chưa?")
    return body["data"]["accessToken"]


def short(body, err):
    if err:
        return err[:90]
    if isinstance(body, dict):
        if body.get("message"):
            return str(body["message"])[:110]
        if body.get("status"):  # actuator health
            comps = body.get("components") or {}
            down = [k for k, v in comps.items() if isinstance(v, dict) and v.get("status") != "UP"]
            return body["status"] + (f" (DOWN: {', '.join(down)})" if down else "")
    return ""


def fmt(status, ms):
    mark = "OK " if 200 <= status < 300 else ("---" if status == 0 else "ERR")
    code = "no-resp" if status == 0 else str(status)
    return f"{mark} {code:>7} {ms:7.0f}ms"


# ---------------------------------------------------------------- probe
def cmd_probe(args):
    token = login(args)
    say("Đã đăng nhập. Mỗi 2 giây gọi đồng thời 4 endpoint (Ctrl+C để dừng).")
    targets = [
        ("API dự án ", f"{args.base}/projects/{args.project}", token),
        ("health    ", f"{args.base}/actuator/health", None),
        ("liveness  ", f"{args.base}/actuator/health/liveness", None),
        ("readiness ", f"{args.base}/actuator/health/readiness", None),
    ]
    with ThreadPoolExecutor(max_workers=8) as pool:
        while True:
            tick = time.time()
            futures = [(name, pool.submit(call, "GET", url, tok, None, args.timeout)) for name, url, tok in targets]
            lines = []
            for name, fut in futures:
                status, ms, body, err = fut.result()
                lines.append(f"    {name} {fmt(status, ms)}  {short(body, err)}")
            say("----------------------------------------------\n" + "\n".join(lines))
            time.sleep(max(0.0, 2 - (time.time() - tick)))


# ---------------------------------------------------------------- AI extraction
def new_message(args, token, i):
    content = f"Cần hoàn thiện API đăng ký học phần và viết unit test trước thứ 6 (demo #{i} {int(time.time())})"
    status, ms, body, err = call("POST", f"{args.base}/projects/{args.project}/messages", token, {"content": content})
    if status != 201:
        sys.exit(f"Không tạo được tin nhắn (status {status}): {short(body, err)}")
    return body["data"]["id"]


def extract(args, token, message_id, label):
    say(f"{label} gửi yêu cầu trích xuất AI...")
    status, ms, body, err = call("POST", f"{args.base}/chat/messages/{message_id}/extract-tasks", token,
                                 timeout=args.timeout)
    source = ""
    if status == 200 and body and body.get("data") is not None:
        titles = [s.get("title", "") for s in body["data"]]
        if any(t.startswith("[Gemini]") for t in titles):
            source = "-> gợi ý từ Gemini"
        elif titles:
            source = "-> gợi ý từ FALLBACK rule-based (Gemini không trả lời kịp)"
        else:
            source = "-> không có gợi ý"
    say(f"{label} {fmt(status, ms)}  {source or short(body, err)}")
    return status, ms


def cmd_one(args):
    token = login(args)
    msg = new_message(args, token, 1)
    extract(args, token, msg, "[request]")


def cmd_storm(args):
    token = login(args)
    say(f"Chuẩn bị {args.n} tin nhắn chat (mỗi sinh viên 1 tin)...")
    messages = [new_message(args, token, i + 1) for i in range(args.n)]
    say(f"Bắn {args.n} yêu cầu trích xuất AI CÙNG LÚC, đồng thời đo một API thường (không liên quan AI).")

    done = threading.Event()

    def probe_loop():
        while not done.is_set():
            status, ms, body, err = call("GET", f"{args.base}/projects/{args.project}", token, timeout=args.timeout)
            say(f"      [API dự án - không dùng AI] {fmt(status, ms)}  {short(body, err) if status != 200 else ''}")
            done.wait(2)

    prober = threading.Thread(target=probe_loop, daemon=True)
    prober.start()
    time.sleep(0.5)
    with ThreadPoolExecutor(max_workers=args.n) as pool:
        results = list(pool.map(lambda p: extract(args, token, p[1], f"[SV {p[0]:02d}]"),
                                enumerate(messages, start=1)))
    done.set()
    ok = sum(1 for s, _ in results if s == 200)
    slowest = max(ms for _, ms in results)
    say(f"TỔNG KẾT: {ok}/{len(results)} request thành công, request chậm nhất {slowest / 1000:.1f}s")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("command", choices=["probe", "storm", "one"])
    parser.add_argument("--n", type=int, default=12, help="số request đồng thời cho storm (mặc định 12)")
    parser.add_argument("--timeout", type=float, default=200, help="timeout phía client, giây (mặc định 200)")
    parser.add_argument("--base", default=DEFAULT_BASE)
    parser.add_argument("--email", default=DEFAULT_EMAIL)
    parser.add_argument("--password", default=DEFAULT_PASSWORD)
    parser.add_argument("--project", default=DEFAULT_PROJECT)
    args = parser.parse_args()
    try:
        {"probe": cmd_probe, "storm": cmd_storm, "one": cmd_one}[args.command](args)
    except KeyboardInterrupt:
        print("\nDừng.")


if __name__ == "__main__":
    main()
