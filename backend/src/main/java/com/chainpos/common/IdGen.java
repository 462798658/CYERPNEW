package com.chainpos.common;

import org.springframework.stereotype.Component;

/**
 * 雪花 ID：41 位时间戳 + 5 位数据中心 + 5 位机器 + 12 位序列。
 * 生产环境从环境变量/注册中心获取 workerId，单机演示固定即可。
 */
@Component
public class IdGen {
    private static final long EPOCH = 1704067200000L; // 2024-01-01
    private final long workerId = Math.abs(System.getenv().getOrDefault("WORKER_ID", "1").hashCode()) % 32;
    private long lastTs = -1L;
    private long seq = 0L;

    public synchronized long next() {
        long ts = System.currentTimeMillis();
        if (ts < lastTs) {
            ts = lastTs;
        }
        if (ts == lastTs) {
            seq = (seq + 1) & 0xFFF;
            if (seq == 0) {
                while (ts <= lastTs) {
                    ts = System.currentTimeMillis();
                }
            }
        } else {
            seq = 0;
        }
        lastTs = ts;
        return ((ts - EPOCH) << 22) | (workerId << 17) | (workerId << 12) | seq;
    }
}
