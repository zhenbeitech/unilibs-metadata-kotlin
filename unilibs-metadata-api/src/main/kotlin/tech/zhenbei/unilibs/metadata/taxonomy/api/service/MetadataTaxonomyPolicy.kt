package tech.zhenbei.unilibs.metadata.taxonomy.api.service

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.snapshot.MetadataTaxonomyTermSnapshot

/**
 * taxonomy 业务策略。引擎收集所有策略 bean（ObjectProvider），按 taxonomy() 分发。
 * validateSave 抛异常 = 否决保存；onDelete 抛异常 = 否决删除（引擎已内置"有子词条拒删"）。
 */
interface MetadataTaxonomyPolicy {

    fun taxonomy(): MetadataTaxonomy

    /**
     * 保存（建/改）前置校验；parent 为 null（根）时不调用。
     */
    fun validateSave(enterpriseId: Long?, term: MetadataTaxonomyTermSnapshot, parent: MetadataTaxonomyTermSnapshot?) {
    }

    /**
     * 删除前置钩子（子词条检查之后、物理删除之前）。
     */
    fun onDelete(enterpriseId: Long?, termId: Long?)
}
