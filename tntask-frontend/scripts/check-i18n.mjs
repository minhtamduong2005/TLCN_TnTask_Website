// Kiểm i18n:
// (a) mọi namespace ở locales/vi và locales/en có cùng tập key (bỏ qua hậu tố số nhiều _one, _other, …);
// (b) các feature đã i18n không còn chữ hiển thị viết cứng ngoài t(...): chữ tiếng Việt có dấu ở bất kỳ đâu,
//     chữ JSX giữa hai thẻ và chuỗi trong thuộc tính title/placeholder/aria-label/alt/label.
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

// (a) So khóa vi/en. Dạng số nhiều của i18next (key_one, key_other, …) quy về key gốc:
// tiếng Anh cần `_one` còn tiếng Việt chỉ có một dạng.
const PLURAL_SUFFIX = /_(zero|one|two|few|many|other)$/;
const loadKeys = (path) =>
  new Set([...flatten(JSON.parse(readFileSync(path, 'utf8')))].map((k) => k.replace(PLURAL_SUFFIX, '')));
const jsonFiles = (lang) => readdirSync(join(localesDir, lang)).filter((f) => f.endsWith('.json'));

for (const file of new Set([...jsonFiles('vi'), ...jsonFiles('en')])) {
  const viPath = join(localesDir, 'vi', file);
  const enPath = join(localesDir, 'en', file);
  if (!existsSync(viPath)) {
    errors.push(`[keys] thiếu file vi/${file}`);
    continue;
  }
  if (!existsSync(enPath)) {
    errors.push(`[keys] thiếu file en/${file}`);
    continue;
  }
  const vi = loadKeys(viPath);
  const en = loadKeys(enPath);
  for (const k of vi) if (!en.has(k)) errors.push(`[keys] en/${file} thiếu "${k}"`);
  for (const k of en) if (!vi.has(k)) errors.push(`[keys] vi/${file} thiếu "${k}"`);
}

// (b) Quét chữ viết cứng
const VIET = /[À-ỹĐđ]/u;
const STR = String.raw`(?:'(?:[^'\\\n]|\\.)*'|"(?:[^"\\\n]|\\.)*"|\x60(?:[^\x60\\]|\\.)*\x60)`;
const KEY_STR = String.raw`(?:'[\w-]+:[\w.-]+'|"[\w-]+:[\w.-]+")`;
// Các phần không cần quét, xóa đi (giữ số dòng):
const STRIP_PATTERNS = [
  /\/\*[\s\S]*?\*\//g, // comment khối, gồm cả {/* … */} trong JSX
  /(?<![:\\'"\x60\w])\/\/.*$/gm, // comment dòng (không đụng "https://")
  new RegExp(String.raw`\bconsole\.\w+\(\s*${STR}(?:\s*,\s*${STR})*`, 'g'), // chuỗi log
  new RegExp(String.raw`\bt\(\s*${STR}\s*,\s*${STR}`, 'g'), // t('key', 'fallback')
  new RegExp(String.raw`(?:defaultValue:\s*|defaults=)${STR}`, 'g'), // defaultValue / <Trans defaults>
  new RegExp(String.raw`${KEY_STR}\s*,\s*${STR}`, 'g'), // mọi cặp 'ns:key', 'fallback' (uiKey, uiError, …)
];
const blank = (m) => m.replace(/[^\n]/g, ' ');
const strip = (content) => STRIP_PATTERNS.reduce((s, re) => s.replace(re, blank), content);

// Chữ JSX giữa hai thẻ: `>Text<`; bỏ `=>`, `->` và khối có biểu thức/ký hiệu code.
const JSX_TEXT = /(?<![=\-])>([^<>{}]*)</g;
const JSX_TEXT_OK = /^[A-Za-z][A-Za-z0-9 ,.!?'’:()\/-]*$/;
const ATTR_TEXT = /\b(?:title|placeholder|aria-label|alt|label)="([^"]*)"/g;
const HAS_WORD = /[A-Za-z]{2,}/;
// Một từ viết thường (vd. "close", "event_note") là tên icon Material Symbols, không phải chữ hiển thị.
const ICON_NAME = /^[a-z][a-z0-9_]*$/;

const lineOf = (content, index) => content.slice(0, index).split('\n').length;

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
    const content = readFileSync(file, 'utf8').replace(/\r\n/g, '\n');
    const stripped = strip(content);
    const lines = content.split('\n');
    const reported = new Set();
    const report = (lineNo) => {
      if (reported.has(lineNo)) return;
      reported.add(lineNo);
      errors.push(`[text] ${rel}:${lineNo}: ${lines[lineNo - 1].trim().slice(0, 100)}`);
    };

    stripped.split('\n').forEach((line, i) => {
      if (VIET.test(line)) report(i + 1);
    });
    if (rel.endsWith('.tsx')) {
      for (const m of stripped.matchAll(JSX_TEXT)) {
        const text = m[1].trim();
        if (text && JSX_TEXT_OK.test(text) && HAS_WORD.test(text) && !ICON_NAME.test(text)) {
          report(lineOf(stripped, m.index + 1 + m[1].search(/\S/)));
        }
      }
    }
    for (const m of stripped.matchAll(ATTR_TEXT)) {
      if (HAS_WORD.test(m[1])) report(lineOf(stripped, m.index));
    }
  }
}

if (errors.length) {
  for (const e of errors) console.log(e);
  console.log(`\ncheck:i18n FAIL — ${errors.length} lỗi`);
  process.exit(1);
}
console.log('check:i18n OK');
