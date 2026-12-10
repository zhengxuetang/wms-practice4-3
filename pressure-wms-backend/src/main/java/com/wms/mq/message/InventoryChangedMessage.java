package com.wms.mq.message;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 库存变动领域事件消息。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryChangedMessage implements Serializable {

    private String messageId;
    private Long materialId;
    private Long locationId;
    private String batchNo;
    private String changeType;
    private String referenceType;
    private Long referenceId;
    private BigDecimal quantityDelta;
}
