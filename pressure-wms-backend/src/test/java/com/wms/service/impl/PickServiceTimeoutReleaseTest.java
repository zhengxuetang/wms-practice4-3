package com.wms.service.impl;

import com.wms.entity.PickApplication;
import com.wms.entity.PickDetail;
import com.wms.entity.PickDocument;
import com.wms.mapper.PickApplicationMapper;
import com.wms.mapper.PickDetailMapper;
import com.wms.mapper.PickDocumentMapper;
import com.wms.service.InventoryService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PickServiceTimeoutReleaseTest {

    @Test
    void releasesLockedStockAndRestoresApplicationWhenPicking() {
        PickApplicationMapper appMapper = mock(PickApplicationMapper.class);
        PickDetailMapper detailMapper = mock(PickDetailMapper.class);
        PickDocumentMapper docMapper = mock(PickDocumentMapper.class);
        InventoryService inventoryService = mock(InventoryService.class);

        PickServiceImpl service = new PickServiceImpl(appMapper, detailMapper, docMapper, inventoryService);

        PickDocument doc = new PickDocument();
        doc.setPickId(1L);
        doc.setApplicationId(2L);
        doc.setOperatorId(9L);
        doc.setStatus("PICKING");

        PickDetail detail = new PickDetail();
        detail.setMaterialId(11L);
        detail.setLocationId(22L);
        detail.setBatchNo("B001");
        detail.setPlannedQuantity(new BigDecimal("5.00"));

        PickApplication app = new PickApplication();
        app.setApplicationId(2L);
        app.setStatus("PICKING");

        when(docMapper.selectById(1L)).thenReturn(doc);
        when(docMapper.updateStatusCas(1L, "PICKING", "TIMEOUT_CANCELLED")).thenReturn(1);
        when(detailMapper.selectByPickId(1L)).thenReturn(List.of(detail));
        when(appMapper.selectById(2L)).thenReturn(app);

        boolean released = service.releaseTimeoutLock(1L);

        assertTrue(released);
        verify(inventoryService).unlockStock(11L, 22L, "B001", new BigDecimal("5.00"), 9L, "PICK", 1L);
        assertEquals("APPROVED", app.getStatus());
        verify(appMapper).updateById(app);
    }

    @Test
    void skipsWhenAlreadyCompleted() {
        PickApplicationMapper appMapper = mock(PickApplicationMapper.class);
        PickDetailMapper detailMapper = mock(PickDetailMapper.class);
        PickDocumentMapper docMapper = mock(PickDocumentMapper.class);
        InventoryService inventoryService = mock(InventoryService.class);

        PickServiceImpl service = new PickServiceImpl(appMapper, detailMapper, docMapper, inventoryService);

        PickDocument doc = new PickDocument();
        doc.setPickId(1L);
        doc.setStatus("COMPLETED");
        when(docMapper.selectById(1L)).thenReturn(doc);

        boolean released = service.releaseTimeoutLock(1L);

        assertFalse(released);
        verify(docMapper, never()).updateStatusCas(any(), any(), any());
        verify(inventoryService, never()).unlockStock(any(), any(), any(), any(), any(), any(), any());
    }
}
