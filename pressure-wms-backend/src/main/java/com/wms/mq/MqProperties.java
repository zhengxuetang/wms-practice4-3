package com.wms.mq;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ 业务开关与参数配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "wms.mq")
public class MqProperties {

    /** 是否启用 RabbitMQ 异步/延迟消息链路；关闭时回退为同步处理或跳过异步通知 */
    private boolean enabled = false;

    /** 领料锁库后未完结的超时释放时间（毫秒），默认 30 分钟 */
    private long pickLockTtlMs = 1_800_000L;

    /** 消费端幂等去重 Key 的过期时间（秒），默认 24 小时 */
    private long idempotentTtlSeconds = 86_400L;
}
