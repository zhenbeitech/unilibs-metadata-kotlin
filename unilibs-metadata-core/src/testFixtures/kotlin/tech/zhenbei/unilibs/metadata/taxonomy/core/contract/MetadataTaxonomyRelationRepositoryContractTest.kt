package tech.zhenbei.unilibs.metadata.taxonomy.core.contract

import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyRelationEntity
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyRelationRepository

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicLong

import org.assertj.core.api.Assertions.assertThat

/**
 * 绑定关系仓储行为契约（TCK，2026-10-18 职责收口）：活跃/历史语义是本引擎的纪律核心——
 * 撤标不删行（unbound_at 置位留史）、同对象同词条至多一条活跃行、existsActiveByTerm 与
 * existsByTerm（含历史）必须区分。副本镜像管道（读模型同步等宿主管道）直写本
 * 端口，实现偏差即镜像偏差。
 *
 * <p>测试免清场：id 以纳秒偏移造唯一（对 InMemory 与共享库真库联验同构成立）。</p>
 */
abstract class MetadataTaxonomyRelationRepositoryContractTest {

    protected abstract fun createRepository(): MetadataTaxonomyRelationRepository

    @JvmField
    protected val repository: MetadataTaxonomyRelationRepository = createRepository()

    /**
     * 共享库真库联验下的唯一 id 基座（企业 1 固定，对象/词条 id 全局唯一递增）。
     */
    private val UNIQUE = AtomicLong(System.nanoTime() % 1_000_000L * 1000L)

    private fun unique(): Long {
        return UNIQUE.incrementAndGet()
    }

    private fun relation(objectType: String?, objectId: Long?, termId: Long?, source: String?): MetadataTaxonomyRelationEntity {
        val row = MetadataTaxonomyRelationEntity()
        row.enterpriseId = 1L
        row.objectType = objectType
        row.objectId = objectId
        row.termId = termId
        row.source = source
        row.boundAt = LocalDateTime.now()
        return row
    }

    @Test
    @DisplayName("save 后 findActive 命中；企业/对象类型/对象维度不匹配不命中")
    fun findActiveSemantics() {
        val objectId = unique()
        val termId = unique()
        val saved = repository.save(relation("customer", objectId, termId, "console"))
        assertThat(saved.id).isNotNull()
        assertThat(repository.findActive(1L, "customer", objectId, termId)).isPresent()
        assertThat(repository.findActive(2L, "customer", objectId, termId)).isEmpty()
        assertThat(repository.findActive(1L, "groupchat", objectId, termId)).isEmpty()
        assertThat(repository.findActive(1L, "customer", objectId + 1, termId)).isEmpty()
    }

    @Test
    @DisplayName("update 写 unbound_at 后转入历史：活跃查询不命中、existsByTerm 仍真")
    fun unbindKeepsHistory() {
        val objectId = unique()
        val termId = unique()
        val saved = repository.save(relation("customer", objectId, termId, "console"))
        assertThat(repository.existsActiveByTerm(termId)).isTrue()

        saved.unboundAt = LocalDateTime.now()
        repository.update(saved)

        assertThat(repository.findActive(1L, "customer", objectId, termId)).isEmpty()
        assertThat(repository.listActiveByObject(1L, "customer", objectId)).isEmpty()
        assertThat(repository.existsActiveByTerm(termId)).isFalse()
        // 历史行仍在：撤标留史不删行（物理删除词条会撞硬外键，deleteTerm 据此拒绝）
        assertThat(repository.existsByTerm(termId)).isTrue()
    }

    @Test
    @DisplayName("listActiveByTerms 按词条集反查活跃行（不过滤对象类型，调用方自辨）")
    fun listActiveByTermsSemantics() {
        val objectId = unique()
        val termA = unique()
        val termB = unique()
        repository.save(relation("customer", objectId, termA, "console"))
        repository.save(relation("customer", objectId, termB, "ai"))
        repository.save(relation("groupchat", objectId, termA, "console"))

        val rows: Collection<MetadataTaxonomyRelationEntity> =
                repository.listActiveByTerms(1L, listOf(termA, termB))
        assertThat(rows).hasSize(3)
        assertThat(rows).allMatch { row -> listOf<Long?>(termA, termB).contains(row.termId) }
    }

    @Test
    @DisplayName("listActiveObjectIdsByTerms 按对象类型去重返回对象 id")
    fun listActiveObjectIdsByTermsSemantics() {
        val objectId = unique()
        val otherObjectId = unique()
        val termA = unique()
        val termB = unique()
        repository.save(relation("customer", objectId, termA, "console"))
        repository.save(relation("customer", objectId, termB, "console"))
        repository.save(relation("customer", otherObjectId, termA, "console"))
        repository.save(relation("groupchat", objectId, termA, "console"))

        val objectIds = repository.listActiveObjectIdsByTerms(1L, "customer", listOf(termA, termB))
        assertThat(objectIds).containsExactlyInAnyOrder(objectId, otherObjectId)
    }
}
