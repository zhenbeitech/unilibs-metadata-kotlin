package tech.zhenbei.unilibs.metadata.attribute.api.domain.req

@JvmRecord
data class MetadataAttributeOptionCreateReq(
    val optionLabel: String?,
    val optionValue: String?,
    val sequence: Int?
)
