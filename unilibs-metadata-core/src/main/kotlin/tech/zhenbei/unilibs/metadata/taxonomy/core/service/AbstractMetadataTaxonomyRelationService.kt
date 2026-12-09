package tech.zhenbei.unilibs.metadata.taxonomy.core.service

import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.event.TaxonomyRelationChangedEvent
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyEventPort
import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyRelationEntity
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyRelationRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyRelationScope

import org.slf4j.LoggerFactory

import java.time.LocalDateTime
import java.util.LinkedHashSet
import java.util.Objects

/**
 * Generic relation operations. Complete commands join the host transaction; notifications are scheduled after commit.
 */
abstract class AbstractMetadataTaxonomyRelationService(
    private val repository: MetadataTaxonomyRelationRepository,
    private val eventPort: MetadataTaxonomyEventPort,
    @JvmField protected val transactions: MetadataUnitOfWork
) : MetadataTaxonomyRelationService {

    final override fun bind(enterpriseId: Long?, objectType: String?, objectId: Long?, source: String?,
                            operatorIdentityUuid: String?, termIds: Collection<Long>?) {
        MetadataTaxonomyRelationScope.`object`(enterpriseId, objectType, objectId)
        transactions.required {
            repository.lockScope(enterpriseId)
            repository.lockObject(enterpriseId, objectType, objectId)
            for (termId in normalizeTermIds(termIds)) {
                bindTerm(enterpriseId, objectType, objectId, termId, source, operatorIdentityUuid)
            }

            null
        }
    }

    final override fun unbind(enterpriseId: Long?, objectType: String?, objectId: Long?, termIds: Collection<Long>?) {
        MetadataTaxonomyRelationScope.`object`(enterpriseId, objectType, objectId)
        transactions.required {
            repository.lockScope(enterpriseId)
            repository.lockObject(enterpriseId, objectType, objectId)
            for (termId in normalizeTermIds(termIds)) {
                repository.findActive(enterpriseId, objectType, objectId, termId)
                    .ifPresent { relation -> unbindRow(relation) }
            }

            null
        }
    }

    final override fun replaceBySource(enterpriseId: Long?, objectType: String?, objectId: Long?, source: String?,
                                       operatorIdentityUuid: String?, termIds: Collection<Long>?) {
        MetadataTaxonomyRelationScope.`object`(enterpriseId, objectType, objectId)
        transactions.required {
            repository.lockScope(enterpriseId)
            repository.lockObject(enterpriseId, objectType, objectId)
            val desired = normalizeTermIds(termIds)
            val bucket = repository.listActiveByObject(enterpriseId, objectType, objectId)
                .filter { relation -> Objects.equals(relation.source, source) }
                .toList()

            // 桶内不在目标集的行整组撤除；其它 source 的行不进 bucket，天然不动
            for (relation in bucket) {
                val relationTermId = relation.termId
                if (relationTermId == null || !desired.contains(relationTermId)) {
                    unbindRow(relation)
                }
            }

            // 目标集缺失的补绑（bindTerm 判重兜住跨 source 已活跃的行，不破 partial uk）
            for (termId in desired) {
                if (bucket.none { relation -> Objects.equals(relation.termId, termId) }) {
                    bindTerm(enterpriseId, objectType, objectId, termId, source, operatorIdentityUuid)
                }
            }

            null
        }
    }

    override fun listActiveByObject(enterpriseId: Long?, objectType: String?, objectId: Long?): List<MetadataTaxonomyRelationEntity> {
        MetadataTaxonomyRelationScope.`object`(enterpriseId, objectType, objectId)
        return repository.listActiveByObject(enterpriseId, objectType, objectId)
    }

    override fun listActiveObjectIdsByTerms(enterpriseId: Long?, objectType: String?, termIds: Collection<Long>?): List<Long> {
        MetadataTaxonomyRelationScope.enterprise(enterpriseId)
        if (objectType == null || objectType.isBlank())
            throw IllegalArgumentException("Missing relation object type")
        return repository.listActiveObjectIdsByTerms(enterpriseId, objectType, termIds)
    }

    final override fun unbindAllByTerm(enterpriseId: Long?, termId: Long?) {
        MetadataTaxonomyRelationScope.term(enterpriseId, termId)
        transactions.required {
            repository.lockScope(enterpriseId)
            for (relation in repository.listActiveByTerm(enterpriseId, termId)) {
                unbindRow(relation)
            }

            null
        }
    }

    /**
     * 不过滤 unbound_at：任一行（含已撤标的历史行）指向该词条即真。
     */
    override fun existsByTerm(termId: Long?): Boolean {
        return repository.existsByTerm(termId)
    }

    // ---------- 内部逻辑 ----------

    /**
     * 单词条绑定：已有活跃行（任意 source）则跳过——幂等且不重绑、不发事件。
     */
    private fun bindTerm(enterpriseId: Long?, objectType: String?, objectId: Long?, termId: Long?,
                         source: String?, operatorIdentityUuid: String?) {
        if (repository.findActive(enterpriseId, objectType, objectId, termId).isPresent) {
            return
        }
        val relation = MetadataTaxonomyRelationEntity()
        relation.enterpriseId = enterpriseId
        relation.objectType = objectType
        relation.objectId = objectId
        relation.termId = termId
        relation.source = source
        relation.operatorIdentityUuid = operatorIdentityUuid
        relation.boundAt = LocalDateTime.now()
        repository.save(relation)
        transactions.afterCommit { publishChange(enterpriseId, objectType, objectId, termId, true, source) }

    }

    /**
     * 单行撤标：写 unbound_at 保留历史，不删行。
     */
    private fun unbindRow(relation: MetadataTaxonomyRelationEntity) {
        relation.unboundAt = LocalDateTime.now()
        repository.update(relation)
        transactions.afterCommit { publishChange(relation.enterpriseId, relation.objectType, relation.objectId,
            relation.termId, false, relation.source) }

    }

    /**
     * 发布失败不回滚业务：warn 留痕即可，绑定事实以仓储为准。
     */
    private fun publishChange(enterpriseId: Long?, objectType: String?, objectId: Long?, termId: Long?,
                              bound: Boolean, source: String?) {
        try {
            eventPort.publish(TaxonomyRelationChangedEvent(
                enterpriseId, objectType, objectId, termId, bound, source))
        } catch (ex: RuntimeException) {
            log.warn("taxonomy 绑定变更事件发布失败（业务已落库，不回滚）: "
                    + "enterprise={} object={}:{} term={} bound={} source={}",
                enterpriseId, objectType, objectId, termId, bound, source, ex)
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(AbstractMetadataTaxonomyRelationService::class.java)

        /**
         * termIds 归一：null/空集 → 空集（写路径整体无操作）；去 null、去重、保序。
         */
        private fun normalizeTermIds(termIds: Collection<Long>?): Set<Long> {
            if (termIds == null || termIds.isEmpty()) {
                return setOf()
            }
            val ids = LinkedHashSet<Long>()
            for (termId in termIds) {
                if (termId != null) {
                    ids.add(termId)
                }
            }
            return ids
        }
    }
}
