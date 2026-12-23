// Đo độ trễ đồng bộ Kanban (KPI-04): đổi trạng thái task qua REST, đo đến khi sự kiện STOMP tới hai cửa sổ khác nhau.
// Chạy: node do_ws.mjs   (Node >= 22, dùng WebSocket có sẵn). Mật khẩu tài khoản thử sinh ngẫu nhiên, không in ra.
import { writeFileSync } from 'node:fs';
import { randomBytes } from 'node:crypto';
import { performance } from 'node:perf_hooks';

const HOST = 'tntask.duckdns.org';
const API = `https://${HOST}/api/v1`;
const WS = `wss://${HOST}/api/v1/ws-raw`;
const RUNS = Number(process.env.RUNS || 20);
const OUT = process.env.OUT || '.';

let token = null;
async function api(method, path, body) {
  const res = await fetch(API + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  if (!res.ok) throw new Error(`${method} ${path} -> ${res.status} ${text.slice(0, 200)}`);
  return text ? JSON.parse(text) : {};
}

function openStomp(name, projectId, onEvent) {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(WS);
    let buf = '';
    const timer = setTimeout(() => reject(new Error(name + ': không kết nối được')), 15000);
    ws.onopen = () => ws.send(`CONNECT\naccept-version:1.1,1.2\nheart-beat:10000,10000\nAuthorization:Bearer ${token}\n\n\0`);
    ws.onerror = (e) => reject(new Error(name + ' lỗi WebSocket'));
    ws.onmessage = (m) => {
      const recvAt = performance.now();
      buf += typeof m.data === 'string' ? m.data : '';
      let i;
      while ((i = buf.indexOf('\0')) >= 0) {
        const frame = buf.slice(0, i).replace(/^\n+/, '');
        buf = buf.slice(i + 1);
        if (!frame) continue;
        const head = frame.split('\n\n')[0];
        const cmd = head.split('\n')[0];
        if (cmd === 'CONNECTED') {
          ws.send(`SUBSCRIBE\nid:sub-${name}\ndestination:/topic/projects/${projectId}/tasks\n\n\0`);
          clearTimeout(timer);
          setTimeout(() => resolve(ws), 600); // chờ đăng ký xong
        } else if (cmd === 'MESSAGE') {
          const body = frame.slice(frame.indexOf('\n\n') + 2);
          try { onEvent(name, JSON.parse(body), recvAt); } catch { /* bỏ qua */ }
        } else if (cmd === 'ERROR') {
          reject(new Error(name + ' STOMP ERROR: ' + frame.slice(0, 200)));
        }
      }
    };
  });
}

const stamp = new Date().toISOString().replace(/\D/g, '').slice(0, 14);
const email = `do.ws.${stamp}@example.com`;
const password = randomBytes(16).toString('base64url');
const state = { email };
let ws1, ws2;
try {
  await api('POST', '/auth/register', { email, password, fullName: 'Tài khoản đo WebSocket' });
  token = (await api('POST', '/auth/login', { email, password })).data.accessToken;
  const wsp = (await api('POST', '/workspaces', { name: `Đo WS ${stamp}`, description: 'Thử, sẽ xóa' })).data;
  state.workspaceId = wsp.id;
  const proj = (await api('POST', `/workspaces/${wsp.id}/projects`, { name: `Đo WS ${stamp}`, description: 'Thử', startDate: new Date().toISOString().slice(0, 10) })).data;
  state.projectId = proj.id;
  const task = (await api('POST', `/projects/${proj.id}/tasks`, { title: 'Task đo độ trễ Kanban', priority: 'MEDIUM' })).data;
  state.taskId = task.id;
  writeFileSync(OUT + '/do_ws_state.json', JSON.stringify(state, null, 2));
  console.log('Đã tạo tài khoản, project, task thử');

  const waiters = new Map(); // key "client:status:run" -> resolve
  let expect = null;
  const onEvent = (name, ev, at) => {
    if (!expect || ev.taskId !== state.taskId || ev.eventType !== 'STATUS_UPDATED' || ev.status !== expect.status) return;
    const w = expect.got;
    if (w[name] === undefined) {
      w[name] = at;
      if (w.A !== undefined && w.B !== undefined) expect.done();
    }
  };
  ws1 = await openStomp('A', proj.id, onEvent);
  ws2 = await openStomp('B', proj.id, onEvent);
  console.log('Hai cửa sổ A và B đã kết nối và đăng ký kênh task');

  const rows = [];
  let status = 'TODO';
  for (let i = 1; i <= RUNS; i++) {
    const next = status === 'TODO' ? 'IN_PROGRESS' : 'TODO';
    const got = {};
    const done = new Promise((res, rej) => {
      expect = { status: next, got, done: res };
      setTimeout(() => rej(new Error('quá 10 giây không nhận được sự kiện ở lượt ' + i)), 10000);
    });
    const wall = new Date().toISOString();
    const t0 = performance.now();
    await api('PATCH', `/tasks/${state.taskId}/status`, { status: next });
    const tResp = performance.now();
    await done;
    const row = {
      run: i, from: status, to: next, wallClockSent: wall,
      restResponseMs: +(tResp - t0).toFixed(1),
      windowAReceivedMs: +(got.A - t0).toFixed(1),
      windowBReceivedMs: +(got.B - t0).toFixed(1),
    };
    rows.push(row);
    console.log(`lượt ${String(i).padStart(2)} ${status}->${next} REST ${row.restResponseMs} ms | nhận ở A ${row.windowAReceivedMs} ms | nhận ở B ${row.windowBReceivedMs} ms`);
    status = next;
    await new Promise((r) => setTimeout(r, 700));
  }
  const all = rows.flatMap((r) => [r.windowAReceivedMs, r.windowBReceivedMs]).sort((a, b) => a - b);
  const q = (p) => all[Math.min(all.length - 1, Math.floor(p * all.length))];
  const summary = {
    measuredAt: new Date().toISOString(), target: HOST, runs: RUNS, receivers: 2,
    minMs: all[0], medianMs: q(0.5), p95Ms: q(0.95), maxMs: all[all.length - 1],
    note: 'Đo từ lúc gửi yêu cầu đổi trạng thái đến lúc sự kiện STATUS_UPDATED tới từng cửa sổ; hai cửa sổ cùng một tài khoản, cùng một máy, một đồng hồ.',
  };
  writeFileSync(OUT + '/do_ws_ketqua.json', JSON.stringify({ summary, rows }, null, 2));
  console.log('Tổng hợp:', JSON.stringify(summary));
} finally {
  try { ws1?.close(); ws2?.close(); } catch {}
  try { if (state.taskId) await api('DELETE', `/tasks/${state.taskId}`); } catch (e) { console.log('dọn task:', e.message); }
  try { if (state.workspaceId) await api('DELETE', `/workspaces/${state.workspaceId}`); } catch (e) { console.log('dọn workspace:', e.message); }
  console.log('Đã dọn task và workspace thử; tài khoản', email, 'còn lại (không có API tự xóa)');
}
