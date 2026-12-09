package tech.zhenbei.unilibs.metadata.attribute.core.model

import java.time.LocalDateTime

/**
 * 角色在业务对象内对属性的可见/可编辑覆盖行模型（引擎中性形态）。
 * (enterprise, field, objectType, role) 唯一；硬删。
 */
class MetadataAttributePermission {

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

    var roleId: Long? = null

    var visible: Boolean? = null

    var editable: Boolean? = null

    var createdAt: LocalDateTime? = null

    var updatedAt: LocalDateTime? = null
}
