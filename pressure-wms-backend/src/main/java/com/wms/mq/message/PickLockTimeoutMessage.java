package com.wms.mq.message;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 领料锁库超时自动释放消息。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PickLockTimeoutMessage implements Serializable {

    private String messageId;
    private Long pickId;
    private String pickNo;
    private Long operatorId;
    private Long createdAtEpochMs;
}
