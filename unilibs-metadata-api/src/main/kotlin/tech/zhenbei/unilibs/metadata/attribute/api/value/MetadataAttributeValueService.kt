package tech.zhenbei.unilibs.metadata.attribute.api.value

/**
 * Standard internal value operations. Hosts authorize writes and public projections separately.
 */
interface MetadataAttributeValueService {
    fun definition(enterprise: Long?, key: String): AttributeDefinition

    @JvmSuppressWildcards
    fun patch(enterprise: Long?, objectUuid: String, namespace: String, values: Map<String, Any>?,
              expectedVersion: Long?, writer: String): Long

    fun read(enterprise: Long?, objectUuid: String, namespace: String, keys: Collection<String>): Map<String, Any>

    fun version(enterprise: Long?, objectUuid: String, namespace: String): Long
}
