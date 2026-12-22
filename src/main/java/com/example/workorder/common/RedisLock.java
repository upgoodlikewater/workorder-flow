package com.example.workorder.common;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;

/**
 * Redis 分布式锁：SET NX PX 加锁，Lua 脚本比对 token 解锁。
 *
 * <ul>
 *     <li>加锁：SET key token NX PX ttl（原子）</li>
 *     <li>解锁：Lua 脚本先比对 token 再删 key，避免删掉别人的锁</li>
 * </ul>
 *
 * <p>用于保证多实例下定时任务只让一个实例执行；未实现锁续期（watchdog），
 * 扫描任务在 30 秒 TTL 内完成。</p>
 */
@Component
public class RedisLock {

    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then "
                    + "return redis.call('del', KEYS[1]) "
                    + "else return 0 end",
            Long.class);

    private final StringRedisTemplate redisTemplate;

    public RedisLock(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean tryLock(String key, String token, Duration ttl) {
        Boolean ok = redisTemplate.opsForValue().setIfAbsent(key, token, ttl);
        return Boolean.TRUE.equals(ok);
    }

    public void unlock(String key, String token) {
        redisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(key), token);
    }
}
