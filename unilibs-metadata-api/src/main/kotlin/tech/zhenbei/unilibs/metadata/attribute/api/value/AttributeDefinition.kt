package tech.zhenbei.unilibs.metadata.attribute.api.value

/**
 * Shared attribute value policy. Definition scope and value ownership are separate.
 *
 * 2026-10-28 自 Java record 逐字转写：compact 构造校验原样移入 init（文案不变）。
 * normalize 保持非空参数——Java 版 null 经 Set.of(...).contains(null) 抛 NPE，Kotlin 版
 * 改为构造期非空检查 NPE（同为 NPE，拦截点提前）。原 Set.copyOf 防御快照不再赋回
 * 属性（属性即只读集合），但其 null 元素 NPE 语义以原样求值保留。
 */
@JvmRecord
data class AttributeDefinition(
    val uuid: String?,
    val key: String?,
    val type: Type?,
    val multiple: Boolean,
    val encrypted: Boolean,
    val normalize: String,
    val owners: Set<String>?,
    val maxLength: Int,
    val precision: Int,
    val scale: Int,
    val writer: String?,
    val codes: Set<String>?,
    val keepHead: Int,
    val keepTail: Int,
    val maskMode: AttributeMask.Mode?
) {
    init {
        if (uuid == null || key == null || !key.matches(Regex("[a-z][a-z0-9_]{0,127}"))) {
            throw IllegalArgumentException("Invalid attribute identity")
        }
        if (maskMode == null) throw IllegalArgumentException("Missing mask policy")
        if (type == null || owners == null || owners.isEmpty()) {
            throw IllegalArgumentException("Incomplete attribute policy: $key")
        }
        java.util.UUID.fromString(uuid)
        if (!setOf("none", "trim", "phone_e164_v1", "phone_e164_v2", "email_lower_v1", "document_upper_v1").contains(normalize)
            || type != Type.TEXT && normalize != "none"
            || maxLength < 1 || maxLength > 65536 || precision < 1 || precision > 38
            || scale < 0 || scale > precision || keepHead < 0 || keepTail < 0
            || writer == null || !writer.matches(Regex("[a-z][a-z0-9_]*"))
        ) {
            throw IllegalArgumentException("Invalid attribute policy limits")
        }
        java.util.Set.copyOf(owners)
        if (codes != null) {
            java.util.Set.copyOf(codes)
        }
        if (owners.stream().anyMatch { owner -> owner == null || !owner.matches(Regex("[a-z][a-z0-9_]{0,127}")) }) {
            throw IllegalArgumentException("Unknown attribute owner")
        }
    }

    fun masking(): AttributeMask {
        return AttributeMask(maskMode!!, keepHead, keepTail)
    }

    enum class Type {TEXT, NUMBER, BOOLEAN, DATE, DATETIME, ENUM, IDENTITY_REF}
}
