package tech.zhenbei.unilibs.metadata.attribute.api.domain.resp

import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeCategory
import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeSource
import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeValueType

@JvmRecord
data class MetadataAttributeResp(
    val uuid: String?,
    val fieldKey: String?,
    val displayName: String?,
    val category: MetadataAttributeCategory?,
    val valueType: MetadataAttributeValueType?,
    val source: MetadataAttributeSource?,
    val sequence: Int?,
    val metadataJson: String?,
    val applications: List<MetadataAttributeApplicationResp>,
    val options: List<MetadataAttributeOptionResp>,
    val scope: String?
) {
    constructor(uuid: String?, fieldKey: String?, displayName: String?, category: MetadataAttributeCategory?,
                valueType: MetadataAttributeValueType?, source: MetadataAttributeSource?, sequence: Int?, metadataJson: String?,
                applications: List<MetadataAttributeApplicationResp>, options: List<MetadataAttributeOptionResp>) :
            this(uuid, fieldKey, displayName, category, valueType, source, sequence, metadataJson, applications, options, "enterprise")
}
