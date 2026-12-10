package com.wms.mq;

/**
 * RabbitMQ 交换机、队列与路由键常量定义。
 */
public final class RabbitMqConstants {

    private RabbitMqConstants() {
    }

    // ===== 全局死信兜底 =====
    public static final String GLOBAL_DLX_EXCHANGE = "wms.dlx.exchange";
    public static final String GLOBAL_DEAD_LETTER_QUEUE = "wms.dead.letter.queue";
    public static final String GLOBAL_DEAD_LETTER_KEY = "dead.letter";

    // ===== 1. 领料锁库超时释放（延迟队列 + DLX）=====
    public static final String PICK_DELAY_EXCHANGE = "wms.pick.delay.exchange";
    public static final String PICK_DELAY_QUEUE = "wms.pick.delay.queue";
    public static final String PICK_LOCK_KEY = "pick.lock";

    public static final String PICK_DLX_EXCHANGE = "wms.pick.dlx.exchange";
    public static final String PICK_TIMEOUT_QUEUE = "wms.pick.timeout.queue";
    public static final String PICK_TIMEOUT_KEY = "pick.timeout";

    // ===== 2. AI 知识库与图谱异步任务 =====
    public static final String AI_EXCHANGE = "wms.ai.exchange";
    public static final String RAG_INDEX_QUEUE = "wms.rag.index.queue";
    public static final String RAG_INDEX_KEY = "rag.document.index";
    public static final String RAG_INDEX_PATTERN = "rag.document.#";

    public static final String GRAPH_SYNC_QUEUE = "wms.graph.sync.queue";
    public static final String GRAPH_SYNC_KEY = "graph.sync.update";
    public static final String GRAPH_SYNC_PATTERN = "graph.sync.#";

    // ===== 3. 库存变动事件驱动 =====
    public static final String INVENTORY_EXCHANGE = "wms.inventory.exchange";
    public static final String INVENTORY_WARNING_QUEUE = "wms.inventory.warning.queue";
    public static final String DASHBOARD_CACHE_QUEUE = "wms.dashboard.cache.queue";
    public static final String INVENTORY_CHANGED_KEY = "inventory.changed";
}
