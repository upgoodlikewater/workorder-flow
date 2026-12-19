package com.example.workorder;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * workorder-flow 启动类。
 *
 * <p>作品二：工单流转系统（状态机 + 条件更新/乐观锁 + 创建幂等 + 超时自动关闭）。</p>
 */
@SpringBootApplication
@MapperScan("com.example.workorder.mapper")
@EnableScheduling
public class WorkorderApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkorderApplication.class, args);
    }
}
