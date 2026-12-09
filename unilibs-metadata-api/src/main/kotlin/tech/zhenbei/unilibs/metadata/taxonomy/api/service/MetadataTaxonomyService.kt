package tech.zhenbei.unilibs.metadata.taxonomy.api.service

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req.MetadataTaxonomyTermCreateReq
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req.MetadataTaxonomyTermQuery
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req.MetadataTaxonomyTermUpdateReq
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp.MetadataTaxonomyTermRef
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp.MetadataTaxonomyTermResp

interface MetadataTaxonomyService {

    fun createTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, req: MetadataTaxonomyTermCreateReq): String

    fun getTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termUuid: String): MetadataTaxonomyTermResp

    /**
     * 按 id 读，企业/taxonomy 不匹配或不存在返回 null（富集场景，容忍缺失）。
     */
    fun findTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termId: Long?): MetadataTaxonomyTermResp?

    /**
     * 整棵嵌套树，sort 升序、created_at 升序稳定排序。
     */
    fun tree(enterpriseId: Long?, taxonomy: MetadataTaxonomy): List<MetadataTaxonomyTermResp>

    /**
     * 平铺过滤列表（content 门面 queryCatalogs 内部使用）。
     */
    fun list(enterpriseId: Long?, taxonomy: MetadataTaxonomy, query: MetadataTaxonomyTermQuery): List<MetadataTaxonomyTermResp>

    /**
     * uuid → 内部雪花 id（URL 过滤参数解析用），不存在抛 404。
     */
    fun resolveTermId(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termUuid: String): Long?

    /**
     * 批量 id → 引用；缺失 id 静默跳过；null 入参容错为空表（原 Java 契约行为）。
     */
    fun findRefs(termIds: Collection<Long>?): Map<Long, MetadataTaxonomyTermRef>

    fun updateTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termUuid: String, req: MetadataTaxonomyTermUpdateReq)

    fun deleteTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termUuid: String)

    /**
     * 引用校验：termId 为 null 放行；否则校验存在、同企业、同 taxonomy、同 category（category 传 null 跳过该项）。
     */
    fun assertReference(enterpriseId: Long?, taxonomy: MetadataTaxonomy, category: String?, termId: Long?)
}
