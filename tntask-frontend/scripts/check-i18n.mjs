// Kiểm i18n:
// (a) mọi namespace ở locales/vi và locales/en có cùng tập key;
// (b) các feature đã i18n không còn chuỗi tiếng Việt viết cứng ngoài t(...).
import { readFileSync, readdirSync, statSync, existsSync } from 'node:fs';
import { join, relative, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const src = join(root, 'src');
const localesDir = join(src, 'i18n', 'locales');

const SCANNED_FEATURES = ['meeting', 'notification', 'activitylog'];
// Mẫu thoại demo cố ý giữ tiếng Việt (bộ trích xuất dự phòng chỉ hiểu từ khóa tiếng Việt).
const IGNORED_FILES = new Set(['features/meeting/constants/demoTranscript.ts']);

const errors = [];

const flatten = (obj, prefix = '', out = new Set()) => {
  for (const [k, v] of Object.entries(obj)) {
    const key = prefix ? `${prefix}.${k}` : k;
    if (v && typeof v === 'object') flatten(v, key, out);
    else out.add(key);
  }
  return out;
};

// (a) So khóa vi/en
for (const file of readdirSync(join(localesDir, 'vi')).filter((f) => f.endsWith('.json'))) {
  const viPath = join(localesDir, 'vi', file);
  const enPath = join(localesDir, 'en', file);
  if (!existsSync(enPath)) {
    errors.push(`[keys] thiếu file en/${file}`);
    continue;
  }
  const vi = flatten(JSON.parse(readFileSync(viPath, 'utf8')));
  const en = flatten(JSON.parse(readFileSync(enPath, 'utf8')));
  for (const k of vi) if (!en.has(k)) errors.push(`[keys] en/${file} thiếu "${k}"`);
  for (const k of en) if (!vi.has(k)) errors.push(`[keys] vi/${file} thiếu "${k}"`);
}

// (b) Quét chuỗi tiếng Việt viết cứng
const VIET = /[À-ỹĐđ]/u;
const COMMENT = /^\s*(\/\/|\*|\/\*|\{\s*\/\*)/;
const STR = String.raw`(?:'(?:[^'\\]|\\.)*'|"(?:[^"\\]|\\.)*"|\x60(?:[^\x60\\]|\\.)*\x60)`;
// t('key', 'fallback'), defaultValue: '...' và <Trans defaults="...">
const T_CALL = new RegExp(String.raw`\bt\(\s*${STR}\s*,\s*${STR}`, 'g');
const DEFAULT_VALUE = new RegExp(String.raw`(?:defaultValue:\s*|defaults=)${STR}`, 'g');

const walk = (dir, out = []) => {
  for (const name of readdirSync(dir)) {
    const p = join(dir, name);
    if (statSync(p).isDirectory()) walk(p, out);
    else if (/\.tsx?$/.test(name)) out.push(p);
  }
  return out;
};

for (const feature of SCANNED_FEATURES) {
  for (const file of walk(join(src, 'features', feature))) {
    const rel = relative(src, file).replace(/\\/g, '/');
    if (IGNORED_FILES.has(rel)) continue;
    const content = readFileSync(file, 'utf8');
    // Xóa các lời gọi t(...) trên toàn file (kể cả khi xuống dòng), giữ nguyên số dòng.
    const blank = (m) => m.replace(/[^\n]/g, ' ');
    const strippedLines = content.replace(T_CALL, blank).replace(DEFAULT_VALUE, blank).split(/\r?\n/);
    content.split(/\r?\n/).forEach((line, i) => {
      if (!VIET.test(line) || COMMENT.test(line) || /\bconsole\./.test(line)) return;
      if (VIET.test(strippedLines[i])) errors.push(`[text] ${rel}:${i + 1}: ${line.trim().slice(0, 100)}`);
    });
  }
}

if (errors.length) {
  for (const e of errors) console.log(e);
  console.log(`\ncheck:i18n FAIL — ${errors.length} lỗi`);
  process.exit(1);
}
console.log('check:i18n OK');
