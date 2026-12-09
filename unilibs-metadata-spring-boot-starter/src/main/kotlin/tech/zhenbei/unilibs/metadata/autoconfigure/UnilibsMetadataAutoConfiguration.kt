package tech.zhenbei.unilibs.metadata.autoconfigure

import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.SmartInitializingSingleton
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Bean
import org.springframework.core.env.Environment
import tech.zhenbei.unilibs.metadata.attribute.api.service.MetadataAttributeDefinitionService
import tech.zhenbei.unilibs.metadata.attribute.core.repository.MetadataAttributeDefinitionRepository
import tech.zhenbei.unilibs.metadata.autoconfigure.support.SpringMetadataTaxonomyEventPort
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyEventPort
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyOwnerPort
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyPolicy
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyService
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.InMemoryMetadataTaxonomyRelationRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.InMemoryMetadataTaxonomyTermRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyRelationRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyTermRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.service.DefaultMetadataTaxonomyRelationService
import tech.zhenbei.unilibs.metadata.taxonomy.core.service.DefaultMetadataTaxonomyService
import tech.zhenbei.unilibs.metadata.taxonomy.core.service.MetadataTaxonomyRelationService

/**
 * Framework assembly only. Persistent services and transactions are explicitly supplied by the host.
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "unilibs.metadata", name = ["enabled"], havingValue = "true", matchIfMissing = true)
class UnilibsMetadataAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(MetadataTaxonomyEventPort::class)
    internal fun metadataTaxonomyEventPort(publisher: ApplicationEventPublisher): MetadataTaxonomyEventPort {
        return SpringMetadataTaxonomyEventPort(publisher)
    }

    @Bean
    @ConditionalOnMissingBean(MetadataTaxonomyTermRepository::class)
    @ConditionalOnProperty(prefix = "unilibs.metadata", name = ["storage"], havingValue = "in-memory")
    internal fun metadataTaxonomyTermRepository(): MetadataTaxonomyTermRepository {
        return InMemoryMetadataTaxonomyTermRepository()
    }

    @Bean
    @ConditionalOnMissingBean(MetadataTaxonomyRelationRepository::class)
    @ConditionalOnProperty(prefix = "unilibs.metadata", name = ["storage"], havingValue = "in-memory")
    internal fun metadataTaxonomyRelationRepository(): MetadataTaxonomyRelationRepository {
        return InMemoryMetadataTaxonomyRelationRepository()
    }

    @Bean
    @ConditionalOnMissingBean(MetadataTaxonomyService::class)
    @ConditionalOnProperty(prefix = "unilibs.metadata", name = ["storage"], havingValue = "in-memory")
    internal fun metadataTaxonomyService(terms: MetadataTaxonomyTermRepository,
                                         relations: MetadataTaxonomyRelationRepository, policies: ObjectProvider<MetadataTaxonomyPolicy>,
                                         owner: ObjectProvider<MetadataTaxonomyOwnerPort>): MetadataTaxonomyService {
        return DefaultMetadataTaxonomyService(terms, policies.orderedStream().toList(), owner.getIfAvailable(), relations)
    }

    @Bean
    @ConditionalOnMissingBean(MetadataTaxonomyRelationService::class)
    @ConditionalOnProperty(prefix = "unilibs.metadata", name = ["storage"], havingValue = "in-memory")
    internal fun metadataTaxonomyRelationService(relations: MetadataTaxonomyRelationRepository, events: MetadataTaxonomyEventPort): MetadataTaxonomyRelationService {
        return DefaultMetadataTaxonomyRelationService(relations, events)
    }

    @Bean
    internal fun metadataPersistentAssemblyGuard(environment: Environment,
                                                 terms: ObjectProvider<MetadataTaxonomyTermRepository>, relations: ObjectProvider<MetadataTaxonomyRelationRepository>,
                                                 taxonomy: ObjectProvider<MetadataTaxonomyService>, bindings: ObjectProvider<MetadataTaxonomyRelationService>,
                                                 definitions: ObjectProvider<MetadataAttributeDefinitionRepository>, attributes: ObjectProvider<MetadataAttributeDefinitionService>,
                                                 transactions: ObjectProvider<tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork>): SmartInitializingSingleton {
        return SmartInitializingSingleton {
            val storage = environment.getProperty("unilibs.metadata.storage", "persistent")
            if (storage != "persistent" && storage != "in-memory")
                throw IllegalStateException("Unknown metadata storage mode: $storage")
            if (storage == "in-memory") return@SmartInitializingSingleton
            if (transactions.getIfAvailable() == null || terms.getIfAvailable() is InMemoryMetadataTaxonomyTermRepository
                || relations.getIfAvailable() is InMemoryMetadataTaxonomyRelationRepository || terms.getIfAvailable() == null || relations.getIfAvailable() == null || taxonomy.getIfAvailable() == null
                || bindings.getIfAvailable() == null || definitions.getIfAvailable() == null || attributes.getIfAvailable() == null
            ) {
                throw IllegalStateException("Persistent metadata requires host repositories and concrete services; in-memory storage must be explicitly selected.")
            }
        }
    }
}
