package tech.zhenbei.unilibs.metadata.attribute.api.value

/**
 * Required bulk contract; implementations perform bounded snapshot IO, never per-object fallback.
 */
interface MetadataAttributeBatchValueService : MetadataAttributeValueService {
    fun readBatch(enterprise: Long?, identities: Collection<String>,
                  namespace: String, keys: Collection<String>): Map<String, AttributeReadResult>
}
