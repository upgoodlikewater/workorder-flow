package com.example.workorder.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / OpenAPI 配置：声明 satoken 请求头并设为全局要求，
 * 这样在文档页 Authorize 里填的 token 才会真的带到调试请求里。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI workorderOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("workorder-flow 接口文档")
                        .description("作品二：工单流转系统（状态机 + 条件更新/乐观锁 + 创建幂等 + 超时自动关闭）")
                        .version("1.0.0"))
                .components(new Components().addSecuritySchemes("satoken",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("satoken")))
                .addSecurityItem(new SecurityRequirement().addList("satoken"));
    }
}
