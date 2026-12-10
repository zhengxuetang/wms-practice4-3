package com.wms.mq.message;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 私有知识库文档异步抽取与向量化消息。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RagIndexMessage implements Serializable {

    private String messageId;
    private Long ownerUserId;
    private Long documentId;
    private long revision;
    private boolean renamed;
}
