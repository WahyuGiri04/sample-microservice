-- KEYS[1]: rate limit key (ratelimit:booking:{userId})
-- ARGV[1]: max requests per window
-- ARGV[2]: window duration in seconds
-- Returns: 1 if allowed, 0 if rate limit exceeded
local current = redis.call('INCR', KEYS[1])
if current == 1 then
    redis.call('EXPIRE', KEYS[1], tonumber(ARGV[2]))
end

if current > tonumber(ARGV[1]) then
    return 0
end

return 1
