package com.chainpos.common;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class BizNoGenerator {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter SEC = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    public String orderNo(Long storeId) {
        return "D" + storeId + LocalDate.now().format(DAY) + seq();
    }

    public String payNo() {
        return "P" + java.time.LocalDateTime.now().format(SEC) + seq();
    }

    public String refundNo() {
        return "R" + java.time.LocalDateTime.now().format(SEC) + seq();
    }

    public String shiftNo(Long storeId) {
        return "S" + storeId + java.time.LocalDateTime.now().format(SEC) + seq();
    }

    public String closeNo(Long storeId, LocalDate date) {
        return "C" + storeId + date.format(DAY) + seq();
    }

    public String billNo(String prefix) {
        return prefix + java.time.LocalDateTime.now().format(SEC) + seq();
    }

    public String txnNo(String prefix) {
        return prefix + java.time.LocalDateTime.now().format(SEC) + seq();
    }

    private String seq() {
        return String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }
}
