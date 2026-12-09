# unilibs-metadata-kotlin

> Part of the [unilibs](https://github.com/zhenbeitech) family.

Standard + operations for an **attribute engine** and a **taxonomy term tree**, as a
family of Kotlin/Java libraries for the JVM. The kit defines the contract layer
(enums, request/response shapes, service interfaces, exception semantics) and a
port-based operations kernel with default in-memory implementations. It ships
**zero schema resources and zero persistence implementations** — databases,
migrations, and ORM adapters are owned by the host project.

Group: `tech.zhenbei` (Apache-2.0)

## Modules

| Module | Role | Contents |
|---|---|---|
| `unilibs-metadata-api` | Contracts (standard) | Enum roots, Req/Resp DTOs, service interfaces, exception semantics, value/policy types (`AttributeDefinition`, `AttributeMask`, ...), ports for events and owner bridging |
| `unilibs-metadata-core` | Operations kernel | Repository ports + engine-neutral models, default services, InMemory repository implementations, phone/crypto value helpers, a repository contract test kit (`testFixtures` TCK) |
| `unilibs-metadata-spring-boot-starter` | Assembly | Spring Boot auto-configuration wiring the engine; host-provided repository/owner ports are used when present, taxonomy falls back to in-memory storage otherwise |

## Requirements

- Java 21+ (build compiles with a newer toolchain; artifacts target 21+)
- Gradle via the included wrapper (`./gradlew`)
- For the starter: Spring Boot auto-configuration runtime

## Using the artifacts

Maven coordinates:

```
tech.zhenbei:unilibs-metadata-api
tech.zhenbei:unilibs-metadata-core
tech.zhenbei:unilibs-metadata-spring-boot-starter
```

Gradle (Kotlin DSL) example:

```kotlin
dependencies {
    implementation("tech.zhenbei:unilibs-metadata-api:5.4.0")
    implementation("tech.zhenbei:unilibs-metadata-core:5.4.0")
    implementation("tech.zhenbei:unilibs-metadata-spring-boot-starter:5.4.0")
}
```

> Artifacts are published under the `tech.zhenbei` group. If a public repository
> endpoint is not yet available to you, build and install locally with
> `./gradlew publishAllToMavenLocal`.

## Building from source

```bash
./gradlew build     # compile + test
./gradlew test      # tests only
./gradlew publishAllToMavenLocal
```

The version catalog is imported from the published family catalog artifact
(`tech.zhenbei:unilibs-version-catalog`); see `settings.gradle.kts` for the
resolution and fallback logic.

## Design notes

- **Zero schema, zero persistence.** The engine speaks through repository ports;
  each host project implements them on its own ORM (MyBatis, jOOQ, JDBC, ...)
  and owns its DDL/migrations.
- **Contract test kit.** `unilibs-metadata-core` publishes test fixtures that
  define the behavioral contract (enterprise isolation, soft-delete query
  semantics, tree-scope filtering, active/history row discipline). Persistence
  implementations should subclass these TCK bases so all implementations are
  held to the same behavior.
- **Owner bridging.** Taxonomy terms reference opaque owner refs through a
  host-provided port; without one, the engine degrades gracefully (null port)
  instead of self-referencing.

## License

[Apache License 2.0](LICENSE). Copyright 2026 zhenbeitech.
