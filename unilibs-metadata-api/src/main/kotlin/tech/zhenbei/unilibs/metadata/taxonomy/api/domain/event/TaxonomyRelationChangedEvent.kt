package tech.zhenbei.unilibs.metadata.taxonomy.api.domain.event

/**
 * 绑定变更事件（Spring ApplicationEvent；监听方自辨 namespace/对象类型，引擎不筛）。
 *
 * <p>每次成功的绑/撤各发一条：bound=true 表示新绑（boundAt 已写），
 * bound=false 表示撤标（unboundAt 已写）；source 为写入方自报来源，引擎只回显不解释。</p>
 */
@JvmRecord
data class TaxonomyRelationChangedEvent(
    val enterpriseId: Long?,
    val objectType: String?,
    val objectId: Long?,
    val termId: Long?,
    val bound: Boolean,
    val source: String?
)
