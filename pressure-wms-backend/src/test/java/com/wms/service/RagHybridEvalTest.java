package com.wms.service;

import com.wms.entity.RagChunk;
import com.wms.mapper.RagChunkMapper;
import com.wms.rag.JdbcVectorStore;
import com.wms.rag.LocalOnnxEmbeddingEngine;
import com.wms.rag.RagProperties;
import com.wms.rag.VectorCodec;
import com.wms.rag.VectorStore;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 30-question reproducible benchmark comparing Pure Vector (bge-small-zh-v1.5)
 * vs Hybrid Retrieval (bge-small-zh-v1.5 + lexical overlap in JdbcVectorStore).
 */
class RagHybridEvalTest {

    record EvalCase(String category, String query, long expectedDocId) {}

    @Test
    void evaluatePureVectorVsHybridOn30Queries() {
        var props = new RagProperties();
        props.getEmbedding().setMode("local");
        props.getEmbedding().setAllowHashFallback(false);
        var engine = new LocalOnnxEmbeddingEngine(props.getEmbedding());
        System.out.println("[EVAL] Embedding mode=" + engine.mode() + " details=" + engine.details());

        // 24 realistic WMS knowledge base chunks
        List<String[]> docs = List.of(
            // 1..12: Structurally similar WMS specs, orders, pick docs, locations (exact code sensitive)
            new String[]{"material_specs.xlsx", "物料编码 MAT-VLT-101，名称：0.5级数显交流电压表表头，规格 0-500V，默认存放库位 LOC-A01-01，安全库存下限 120 台，供应商华东仪表厂。"},
            new String[]{"material_specs.xlsx", "物料编码 MAT-VLT-102，名称：0.2级高精度直流电压表表头，规格 0-300V，默认存放库位 LOC-A01-02，安全库存下限 80 台，供应商青岛精密仪器。"},
            new String[]{"material_specs.xlsx", "物料编码 MAT-VLT-103，名称：指针式工业电压表机芯，规格 0-600V，默认存放库位 LOC-A01-03，安全库存下限 200 台，供应商济南传感科技。"},
            new String[]{"material_specs.xlsx", "物料编码 MAT-VLT-104，名称：电压表防爆铝合金外壳，规格 IP65，默认存放库位 LOC-A02-01，安全库存下限 150 件，供应商烟台铸造厂。"},
            new String[]{"material_specs.xlsx", "物料编码 MAT-VLT-105，名称：voltage-ADC 采样模块，规格 24bit，默认存放库位 LOC-A02-02，安全库存下限 60 片，供应商深圳微电子。"},
            new String[]{"purchase_orders.docx", "采购单号 PO-20260714-01，供应商华东仪表厂，采购物料 MAT-VLT-101 共 300 台，单价 85 元，预计 7 月 20 日到货，采购负责人王强。"},
            new String[]{"purchase_orders.docx", "采购单号 PO-20260714-02，供应商青岛精密仪器，采购物料 MAT-VLT-102 共 150 台，单价 145 元，预计 7 月 22 日到货，采购负责人李娜。"},
            new String[]{"purchase_orders.docx", "采购单号 PO-20260714-03，供应商济南传感科技，采购物料 MAT-VLT-103 共 500 台，单价 62 元，预计 7 月 25 日到货，采购负责人赵敏。"},
            new String[]{"pick_records.pdf", "生产领料单 PICK-20260801-01，关联工单 WO-8801，领用物料 MAT-VLT-101，申请数量 50 台，实发数量 50 台，仓管员张伟签发。"},
            new String[]{"pick_records.pdf", "生产领料单 PICK-20260801-02，关联工单 WO-8802，领用物料 MAT-VLT-102，申请数量 30 台，实发数量 28 台，仓管员陈静签发，欠发 2 台待补。"},
            new String[]{"pick_records.pdf", "生产领料单 PICK-20260801-03，关联工单 WO-8803，领用物料 MAT-VLT-104，申请数量 80 件，实发数量 80 件，退料 5 件已回补库存。"},
            new String[]{"location_map.md", "库位编码 LOC-B02-03 位于成品恒温仓 B 区 2 排 3 层，专用于存放已校准待出库的 0.2 级电压表成品，温湿度要求 20±2℃、湿度低于 55%。"},
            // 13..24: Natural language SOPs & system rules
            new String[]{"sop_inbound_qc.pdf", "原料入库质检规范：采购到货后必须先创建入库单并提交质检，抽检比例不低于 10%，若发现不良品需记录缺陷数量并隔离至不合格区，严禁未经质检直接上架。"},
            new String[]{"sop_pick_concurrency.md", "生产领料防超卖流程：仓管员审批领料申请后先执行配料锁库，实发复核时由数据库按可用量条件原子扣减，单据、明细、库存余额与流水在同一事务内更新，删单自动回补。"},
            new String[]{"sop_return_policy.md", "生产退料操作规定：车间多余完好物料退回仓库时须填写逐笔退料记录并注明原因，系统自动绑定当前登录账号为操作人，禁止前端手工冒传操作人，并防止重复点击导致重复入库。"},
            new String[]{"sop_stock_count.docx", "库存盘点差异处理：盘点发现账面数量与实物数量不一致时，须提交盘点差异单，由具备复核权限的仓库主管审批通过后方可调整库存余额。"},
            new String[]{"sop_traceability.pdf", "成品批次追溯规范：每台电压表成品入库时绑定唯一序列号，出库时记录来源领料单与原料批次号，售后出现质量问题可按序列号反向追溯至供应商及质检记录。"},
            new String[]{"sop_security.md", "账号与密码安全基线：系统密码采用 PBKDF2-HMAC-SHA256 加盐慢哈希存储，连续登录失败达到 5 次将触发 Redis 限流锁定账号 15 分钟，防止弱口令暴力试探。"},
            new String[]{"sop_face_login.md", "仓库共用终端刷脸登录规定：支持被动活体检测拦截照片与手机翻拍，验证通过后复用原有 Shiro 权限会话；数据库仅保存人脸特征向量，严禁存储员工人脸原图。"},
            new String[]{"sop_warning.md", "库存预警机制：当某物料在仓库的可用库存低于设定的安全库存下限时，系统自动生成低库存预警并通知对应物料负责人发起补货采购。"},
            new String[]{"sop_outbound.docx", "销售出库校验规则：领料出库须关联已完成且同仓库的领料单，物料、库位、批次及实发数量须完全一致，同一领料来源仅允许确认出库一次。"},
            new String[]{"sop_calibration.pdf", "高精度表头校准规范：0.2 级及以上电压表表头入库前须在标准源校准室静置 4 小时，由计量员出具校准合格标签后方可移入成品仓。"},
            new String[]{"sop_supplier_rating.md", "供应商年度评级标准：按到货准时率 40%、质检一次合格率 40%、售后响应速度 20% 综合打分，评级低于 3 星的供应商暂停新增采购订单。"},
            new String[]{"sop_backup.md", "数据库备份与迁移规范：生产库每日凌晨 2 点自动全量备份，所有表结构变更统一通过 Flyway 版本化脚本管理，禁止手工在线修改线上表结构。"}
        );

        List<RagChunk> rows = new ArrayList<>();
        for (int i = 0; i < docs.size(); i++) {
            float[] vec = engine.embed(docs.get(i)[1]);
            RagChunk c = new RagChunk();
            c.setId((long) (i + 1));
            c.setDocId((long) (i + 1));
            c.setFilename(docs.get(i)[0]);
            c.setChunkIndex(0);
            c.setContent(docs.get(i)[1]);
            c.setEmbedding(VectorCodec.join(vec));
            rows.add(c);
        }

        RagChunkMapper mapper = mock(RagChunkMapper.class);
        when(mapper.countByOwner(1L)).thenReturn((long) rows.size());
        when(mapper.selectSearchPage(eq(1L), anyLong(), anyInt())).thenAnswer(call -> {
            long after = call.getArgument(1);
            int pageSize = call.getArgument(2);
            int start = (int) after;
            if (start >= rows.size()) return List.of();
            return rows.subList(start, Math.min(rows.size(), start + pageSize));
        });

        JdbcVectorStore store = new JdbcVectorStore(mapper, props);

        // 30 fixed queries: 12 exact-code + 12 natural-language + 6 unanswerable
        List<EvalCase> cases = List.of(
            // Exact code / document ID (12)
            new EvalCase("exact", "MAT-VLT-101 的安全库存下限是多少？", 1),
            new EvalCase("exact", "MAT-VLT-102 是哪个供应商供货的？", 2),
            new EvalCase("exact", "MAT-VLT-103 放在哪个库位？", 3),
            new EvalCase("exact", "MAT-VLT-104 的防护规格是什么？", 4),
            new EvalCase("exact", "MAT-VLT-105 的安全库存是多少片？", 5),
            new EvalCase("exact", "采购单 PO-20260714-01 的负责人是谁？", 6),
            new EvalCase("exact", "PO-20260714-02 预计什么时候到货？", 7),
            new EvalCase("exact", "PO-20260714-03 的采购单价是多少？", 8),
            new EvalCase("exact", "领料单 PICK-20260801-01 对应哪个工单？", 9),
            new EvalCase("exact", "PICK-20260801-02 实际发了多少台，还欠发几台？", 10),
            new EvalCase("exact", "PICK-20260801-03 退料了几件？", 11),
            new EvalCase("exact", "库位 LOC-B02-03 的温湿度要求是什么？", 12),
            // Natural language SOP (12)
            new EvalCase("nl", "采购原料到货后抽检比例最低要多少，不质检能直接上架吗？", 13),
            new EvalCase("nl", "并发领料的时候系统是怎么防止库存扣成负数的？", 14),
            new EvalCase("nl", "车间把用剩的料退回仓库时怎么防止重复入库？", 15),
            new EvalCase("nl", "盘点发现账面和实物数量对不上需要谁审批？", 16),
            new EvalCase("nl", "售后发现电压表坏了怎么查到原来的原料供应商？", 17),
            new EvalCase("nl", "账号密码连续输错几次会被锁定，锁多久？", 18),
            new EvalCase("nl", "刷脸登录会不会保存员工的人脸照片原图？", 19),
            new EvalCase("nl", "库存低于下限的时候系统会怎么提醒补货？", 20),
            new EvalCase("nl", "同一张领料单能重复确认出库两次吗？", 21),
            new EvalCase("nl", "高精度表头入库前需要在校准室静置几个小时？", 22),
            new EvalCase("nl", "供应商年度打分里准时率和质检合格率各占多少权重？", 23),
            new EvalCase("nl", "线上数据库每天几点备份，能手工改表结构吗？", 24),
            // Unanswerable / out-of-domain (6)
            new EvalCase("unanswerable", "公司食堂中午几点开饭，有清真窗口吗？", -1),
            new EvalCase("unanswerable", "今年年终奖大概发几个月工资？", -1),
            new EvalCase("unanswerable", "青岛明天会下雨吗，需要带伞吗？", -1),
            new EvalCase("unanswerable", "员工病假和年假在钉钉上怎么请假？", -1),
            new EvalCase("unanswerable", "出差去上海住酒店每天报销上限是多少元？", -1),
            new EvalCase("unanswerable", "Python 里用 conda 怎么创建虚拟环境？", -1)
        );

        int exactPure1 = 0, exactPure3 = 0, exactHyb1 = 0, exactHyb3 = 0;
        int nlPure1 = 0, nlPure3 = 0, nlHyb1 = 0, nlHyb3 = 0;
        double maxUnansPure = 0.0, maxUnansHyb = 0.0;
        double minAnsPure = 1.0, minAnsHyb = 1.0;

        System.out.println("\n=== CASE-BY-CASE COMPARISON (30 QUERIES) ===");
        for (EvalCase ec : cases) {
            float[] qvec = engine.embed(ec.query());
            // Pure vector: pass null as queryText so lexicalOverlap = 0
            List<VectorStore.Hit> pureHits = store.search(1L, qvec, null, 3, 0.0);
            // Hybrid: pass actual queryText (production behavior)
            List<VectorStore.Hit> hybHits = store.search(1L, qvec, ec.query(), 3, 0.0);

            long pTop1 = pureHits.isEmpty() ? -1 : pureHits.get(0).getDocId();
            double pScore1 = pureHits.isEmpty() ? 0 : pureHits.get(0).getScore();
            long hTop1 = hybHits.isEmpty() ? -1 : hybHits.get(0).getDocId();
            double hScore1 = hybHits.isEmpty() ? 0 : hybHits.get(0).getScore();

            if (ec.expectedDocId() > 0) {
                boolean p1 = pTop1 == ec.expectedDocId();
                boolean p3 = pureHits.stream().anyMatch(h -> h.getDocId() == ec.expectedDocId());
                boolean h1 = hTop1 == ec.expectedDocId();
                boolean h3 = hybHits.stream().anyMatch(h -> h.getDocId() == ec.expectedDocId());
                minAnsPure = Math.min(minAnsPure, pScore1);
                minAnsHyb = Math.min(minAnsHyb, hScore1);

                if ("exact".equals(ec.category())) {
                    if (p1) exactPure1++;
                    if (p3) exactPure3++;
                    if (h1) exactHyb1++;
                    if (h3) exactHyb3++;
                } else {
                    if (p1) nlPure1++;
                    if (p3) nlPure3++;
                    if (h1) nlHyb1++;
                    if (h3) nlHyb3++;
                }
                if (p1 != h1 || !p3 || !h3) {
                    System.out.printf("  [DIFF][%s] Q=\"%s\" | expected=%d | Pure top1=%d(%.3f) hit3=%s | Hybrid top1=%d(%.3f) hit3=%s%n",
                            ec.category(), ec.query(), ec.expectedDocId(), pTop1, pScore1, p3, hTop1, hScore1, h3);
                }
            } else {
                maxUnansPure = Math.max(maxUnansPure, pScore1);
                maxUnansHyb = Math.max(maxUnansHyb, hScore1);
                System.out.printf("  [UNANS] Q=\"%s\" | Pure max=%.3f(doc=%d) | Hybrid max=%.3f(doc=%d)%n",
                        ec.query(), pScore1, pTop1, hScore1, hTop1);
            }
        }

        // Check refusal accuracy at a clean threshold (e.g. 0.55)
        double refusalThreshold = 0.55;
        int pureRefused = 0, hybRefused = 0;
        for (EvalCase ec : cases) {
            if (ec.expectedDocId() > 0) continue;
            float[] qvec = engine.embed(ec.query());
            if (store.search(1L, qvec, null, 3, refusalThreshold).isEmpty()) pureRefused++;
            if (store.search(1L, qvec, ec.query(), 3, refusalThreshold).isEmpty()) hybRefused++;
        }

        System.out.println("\n=== SUMMARY (30 QUERIES: 12 exact + 12 nl + 6 unanswerable) ===");
        System.out.printf("Exact-Code (12):  Pure Hit@1=%d/12 (%.1f%%) Hit@3=%d/12 (%.1f%%) | Hybrid Hit@1=%d/12 (%.1f%%) Hit@3=%d/12 (%.1f%%)%n",
                exactPure1, exactPure1 * 100.0 / 12, exactPure3, exactPure3 * 100.0 / 12,
                exactHyb1, exactHyb1 * 100.0 / 12, exactHyb3, exactHyb3 * 100.0 / 12);
        System.out.printf("Natural-Lang(12): Pure Hit@1=%d/12 (%.1f%%) Hit@3=%d/12 (%.1f%%) | Hybrid Hit@1=%d/12 (%.1f%%) Hit@3=%d/12 (%.1f%%)%n",
                nlPure1, nlPure1 * 100.0 / 12, nlPure3, nlPure3 * 100.0 / 12,
                nlHyb1, nlHyb1 * 100.0 / 12, nlHyb3, nlHyb3 * 100.0 / 12);
        int totP1 = exactPure1 + nlPure1, totP3 = exactPure3 + nlPure3;
        int totH1 = exactHyb1 + nlHyb1, totH3 = exactHyb3 + nlHyb3;
        System.out.printf("Overall-Ans (24): Pure Hit@1=%d/24 (%.1f%%) Hit@3=%d/24 (%.1f%%) | Hybrid Hit@1=%d/24 (%.1f%%) Hit@3=%d/24 (%.1f%%)%n",
                totP1, totP1 * 100.0 / 24, totP3, totP3 * 100.0 / 24,
                totH1, totH1 * 100.0 / 24, totH3, totH3 * 100.0 / 24);
        System.out.printf("Score Separation: minAnsPure=%.3f maxUnansPure=%.3f | minAnsHyb=%.3f maxUnansHyb=%.3f%n",
                minAnsPure, maxUnansPure, minAnsHyb, maxUnansHyb);
        System.out.printf("Unanswerable (6) @ threshold=%.2f: Pure Refused=%d/6 | Hybrid Refused=%d/6%n",
                refusalThreshold, pureRefused, hybRefused);

        assertTrue(totH1 >= totP1, "Hybrid Hit@1 should be >= Pure Vector Hit@1");
        assertTrue(totH3 >= totP3, "Hybrid Hit@3 should be >= Pure Vector Hit@3");
    }
}
