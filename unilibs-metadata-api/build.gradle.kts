plugins {
    `java-library`
    kotlin("jvm")
    `maven-publish`
}

description = "Unilibs Metadata Standard — 属性引擎/分类词条树契约标准（枚举词根 + Req/Resp + 服务接口 + 异常语义）"

dependencies {
    // 家族契约底座：ProblemException 哨兵（rest.problem 错误契约，R6 起的异常语义标准）
    api(libs.unilibs.rest)

    // 枚举 code 序列化标准（@JsonValue/@JsonCreator；Jackson 3 兼容 com.fasterxml.jackson.annotation）
    api(libs.jackson2.annotations)

    // 契约校验注解（Req 上的 NotBlank）
    compileOnly("jakarta.validation:jakarta.validation-api")
}
