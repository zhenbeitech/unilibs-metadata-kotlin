package tech.zhenbei.unilibs.metadata.attribute.api.domain.req

@JvmRecord
data class MetadataAttributeUpdateReq(
    val displayName: String?,
    val sequence: Int?,
    val metadataJson: String?
)
