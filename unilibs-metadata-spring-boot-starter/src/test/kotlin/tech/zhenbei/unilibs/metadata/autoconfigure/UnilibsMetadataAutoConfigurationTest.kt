package tech.zhenbei.unilibs.metadata.autoconfigure

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp.MetadataOwnerRef
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyOwnerPort
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyService

import org.assertj.core.api.Assertions.assertThat

/**
 * Assembly: explicit in-memory use, host owner ports and fail-fast persistence.
 */
class UnilibsMetadataAutoConfigurationTest {

    /**
     * 消费方探针：装配时引擎实际拿到的端口实例（`null` = 降级缺席）。
     */
    companion object {
        internal var resolvedOwnerStaffPort: MetadataTaxonomyOwnerPort? = null
    }

    private val runner = ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(UnilibsMetadataAutoConfiguration::class.java))
            .withPropertyValues("unilibs.metadata.storage=in-memory")

    @BeforeEach
    fun resetProbe() {
        resolvedOwnerStaffPort = null
    }

    /**
     * 宿主消费方在场（宿主配置类以 bean 方法直取 [MetadataTaxonomyService]，同款
     * 装配形态）：装配链必须整体可起；无宿主端口、无 IAM owner 桥接目录时引擎拿到
     * null 端口（既定降级语义），不再自引用回环。
     */
    @Test
    fun taxonomyConsumerAssemblesWithoutOwnerStaffPortSelfCycle() {
        runner.withUserConfiguration(TaxonomyConsumerConfiguration::class.java).run { context ->
            assertThat(context).hasSingleBean(MetadataTaxonomyService::class.java)
            assertThat(resolvedOwnerStaffPort).isNull()
        }
    }

    /**
     * 宿主显式端口 bean 在场：默认适配退场，引擎拿到宿主实例。
     */
    @Test
    fun hostPortBeanWinsOverBundledDefault() {
        runner.withUserConfiguration(TaxonomyConsumerConfiguration::class.java, HostPortConfiguration::class.java)
                .run { context ->
                    assertThat(context).hasSingleBean(MetadataTaxonomyOwnerPort::class.java)
                    assertThat(resolvedOwnerStaffPort).isSameAs(context.getBean("hostOwnerStaffPort"))
                }
    }

    @Test
    fun persistentModeRequiresHostAdapters() {
        runner.withPropertyValues("unilibs.metadata.storage=persistent").run { context ->
            assertThat(context).hasFailed()
            assertThat(context.getStartupFailure()).hasMessageContaining("Persistent metadata requires")
        }
    }

    @Test
    fun disabledMetadataDoesNotRequirePersistence() {
        runner.withPropertyValues("unilibs.metadata.enabled=false").run { context ->
            assertThat(context).hasNotFailed()
            assertThat(context).doesNotHaveBean(MetadataTaxonomyService::class.java)
        }
    }

    @Configuration(proxyBeanMethods = false)
    internal class TaxonomyConsumerConfiguration {

        @Bean
        fun taxonomyConsumer(taxonomyService: MetadataTaxonomyService,
                             ownerStaffPorts: ObjectProvider<MetadataTaxonomyOwnerPort>): Any {
            resolvedOwnerStaffPort = ownerStaffPorts.getIfAvailable()
            return Any()
        }
    }

    @Configuration(proxyBeanMethods = false)
    internal class HostPortConfiguration {

        @Bean
        fun hostOwnerStaffPort(): MetadataTaxonomyOwnerPort {
            return object : MetadataTaxonomyOwnerPort {
                override fun ownerExists(enterpriseId: Long?, staffUuid: String): Boolean {
                    return false
                }

                override fun findOwner(staffUuid: String): MetadataOwnerRef? {
                    return null
                }
            }
        }
    }

}
