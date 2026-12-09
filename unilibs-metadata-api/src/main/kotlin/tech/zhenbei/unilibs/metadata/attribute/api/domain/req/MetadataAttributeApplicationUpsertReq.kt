package tech.zhenbei.unilibs.metadata.attribute.api.domain.req

@JvmRecord
data class MetadataAttributeApplicationUpsertReq(
    val displayArea: String?,
    val visible: Boolean,
    val editable: Boolean,
    val required: Boolean,
    val filterable: Boolean,
    val sequence: Int?
)
