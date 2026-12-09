package tech.zhenbei.unilibs.metadata.taxonomy.core.service

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.event.TaxonomyRelationChangedEvent
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyEventPort
import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyRelationEntity
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.InMemoryMetadataTaxonomyRelationRepository

import org.junit.jupiter.api.Test

import java.time.LocalDateTime
import java.util.function.Function

import org.assertj.core.api.Assertions.assertThat

class DefaultMetadataTaxonomyRelationServiceTest {

    companion object {
        private val ENTERPRISE_ID = 7L
        private const val OPERATOR_UUID = "staff-uuid-42"
        private val TERM_A = 200L
        private val TERM_B = 201L
    }

    private val repository = InMemoryMetadataTaxonomyRelationRepository()

    /**
     * 记录型监听：lambda 注册（引擎只发 TaxonomyRelationChangedEvent，这里收下全部事件再筛）。
     */
    private val events = ArrayList<TaxonomyRelationChangedEvent>()

    private val service =
            DefaultMetadataTaxonomyRelationService(repository,
                    object : MetadataTaxonomyEventPort {
                        override fun publish(event: TaxonomyRelationChangedEvent) {
                            events.add(event)
                        }
                    })

    @Test
    fun replaceBySourceOnlyTouchesOwnBucket() {
        service.bind(ENTERPRISE_ID, "customer", 100L, "console", OPERATOR_UUID, listOf(TERM_A))

        // sync 桶整组替换为 [TERM_B]：console 桶的 TERM_A 行不在本桶，必须原样保留
        service.replaceBySource(ENTERPRISE_ID, "customer", 100L, "sync", OPERATOR_UUID, listOf(TERM_B))

        val active = service.listActiveByObject(ENTERPRISE_ID, "customer", 100L)
        assertThat(active).extracting(Function { row: MetadataTaxonomyRelationEntity -> row.termId })
                .containsExactlyInAnyOrder(TERM_A, TERM_B)
        assertThat(active).extracting(Function { row: MetadataTaxonomyRelationEntity -> row.source })
                .containsExactlyInAnyOrder("console", "sync")
    }

    @Test
    fun replaceBySourceUnbindsMissingTerms() {
        service.bind(ENTERPRISE_ID, "customer", 100L, "sync", OPERATOR_UUID, listOf(TERM_A, TERM_B))
        val rowA = activeRow(TERM_A)
        val rowB = activeRow(TERM_B)
        val originalBoundAt = rowB.boundAt

        // 桶内 [A, B] 替换为 [B]：A 撤（写 unbound_at），B 保留原 bound_at（不重绑）
        service.replaceBySource(ENTERPRISE_ID, "customer", 100L, "sync", OPERATOR_UUID, listOf(TERM_B))

        assertThat(repository.findActive(ENTERPRISE_ID, "customer", 100L, TERM_A)).isEmpty()
        assertThat(rowA.unboundAt).isNotNull()

        val stillActiveB =
                repository.findActive(ENTERPRISE_ID, "customer", 100L, TERM_B).orElseThrow()
        assertThat(stillActiveB.boundAt).isEqualTo(originalBoundAt)
        // 同一实例仍在活跃位：证明是保留旧行，而不是撤了重绑
        assertThat(stillActiveB).isSameAs(rowB)
    }

    @Test
    fun bindIsIdempotent() {
        service.bind(ENTERPRISE_ID, "customer", 100L, "console", OPERATOR_UUID, listOf(TERM_A))
        val firstBoundAt =
                repository.findActive(ENTERPRISE_ID, "customer", 100L, TERM_A).orElseThrow().boundAt

        // 同 (object, term) 再绑（哪怕换了 source）：活跃行唯一、boundAt 不变、不再发事件
        service.bind(ENTERPRISE_ID, "customer", 100L, "sync", OPERATOR_UUID, listOf(TERM_A))

        assertThat(service.listActiveByObject(ENTERPRISE_ID, "customer", 100L)).hasSize(1)
        assertThat(repository.findActive(ENTERPRISE_ID, "customer", 100L, TERM_A).orElseThrow().boundAt)
                .isEqualTo(firstBoundAt)
        assertThat(events).hasSize(1)
    }

    @Test
    fun unbindKeepsHistory() {
        service.bind(ENTERPRISE_ID, "customer", 100L, "console", OPERATOR_UUID, listOf(TERM_A))
        val row =
                repository.findActive(ENTERPRISE_ID, "customer", 100L, TERM_A).orElseThrow()

        service.unbind(ENTERPRISE_ID, "customer", 100L, listOf(TERM_A))

        // 撤标不删行：活跃查询全部不可见，但行实例上 unboundAt 已写
        assertThat(repository.findActive(ENTERPRISE_ID, "customer", 100L, TERM_A)).isEmpty()
        assertThat(service.listActiveByObject(ENTERPRISE_ID, "customer", 100L)).isEmpty()
        assertThat(repository.existsActiveByTerm(TERM_A)).isFalse()
        assertThat(row.unboundAt).isNotNull()
    }

    @Test
    fun unbindMissingRowIsNoOp() {
        // 空集合绑定：无操作、无事件
        service.bind(ENTERPRISE_ID, "customer", 100L, "console", OPERATOR_UUID, listOf())
        service.bind(ENTERPRISE_ID, "customer", 100L, "console", OPERATOR_UUID, listOf(TERM_A))

        // 撤不存在的词条、空集合：同样无操作、无事件
        service.unbind(ENTERPRISE_ID, "customer", 100L, listOf())
        service.unbind(ENTERPRISE_ID, "customer", 100L, listOf(TERM_B))

        assertThat(service.listActiveByObject(ENTERPRISE_ID, "customer", 100L)).hasSize(1)
        assertThat(events).hasSize(1)
    }

    @Test
    fun changeEventPublished() {
        service.bind(ENTERPRISE_ID, "customer", 100L, "console", OPERATOR_UUID, listOf(TERM_A))
        service.unbind(ENTERPRISE_ID, "customer", 100L, listOf(TERM_A))

        assertThat(events).hasSize(2)
        val bound = events[0]
        assertThat(bound.bound).isTrue()
        assertThat(bound.enterpriseId).isEqualTo(ENTERPRISE_ID)
        assertThat(bound.objectType).isEqualTo("customer")
        assertThat(bound.objectId).isEqualTo(100L)
        assertThat(bound.termId).isEqualTo(TERM_A)
        assertThat(bound.source).isEqualTo("console")

        val unbound = events[1]
        assertThat(unbound.bound).isFalse()
        assertThat(unbound.termId).isEqualTo(TERM_A)
        assertThat(unbound.source).isEqualTo("console")
    }

    @Test
    fun unbindAllByTermRetiresAllActiveRows() {
        // 两类 source × 两类对象挂同一词条；另挂一个别的词条证明撤销范围收窄到 TERM_A
        service.bind(ENTERPRISE_ID, "customer", 100L, "console", OPERATOR_UUID, listOf(TERM_A))
        service.bind(ENTERPRISE_ID, "groupchat", 300L, "sync", OPERATOR_UUID, listOf(TERM_A))
        service.bind(ENTERPRISE_ID, "customer", 100L, "console", OPERATOR_UUID, listOf(TERM_B))

        service.unbindAllByTerm(ENTERPRISE_ID, TERM_A)

        assertThat(service.listActiveByObject(ENTERPRISE_ID, "customer", 100L))
                .extracting(Function { row: MetadataTaxonomyRelationEntity -> row.termId })
                .containsExactly(TERM_B)
        assertThat(service.listActiveByObject(ENTERPRISE_ID, "groupchat", 300L)).isEmpty()

        // 全撤逐条发事件：bound=false 两条，source/objectType 各自回显
        val unboundEvents = events
                .filter { event -> !event.bound }
                .toList()
        assertThat(unboundEvents).hasSize(2)
        assertThat(unboundEvents).extracting(Function { event: TaxonomyRelationChangedEvent -> event.source })
                .containsExactlyInAnyOrder("console", "sync")
        assertThat(unboundEvents).extracting(Function { event: TaxonomyRelationChangedEvent -> event.objectType })
                .containsExactlyInAnyOrder("customer", "groupchat")
    }

    @Test
    fun listActiveObjectIdsByTermsFiltersObjectType() {
        service.bind(ENTERPRISE_ID, "customer", 100L, "console", OPERATOR_UUID, listOf(TERM_A))
        service.bind(ENTERPRISE_ID, "groupchat", 300L, "sync", OPERATOR_UUID, listOf(TERM_A))
        service.bind(ENTERPRISE_ID, "customer", 101L, "ai", OPERATOR_UUID, listOf(TERM_B))

        assertThat(service.listActiveObjectIdsByTerms(ENTERPRISE_ID, "customer", listOf(TERM_A, TERM_B)))
                .containsExactlyInAnyOrder(100L, 101L)
        assertThat(service.listActiveObjectIdsByTerms(ENTERPRISE_ID, "groupchat", listOf(TERM_A, TERM_B)))
                .containsExactly(300L)
    }

    private fun activeRow(termId: Long?): MetadataTaxonomyRelationEntity {
        return service.listActiveByObject(ENTERPRISE_ID, "customer", 100L)
                .first { row -> row.termId == termId }
    }
}
