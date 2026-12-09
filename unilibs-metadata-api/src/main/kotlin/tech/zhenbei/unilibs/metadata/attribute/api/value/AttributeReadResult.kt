package tech.zhenbei.unilibs.metadata.attribute.api.value

/**
 * Version and values from the same storage snapshot.
 */
@JvmRecord
data class AttributeReadResult(
    val version: Long,
    val values: Map<String, Any>
)
