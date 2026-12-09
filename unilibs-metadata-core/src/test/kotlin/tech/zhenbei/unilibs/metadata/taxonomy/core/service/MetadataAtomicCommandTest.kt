package tech.zhenbei.unilibs.metadata.taxonomy.core.service

import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.event.TaxonomyRelationChangedEvent
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyEventPort
import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyRelationEntity
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyRelationRepository

import org.junit.jupiter.api.Test

import java.util.ArrayList
import java.util.function.Supplier

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.mockito.Mockito

class MetadataAtomicCommandTest {
    @Test
    fun wholeBatchJoinsOneTransactionAndDefersEventsUntilCommit() {
        val repository = Mockito.mock(MetadataTaxonomyRelationRepository::class.java)
        val events = Mockito.mock(MetadataTaxonomyEventPort::class.java)
        val transaction = RecordingTransaction()
        val service = object : AbstractMetadataTaxonomyRelationService(repository, events, transaction) {}
        Mockito.doAnswer { assertThat(transaction.active).isTrue(); null }
                .`when`(repository).lockObject(7L, "example", 11L)
        Mockito.`when`(repository.save(Mockito.any<MetadataTaxonomyRelationEntity>() ?: MetadataTaxonomyRelationEntity())).thenAnswer { call ->
            assertThat(transaction.active).isTrue()
            Mockito.verifyNoInteractions(events)
            call.getArgument<Any>(0)
        }
        service.bind(7L, "example", 11L, "manual", null, listOf(1L, 2L))
        assertThat(transaction.commands).isEqualTo(1)
        Mockito.verify(events, Mockito.times(2)).publish(Mockito.any<TaxonomyRelationChangedEvent>() ?: TaxonomyRelationChangedEvent(null, null, null, null, false, null))
    }

    @Test
    fun failedBatchDoesNotPublishUncommittedFacts() {
        val repository = Mockito.mock(MetadataTaxonomyRelationRepository::class.java)
        val events = Mockito.mock(MetadataTaxonomyEventPort::class.java)
        val transaction = RecordingTransaction()
        val service = object : AbstractMetadataTaxonomyRelationService(repository, events, transaction) {}
        Mockito.`when`(repository.save(Mockito.any<MetadataTaxonomyRelationEntity>() ?: MetadataTaxonomyRelationEntity())).thenAnswer { call -> call.getArgument<Any>(0) }
                .thenThrow(IllegalStateException("write failed"))
        assertThatThrownBy { service.bind(7L, "example", 11L, "manual", null, listOf(1L, 2L)) }
                .hasMessageContaining("write failed")
        assertThat(transaction.commands).isEqualTo(1)
        Mockito.verifyNoInteractions(events)
    }

    @Test
    fun incompleteAddressesFailBeforeAnyRepositoryAccess() {
        val repository = Mockito.mock(MetadataTaxonomyRelationRepository::class.java)
        val service = DefaultMetadataTaxonomyRelationService(repository, object : MetadataTaxonomyEventPort {
            override fun publish(event: tech.zhenbei.unilibs.metadata.taxonomy.api.domain.event.TaxonomyRelationChangedEvent) {
            }
        })
        assertThatThrownBy { service.unbind(7L, null, null, listOf(1L)) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { service.replaceBySource(null, "example", 11L, "manual", null, listOf(1L)) }
                .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { service.unbindAllByTerm(7L, null) }.isInstanceOf(IllegalArgumentException::class.java)
        Mockito.verifyNoInteractions(repository)
    }

    @Test
    fun bulkAndObjectCommandsAcquireTheSameScopeLockBeforeReading() {
        val repository = Mockito.mock(MetadataTaxonomyRelationRepository::class.java)
        val service = DefaultMetadataTaxonomyRelationService(repository, object : MetadataTaxonomyEventPort {
            override fun publish(event: tech.zhenbei.unilibs.metadata.taxonomy.api.domain.event.TaxonomyRelationChangedEvent) {
            }
        })
        service.unbindAllByTerm(7L, 1L)
        var order = Mockito.inOrder(repository)
        order.verify(repository).lockScope(7L)
        order.verify(repository).listActiveByTerm(7L, 1L)
        Mockito.clearInvocations(repository)
        service.unbind(7L, "example", 11L, listOf(1L))
        order = Mockito.inOrder(repository)
        order.verify(repository).lockScope(7L)
        order.verify(repository).lockObject(7L, "example", 11L)
        order.verify(repository).findActive(7L, "example", 11L, 1L)
    }

    /**
     * Models callback scheduling only; database rollback is verified by the host integration suite.
     */
    private class RecordingTransaction : MetadataUnitOfWork {
        val callbacks = ArrayList<Runnable>()
        var active = false
        var commands = 0

        override fun <T> required(command: Supplier<T>): T {
            commands++
            active = true
            val result: T
            try {
                result = command.get()
            } catch (ex: RuntimeException) {
                callbacks.clear()
                throw ex
            } finally {
                active = false
            }
            callbacks.forEach(Runnable::run)
            callbacks.clear()
            return result
        }

        override fun afterCommit(callback: Runnable) {
            assertThat(active).isTrue()
            callbacks.add(callback)
        }
    }
}
