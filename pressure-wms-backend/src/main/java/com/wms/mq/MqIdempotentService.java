package com.wms.mq;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 基于 Redis SETNX 的消费端幂等去重辅助类；Redis 不可用时降级放行（由业务状态机兜底）。
 */
@Log4j2
@Component
public class MqIdempotentService {

    private static final String KEY_PREFIX = "wms:mq:idempotent:";

    private final StringRedisTemplate redisTemplate;
    private final MqProperties mqProperties;

    @Autowired
    public MqIdempotentService(@Autowired(required = false) StringRedisTemplate redisTemplate,
                               MqProperties mqProperties) {
        this.redisTemplate = redisTemplate;
        this.mqProperties = mqProperties;
    }

    /**
     * 尝试获取消息处理权。
     *
     * @return {@code true} 表示首次处理或 Redis 不可用需交由业务层幂等兜底；{@code false} 表示重复消息应跳过
     */
    public boolean tryAcquire(String consumerGroup, String messageId) {
        if (redisTemplate == null || messageId == null || messageId.isBlank()) {
            return true;
        }
        String key = KEY_PREFIX + consumerGroup + ":" + messageId;
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(
                    key, "1", Duration.ofSeconds(Math.max(60L, mqProperties.getIdempotentTtlSeconds())));
            return Boolean.TRUE.equals(acquired);
        } catch (RuntimeException e) {
            log.warn("MQ 幂等 Redis 检查降级放行: key={}, reason={}", key, e.getMessage());
            return true;
        }
    }
}
