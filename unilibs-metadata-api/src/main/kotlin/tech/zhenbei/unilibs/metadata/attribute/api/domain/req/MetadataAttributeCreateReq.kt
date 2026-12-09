package tech.zhenbei.unilibs.metadata.attribute.api.domain.req

import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeCategory
import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeSource
import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeValueType

@JvmRecord
data class MetadataAttributeCreateReq(
    val fieldKey: String?,
    val displayName: String?,
    val category: MetadataAttributeCategory?,
    val valueType: MetadataAttributeValueType?,
    val source: MetadataAttributeSource?,
    val sequence: Int?,
    val metadataJson: String?
)
