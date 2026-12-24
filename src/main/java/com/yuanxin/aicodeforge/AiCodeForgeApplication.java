package com.yuanxin.aicodeforge;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@EnableCaching
@SpringBootApplication
@MapperScan("com.yuanxin.aicodeforge.mapper")
public class AiCodeForgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiCodeForgeApplication.class, args);
    }

}
