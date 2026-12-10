package com.wms.mq.message;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 知识图谱异步同步消息。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GraphSyncMessage implements Serializable {

    private String messageId;
    private Long ownerUserId;
    private Long documentId;
}
