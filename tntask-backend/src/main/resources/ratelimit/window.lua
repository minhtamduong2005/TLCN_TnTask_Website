-- Cửa sổ cố định, nguyên tử: tăng bộ đếm rồi bảo đảm khoá luôn có hạn (kể cả khoá mồ côi chưa có TTL).
-- KEYS[1] = khoá, ARGV[1] = độ dài cửa sổ (giây). Trả {số lần, TTL còn lại}.
local c = redis.call('INCR', KEYS[1])
local t = redis.call('TTL', KEYS[1])
if t < 0 then
  redis.call('EXPIRE', KEYS[1], ARGV[1])
  t = tonumber(ARGV[1])
end
return {c, t}
