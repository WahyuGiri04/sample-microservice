-- KEYS[1]: stock key (stock:event:{eventId}:tier:{tierId})
-- KEYS[2]: hold key (hold:booking:{bookingId})
-- ARGV[1]: quantity to reserve
-- ARGV[2]: hold TTL in seconds
-- Returns: remaining stock (>= 0), -1 if insufficient stock, -2 if stock key not initialized
local current = tonumber(redis.call('GET', KEYS[1]))
if not current then
    return -2
end

local qty = tonumber(ARGV[1])
if current < qty then
    return -1
end

local remaining = redis.call('DECRBY', KEYS[1], qty)
redis.call('SETEX', KEYS[2], tonumber(ARGV[2]), qty)
return remaining
