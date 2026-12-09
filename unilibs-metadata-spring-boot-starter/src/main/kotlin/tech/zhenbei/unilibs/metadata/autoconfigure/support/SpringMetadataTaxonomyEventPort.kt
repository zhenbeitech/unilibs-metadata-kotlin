package tech.zhenbei.unilibs.metadata.autoconfigure.support

import org.springframework.context.ApplicationEventPublisher
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.event.TaxonomyRelationChangedEvent
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyEventPort

/**
 * [MetadataTaxonomyEventPort] 的 Spring 事件总线桥（dsl 家族 SpringDslEventPort 同款）：
 * starter 缺省装配；宿主也可自行注册端口实现接管（显式端口 bean 在场时本桥不生效——
 * 服务注入的是内核端口，按宿主实现为准）。
 */
class SpringMetadataTaxonomyEventPort(private val publisher: ApplicationEventPublisher) : MetadataTaxonomyEventPort {

    override fun publish(event: TaxonomyRelationChangedEvent) {
        publisher.publishEvent(event)
    }
}
