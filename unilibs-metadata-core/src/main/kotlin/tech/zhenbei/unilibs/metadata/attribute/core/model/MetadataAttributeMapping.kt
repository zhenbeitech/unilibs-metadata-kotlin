package tech.zhenbei.unilibs.metadata.attribute.core.model

import java.time.LocalDateTime

/**
 * 跨业务场景属性映射行模型（引擎中性形态）：源对象/场景/字段 → 目标对象/场景/字段，
 * 由 trigger_event 触发（运行时由源领域在业务事件中执行 `mapValues`）。硬删。
 */
class MetadataAttributeMapping {

    var id: Long? = null

    /**
     * 对外不透明行标识（宿主库 uuid 列，UUIDv7；插入填充由适配层负责）。
     */
    var uuid: String? = null

    var enterpriseId: Long? = null

    /**
     * 小写 code：小写 code 词根（开放注册，词根由宿主定义）。
     */
    var sourceObjectType: String? = null

    var sourceScene: String? = null

    var sourceFieldId: Long? = null

    /**
     * 小写 code：小写 code 词根（开放注册，词根由宿主定义）。
     */
    var targetObjectType: String? = null

    var targetScene: String? = null

    var targetFieldId: Long? = null

    var triggerEvent: String? = null

    var enabled: Boolean? = null

    var createdAt: LocalDateTime? = null

    var updatedAt: LocalDateTime? = null
}
