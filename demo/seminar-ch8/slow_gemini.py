"""Gemini "giả" cho demo seminar Chủ đề 8 — tình huống "API bên ngoài bị timeout".

Trả lời đúng định dạng Gemini generateContent, nhưng cố ý chờ DELAY giây trước khi trả lời.
Đổi độ trễ ngay khi đang demo, không cần khởi động lại:
    curl http://localhost:9999/delay?s=120   -> Gemini "treo" 120 giây
    curl http://localhost:9999/delay?s=0     -> Gemini khỏe lại
    curl http://localhost:9999/delay          -> xem độ trễ hiện tại

Chạy:  python demo/seminar-ch8/slow_gemini.py [--port 9999] [--delay 0]
Không cần thư viện ngoài (chỉ dùng thư viện chuẩn Python 3).
"""
import argparse
import json
import sys
import threading
import time
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

sys.stdout.reconfigure(encoding="utf-8")

state = {"delay": 0.0, "active": 0}
lock = threading.Lock()


def now():
    return datetime.now().strftime("%H:%M:%S")


def gemini_body():
    suggestions = [{
        "title": "[Gemini] Hoàn thiện API đăng ký và viết unit test",
        "description": "Gợi ý do Gemini (giả lập) trả về",
        "suggestedAssignee": None,
        "suggestedPriority": "HIGH",
        "suggestedDeadline": None,
    }]
    return {
        "candidates": [{
            "content": {"parts": [{"text": json.dumps(suggestions, ensure_ascii=False)}]}
        }]
    }


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):  # tắt log mặc định, tự in cho dễ đọc
        pass

    def _send(self, code, payload):
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        url = urlparse(self.path)
        if url.path != "/delay":
            return self._send(404, {"error": "chỉ có /delay"})
        query = parse_qs(url.query)
        if "s" in query:
            state["delay"] = float(query["s"][0])
            print(f"{now()}  [stub] Đã đặt độ trễ = {state['delay']:.0f}s", flush=True)
        self._send(200, {"delay_seconds": state["delay"], "dang_xu_ly": state["active"]})

    def do_POST(self):
        length = int(self.headers.get("Content-Length") or 0)
        self.rfile.read(length)
        delay = state["delay"]
        with lock:
            state["active"] += 1
            active = state["active"]
        print(f"{now()}  [stub] Nhận 1 request -> sẽ trả lời sau {delay:.0f}s (đang giữ {active} request)", flush=True)
        try:
            time.sleep(delay)
            self._send(200, gemini_body())
            print(f"{now()}  [stub] Đã trả lời sau {delay:.0f}s", flush=True)
        except (BrokenPipeError, ConnectionResetError, ConnectionAbortedError):
            print(f"{now()}  [stub] Bên gọi đã bỏ cuộc trước khi nhận trả lời (timeout phía TnTask)", flush=True)
        finally:
            with lock:
                state["active"] -= 1


def main():
    parser = argparse.ArgumentParser(description="Gemini giả, trả lời chậm có chủ đích")
    parser.add_argument("--port", type=int, default=9999)
    parser.add_argument("--delay", type=float, default=0, help="độ trễ ban đầu (giây)")
    args = parser.parse_args()
    state["delay"] = args.delay
    server = ThreadingHTTPServer(("127.0.0.1", args.port), Handler)
    server.daemon_threads = True
    print(f"{now()}  [stub] Gemini giả chạy ở http://localhost:{args.port}, độ trễ {args.delay:.0f}s", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\n[stub] Dừng.")


if __name__ == "__main__":
    main()
