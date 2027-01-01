-- KEYS[i] - бакет, ARGV: пары (ёмкость, период полного пополнения в мс)
-- Токены списываются, только если их хватает во всех бакетах.
local t = redis.call('TIME')
local now = t[1] * 1000 + math.floor(t[2] / 1000)
local tokens = {}
local wait = 0

for i, key in ipairs(KEYS) do
    local capacity = tonumber(ARGV[i * 2 - 1])
    local period = tonumber(ARGV[i * 2])
    local data = redis.call('HMGET', key, 'tokens', 'ts')
    local current = tonumber(data[1]) or capacity
    local ts = tonumber(data[2]) or now
    current = math.min(capacity, current + (now - ts) * capacity / period)
    tokens[i] = current
    if current < 1 then
        wait = math.max(wait, math.ceil((1 - current) * period / capacity))
    end
end

if wait > 0 then
    return wait
end

for i, key in ipairs(KEYS) do
    redis.call('HSET', key, 'tokens', tokens[i] - 1, 'ts', now)
    redis.call('PEXPIRE', key, tonumber(ARGV[i * 2]))
end
return 0
