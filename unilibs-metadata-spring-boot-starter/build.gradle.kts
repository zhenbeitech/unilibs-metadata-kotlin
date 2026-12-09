plugins {
    `java-library`
    kotlin("jvm")
    `maven-publish`
}

description =
    "Unilibs Metadata Spring Boot Starter — 引擎装配（仓储端口在场即用、taxonomy 缺席内存兜底；零 schema 资源，库由宿主项目自建）"

dependencies {
    api(project(":unilibs-metadata-core"))

    // 自动装配
    implementation(libs.spring.boot.autoconfigure)
    implementation(libs.spring.context)

}
