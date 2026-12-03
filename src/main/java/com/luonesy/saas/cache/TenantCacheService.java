package com.luonesy.saas.cache;

import com.luonesy.saas.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * 租户感知缓存。key 固定格式：cache:{tenantId}:{biz}:{id}
 *
 * 设计要点：
 * 1. 租户前缀由本类统一拼，业务代码拿不到不带前缀的 key；
 * 2. 没有租户上下文直接抛异常，避免"忘了加前缀"这种事故；
 * 3. 序列化统一 JSON，值可读、跨语言、便于排查。
 */
@Service
public class TenantCacheService {

    private static final Logger log = LoggerFactory.getLogger(TenantCacheService.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public TenantCacheService(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    /** 先查缓存，未命中则执行 loader 并回填 */
    public <T> T getOrLoad(String biz, Object id, Class<T> type, Supplier<T> loader, Duration ttl) {
        String key = buildKey(biz, id);
        try {
            String json = redis.opsForValue().get(key);
            if (json != null) {
                log.info("[cache HIT] {}", key);
                return objectMapper.readValue(json, type);
            }
            log.info("[cache MISS] {}", key);
            T value = loader.get();
            // 不缓存 null，防止把"查不到"固化下来（缓存穿透的另一种形态）
            if (value != null) {
                redis.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl);
            }
            return value;
        } catch (Exception e) {
            // 缓存故障不能影响主流程：降级为直接查库
            log.warn("缓存异常，降级查库 key={} 原因={}", key, e.getMessage());
            return loader.get();
        }
    }

    /** 数据变更后删缓存 */
    public void evict(String biz, Object id) {
        String key = buildKey(biz, id);
        redis.delete(key);
        log.info("[cache EVICT] {}", key);
    }

    /** 唯一入口：任何业务都别自己拼 key */
    public String buildKey(String biz, Object id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("缓存操作必须在租户上下文中进行，否则 key 无法加租户前缀");
        }
        return "cache:" + tenantId + ":" + biz + ":" + id;
    }
}
