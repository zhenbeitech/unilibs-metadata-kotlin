package tech.zhenbei.unilibs.metadata.taxonomy.core.service

import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyRelationEntity

/**
 * 打标关系服务：业务对象 × taxonomy 词条绑定的写路径与活跃行查询。
 *
 * <p>接口与中性关系模型位于 core。每个写方法是一个完整原子命令，加入宿主的 REQUIRED
 * 事务；失败整体回滚，提交后逐条发出尽力通知。通知失败不改变已提交的事实。</p>
 */
interface MetadataTaxonomyRelationService {

    /**
     * 绑定（幂等：已有活跃行则跳过）。termIds 为空则无操作。
     */
    @JvmSuppressWildcards
    fun bind(enterpriseId: Long?, objectType: String?, objectId: Long?, source: String?,
             operatorIdentityUuid: String?, termIds: Collection<Long>?)

    /**
     * 解绑（只撤活跃行；不存在则无操作）。
     */
    @JvmSuppressWildcards
    fun unbind(enterpriseId: Long?, objectType: String?, objectId: Long?, termIds: Collection<Long>?)

    /**
     * 按来源桶整组替换：桶内活跃行不在 termIds 的写 unbound_at；缺失的补绑。其它 source 的行不动。
     */
    @JvmSuppressWildcards
    fun replaceBySource(enterpriseId: Long?, objectType: String?, objectId: Long?, source: String?,
                        operatorIdentityUuid: String?, termIds: Collection<Long>?)

    fun listActiveByObject(enterpriseId: Long?, objectType: String?, objectId: Long?): List<MetadataTaxonomyRelationEntity>

    /**
     * 按词条反查对象 id（活跃行；objectType 过滤）。
     */
    @JvmSuppressWildcards
    fun listActiveObjectIdsByTerms(enterpriseId: Long?, objectType: String?, termIds: Collection<Long>?): List<Long>

    /**
     * 撤销该词条在该企业下的全部活跃绑定（不区分 source/objectType）：
     * 逐条置 unboundAt 并逐条发布变更事件（bound=false）。词条退役（retire）路径使用。
     */
    fun unbindAllByTerm(enterpriseId: Long?, termId: Long?)

    /**
     * 词条存在绑定行即真——不过滤 unbound_at，含历史行（撤标留史不删行）。
     * 对账回收预判用：有历史的词条物理删除必撞 relation 硬外键，调用方应跳过删除。
     */
    fun existsByTerm(termId: Long?): Boolean

    /**
     * 按词条集合反查完整活跃行（述人契约 PersonTagService 的读模型同步/圈人反查面，
     * 分层存储宪法 2026-10-14 Wave 2）。默认实现组合既有两查（id 反查 + 逐对象拉行，
     * 行数敏感的调用方可覆写下推 SQL）。
     */
    @JvmSuppressWildcards
    fun listActiveByTerms(enterpriseId: Long?, objectType: String?,
                          termIds: Collection<Long>?): List<MetadataTaxonomyRelationEntity> {
        if (termIds == null || termIds.isEmpty()) {
            return listOf()
        }
        return listActiveObjectIdsByTerms(enterpriseId, objectType, termIds).stream()
            .flatMap { objectId -> listActiveByObject(enterpriseId, objectType, objectId).stream()
                .filter { row -> termIds.contains(row.termId!!) } }
            .toList()
    }
}
