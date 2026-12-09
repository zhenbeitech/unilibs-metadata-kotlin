package tech.zhenbei.unilibs.metadata.attribute.core.model

import java.time.LocalDateTime

/**
 * 单选/多选属性选项行模型（引擎中性形态）。软删（deletedAt）；排序 sequence 越小越靠前。
 */
class MetadataAttributeOption {

    var id: Long? = null

    /**
     * 对外不透明行标识（宿主库 uuid 列，UUIDv7；插入填充由适配层负责）。
     */
    var uuid: String? = null

    var enterpriseId: Long? = null

    /**
     * 所属字段（`metadata_attributes.id`）。
     */
    var fieldId: Long? = null

    var optionLabel: String? = null

    /**
     * 稳定存值（值袋与导出引用此值，改名不改值）。
     */
    var optionValue: String? = null

    var sequence: Int? = null

    var deletedAt: LocalDateTime? = null

    var createdAt: LocalDateTime? = null

    var updatedAt: LocalDateTime? = null
}
