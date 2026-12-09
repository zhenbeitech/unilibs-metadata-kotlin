package tech.zhenbei.unilibs.metadata.attribute.api.domain.req

@JvmRecord
data class MetadataAttributeOptionUpdateReq(
    val optionLabel: String?,
    val optionValue: String?,
    val sequence: Int?
)
