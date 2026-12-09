package tech.zhenbei.unilibs.metadata.attribute.api.domain.resp

@JvmRecord
data class MetadataAttributeOptionResp(
    val uuid: String?,
    val optionLabel: String?,
    val optionValue: String?,
    val sequence: Int?
)
