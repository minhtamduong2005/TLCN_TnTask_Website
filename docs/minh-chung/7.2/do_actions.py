"""Tính số liệu vận hành CI/CD (mục 7.2) từ lịch sử GitHub Actions đã xuất.
Chạy: python -I docs/minh-chung/7.2/do_actions.py  (từ gốc repo; cần git để lấy giờ commit)
"""
import json, subprocess, sys
from datetime import datetime
from pathlib import Path

D = Path(__file__).parent
def ts(s): return datetime.strptime(s, "%Y-%m-%dT%H:%M:%SZ")
def load(n): return json.loads((D / n).read_text(encoding="utf-8-sig"))

ci, rel, dep = load("ci-runs.json"), load("release-runs.json"), load("deploy-runs.json")
out = {}

# 1) Tỷ lệ build thành công: mọi lần chạy pipeline (release.yml gọi CI + build ảnh) và CI chạy tay
builds = rel + [x for x in ci if x["event"] == "workflow_dispatch"]
ok = sum(1 for x in builds if x["conclusion"] == "success")
out["build"] = {"tong": len(builds), "thanh_cong": ok, "ty_le_%": round(100 * ok / len(builds), 1),
                "that_bai": [x["displayTitle"][:60] for x in builds if x["conclusion"] != "success"]}

# 2) Số lần triển khai tự động thành công (job deploy trong release) + chạy tay (deploy.yml)
auto = []
for x in rel:
    jobs = json.loads((D / "jobs" / f"{x['databaseId']}.json").read_text(encoding="utf-8-sig"))["jobs"]
    j = next((j for j in jobs if j["name"].startswith("deploy")), None)
    if j and j["conclusion"] == "success":
        auto.append((x, j))
manual = [x for x in dep if x["conclusion"] == "success"]
weeks = {}
for d in [x["createdAt"] for x, _ in auto] + [x["createdAt"] for x in manual]:
    k = ts(d).strftime("%G-W%V"); weeks[k] = weeks.get(k, 0) + 1
out["deploy"] = {"tu_dong_thanh_cong": len(auto), "chay_tay_thanh_cong": len(manual),
                 "tong_thanh_cong": len(auto) + len(manual), "chay_tay_that_bai": len(dep) - len(manual),
                 "theo_tuan": dict(sorted(weeks.items()))}

# 3) Từ lúc đẩy lên main (push) đến lúc job deploy xong. Giờ commit cục bộ không dùng vì commit merge
#    có thể tạo trước khi push nhiều phút.
rows = []
for x, j in auto:
    push = ts(x["createdAt"]); done = ts(j["completedAt"])
    rows.append({"sha": x["headSha"][:7], "run_bat_dau_den_xong_phut": round((done - push).total_seconds() / 60, 1),
                 "job_deploy_bat_dau_sau_phut": round((ts(j["startedAt"]) - push).total_seconds() / 60, 1)})
out["push_den_trien_khai"] = rows
v = sorted(r["run_bat_dau_den_xong_phut"] for r in rows)
out["tom_tat_thoi_gian"] = {"trung_vi_phut": v[len(v) // 2], "max_phut": v[-1],
                            "so_lan_<=15_phut": sum(1 for a in v if a <= 15), "tren": len(v)}
(D / "ket-qua.json").write_text(json.dumps(out, ensure_ascii=False, indent=2), encoding="utf-8")
print(json.dumps(out, ensure_ascii=False, indent=2))
