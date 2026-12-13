package com.chainpos;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.chainpos.mapper")
public class ChainPosApplication {
    public static void main(String[] args) {
        SpringApplication.run(ChainPosApplication.class, args);
    }
}
