package tech.zhenbei.unilibs.metadata.attribute.core.model

import java.time.LocalDateTime

/**
 * 属性定义行模型（引擎中性形态；持久化映射归宿主适配层——MyBatis-Plus DO、jOOQ 等由
 * 宿主自选）。字段与宿主表 `metadata_attributes` 同构：category/valueType/source
 * 存小写 code 字符串，枚举解释归服务层。
 */
class MetadataAttributeDefinition {

    var id: Long? = null

    /**
     * 对外不透明行标识（宿主库 uuid 列，UUIDv7；插入填充由适配层负责）。
     */
    var uuid: String? = null

    var enterpriseId: Long? = null

    /**
     * 字段标识（企业内唯一，≤128 字符）。
     */
    var fieldKey: String? = null

    var displayName: String? = null

    /**
     * 小写 code：[tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeCategory]。
     */
    var category: String? = null

    /**
     * 小写 code：[tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeValueType]。
     */
    var valueType: String? = null

    var metadataJson: String? = null

    /**
     * 小写 code：[tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeSource]。
     */
    var source: String? = null

    var sequence: Int? = null

    var deletedAt: LocalDateTime? = null

    var createdAt: LocalDateTime? = null

    var updatedAt: LocalDateTime? = null
}
