package tech.zhenbei.unilibs.metadata.attribute.api.domain.resp

/**
 * Effective access after scene defaults and role overrides are combined.
 */
@JvmRecord
data class MetadataAttributeAccessResp(
    val visible: Boolean,
    val editable: Boolean
)
