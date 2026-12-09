plugins {
    `java-library`
    `java-test-fixtures`
    kotlin("jvm")
    `maven-publish`
}

description =
    "Unilibs Metadata Engine — 属性引擎/词条树操作内核（仓储端口 + 中性模型 + Default 服务 + InMemory；持久化归宿主项目）"

dependencies {
    api(project(":unilibs-metadata-api"))
    implementation(libs.jackson.databind)
    api("com.googlecode.libphonenumber:libphonenumber:9.0.17")

    // 模板纪律：core 直接依赖只准本仓 api（零 Spring——策略 List 注入、事件走 api 的 EventPort）。
    // HttpStatus/UniBusinessException 属 api 异常标准，随 api 传递到达。

    // testFixtures 配置族不在根脚本的 BOM 注入清单（implementation/compileOnly）内，显式补：
    // 平台 + JUnit/AssertJ（契约基类要在供件里可编译，消费方 testImplementation 经
    // testFixturesUsage 传递拿到 junit/assertj 也由此保证）
    testFixturesImplementation(platform(libs.unilibs.dependencies))
    testFixturesImplementation("org.junit.jupiter:junit-jupiter")
    testFixturesImplementation("org.assertj:assertj-core")
}
