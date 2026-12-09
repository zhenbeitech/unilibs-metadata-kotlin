package tech.zhenbei.unilibs.metadata.attribute.api.domain.req

/**
 * Role-level access override for a field within one business object.
 */
@JvmRecord
data class MetadataAttributePermissionUpsertReq(
    val visible: Boolean,
    val editable: Boolean
)
