package com.chainpos.common;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class IdGen {
    private static final long EPOCH = 1704067200000L;
    private final AtomicLong seq = new AtomicLong(0);

    public synchronized long next() {
        long now = System.currentTimeMillis();
        long s = seq.incrementAndGet() & 0xFFF;
        return ((now - EPOCH) << 22) | (1L << 12) | s;
    }

    public String no(String prefix) {
        LocalDateTime t = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        return prefix + String.format("%04d%02d%02d%02d%02d%02d%03d",
                t.getYear(), t.getMonthValue(), t.getDayOfMonth(),
                t.getHour(), t.getMinute(), t.getSecond(), t.getNano() / 1_000_000);
    }
}
