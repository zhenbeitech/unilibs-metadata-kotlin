package tech.zhenbei.unilibs.metadata.attribute.api.domain.resp

@JvmRecord
data class MetadataAttributeApplicationResp(
    val uuid: String?,
    val objectType: String?,
    val scene: String?,
    val displayArea: String?,
    val visible: Boolean,
    val editable: Boolean,
    val required: Boolean,
    val filterable: Boolean,
    val sequence: Int
)
