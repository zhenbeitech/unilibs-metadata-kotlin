package tech.zhenbei.unilibs.metadata.attribute.core.model

import java.time.LocalDateTime

/**
 * 属性在业务对象 × 页面场景中的应用配置行模型（引擎中性形态）：展示区/可见/可编辑/
 * 必填/可筛/排序。软删（deletedAt）；(enterprise, field, objectType, scene) 活行唯一。
 */
class MetadataAttributeApplication {

    var id: Long? = null

    /**
     * 对外不透明行标识（宿主库 uuid 列，UUIDv7；插入填充由适配层负责）。
     */
    var uuid: String? = null

    var enterpriseId: Long? = null

    var fieldId: Long? = null

    /**
     * 小写 code：小写 code 词根（开放注册，词根由宿主定义）。
     */
    var objectType: String? = null

    /**
     * 页面场景（引擎不解释，归一化为大写存储）。
     */
    var scene: String? = null

    var displayArea: String? = null

    var visible: Boolean? = null

    var editable: Boolean? = null

    var required: Boolean? = null

    var filterable: Boolean? = null

    var sequence: Int? = null

    var deletedAt: LocalDateTime? = null

    var createdAt: LocalDateTime? = null

    var updatedAt: LocalDateTime? = null
}
