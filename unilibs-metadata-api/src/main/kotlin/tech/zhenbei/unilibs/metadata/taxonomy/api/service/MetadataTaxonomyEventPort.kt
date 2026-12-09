package tech.zhenbei.unilibs.metadata.taxonomy.api.service

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.event.TaxonomyRelationChangedEvent

/**
 * 绑定变更事件出口端口（引擎 → 宿主方向）：core 零 Spring——内核只认本端口，
 * starter 缺省桥接 Spring 事件总线（宿主也可自行注册实现接管）。
 * 发布失败不拖挂主链路（Default 服务侧语义）。
 */
interface MetadataTaxonomyEventPort {

    fun publish(event: TaxonomyRelationChangedEvent)
}
