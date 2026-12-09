package tech.zhenbei.unilibs.metadata.attribute.core.repository

import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeApplication
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeMapping
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeOption
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributePermission

import java.time.LocalDateTime
import java.util.LinkedHashMap
import java.util.Objects
import java.util.Optional
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * 属性仓储内存实现（TCK 供件 + 精简上下文测试装配备份）：语义对齐宿主持久化实现
 * ——软删字段/选项/应用（deletedAt 置位后查询不命中）、权限与映射硬删、insert 回填
 * id/uuid。仅作测试供件，不在 starter 装配（属性引擎无生产内存兜底） */
open class InMemoryMetadataAttributeDefinitionRepository : MetadataAttributeDefinitionRepository {

    private val sequence = AtomicLong(1)
    private val fields = LinkedHashMap<Long, MetadataAttributeDefinition>()
    private val options = LinkedHashMap<Long, MetadataAttributeOption>()
    private val applications = LinkedHashMap<Long, MetadataAttributeApplication>()
    private val permissions = LinkedHashMap<Long, MetadataAttributePermission>()
    private val mappings = LinkedHashMap<Long, MetadataAttributeMapping>()

    private fun nextUuid(): String {
        return UUID.randomUUID().toString()
    }

    override fun insertField(field: MetadataAttributeDefinition) {
        field.id = sequence.incrementAndGet()
        field.uuid = nextUuid()
        fields[field.id!!] = field
    }

    override fun updateAttribute(field: MetadataAttributeDefinition) {
        field.id?.let { id -> fields.computeIfPresent(id) { _, existing ->
            if (field.displayName != null) {
                existing.displayName = field.displayName
            }
            if (field.sequence != null) {
                existing.sequence = field.sequence
            }
            if (field.metadataJson != null) existing.metadataJson = field.metadataJson
            existing
        } }
    }

    override fun findField(enterpriseId: Long?, uuid: String?): Optional<MetadataAttributeDefinition> {
        return Optional.ofNullable(fields.values.stream()
            .filter { field -> (field.enterpriseId == null || Objects.equals(enterpriseId, field.enterpriseId)) && uuid!! == field.uuid
                    && field.deletedAt == null }
            .findFirst().orElse(null))
    }

    override fun findField(enterpriseId: Long?, id: Long?): Optional<MetadataAttributeDefinition> {
        return Optional.ofNullable(fields[id])
            .filter { field -> (field.enterpriseId == null || Objects.equals(enterpriseId, field.enterpriseId)) && field.deletedAt == null }
    }

    override fun listAttributes(enterpriseId: Long?): List<MetadataAttributeDefinition> {
        return fields.values.stream()
            .filter { field -> (field.enterpriseId == null || Objects.equals(enterpriseId, field.enterpriseId)) && field.deletedAt == null }
            .sorted(java.util.Comparator.comparingLong { field: MetadataAttributeDefinition -> field.id!! })
            .toList()
    }

    override fun softDeleteField(id: Long?) {
        Optional.ofNullable(fields[id]).ifPresent { field -> field.deletedAt = LocalDateTime.now() }
    }

    override fun insertOption(option: MetadataAttributeOption) {
        option.id = sequence.incrementAndGet()
        option.uuid = nextUuid()
        options[option.id!!] = option
    }

    override fun updateOption(option: MetadataAttributeOption) {
        option.id?.let { id -> options.computeIfPresent(id) { _, existing ->
            if (option.optionLabel != null) {
                existing.optionLabel = option.optionLabel
            }
            if (option.optionValue != null) {
                existing.optionValue = option.optionValue
            }
            if (option.sequence != null) {
                existing.sequence = option.sequence
            }
            existing
        } }
    }

    override fun findOption(enterpriseId: Long?, uuid: String?): Optional<MetadataAttributeOption> {
        return Optional.ofNullable(options.values.stream()
            .filter { option -> enterpriseId!! == option.enterpriseId && uuid!! == option.uuid
                    && option.deletedAt == null }
            .findFirst().orElse(null))
    }

    override fun listOptions(fieldId: Long?): List<MetadataAttributeOption> {
        return options.values.stream()
            .filter { option -> Objects.equals(option.fieldId, fieldId) && option.deletedAt == null }
            .sorted(java.util.Comparator.comparingLong { option: MetadataAttributeOption -> option.id!! })
            .toList()
    }

    override fun softDeleteOption(id: Long?) {
        Optional.ofNullable(options[id]).ifPresent { option -> option.deletedAt = LocalDateTime.now() }
    }

    override fun findApplication(enterpriseId: Long?, fieldId: Long?,
                                 objectType: String?, scene: String?): Optional<MetadataAttributeApplication> {
        return Optional.ofNullable(applications.values.stream()
            .filter { application -> Objects.equals(enterpriseId, application.enterpriseId)
                    && Objects.equals(application.fieldId, fieldId)
                    && objectType!! == application.objectType
                    && scene!! == application.scene
                    && application.deletedAt == null }
            .findFirst().orElse(null))
    }

    override fun listApplications(enterpriseId: Long?): List<MetadataAttributeApplication> {
        return applications.values.stream()
            .filter { application -> (application.enterpriseId == null || Objects.equals(enterpriseId, application.enterpriseId))
                    && application.deletedAt == null }
            .toList()
    }

    override fun insertApplication(application: MetadataAttributeApplication) {
        application.id = sequence.incrementAndGet()
        application.uuid = nextUuid()
        applications[application.id!!] = application
    }

    override fun updateApplication(application: MetadataAttributeApplication) {
        applications[application.id!!] = application
    }

    override fun softDeleteApplication(id: Long?) {
        Optional.ofNullable(applications[id])
            .ifPresent { application -> application.deletedAt = LocalDateTime.now() }
    }

    override fun findPermission(enterpriseId: Long?, fieldId: Long?,
                                objectType: String?, roleId: Long?): Optional<MetadataAttributePermission> {
        return Optional.ofNullable(permissions.values.stream()
            .filter { permission -> enterpriseId!! == permission.enterpriseId
                    && Objects.equals(permission.fieldId, fieldId)
                    && objectType!! == permission.objectType
                    && Objects.equals(permission.roleId, roleId) }
            .findFirst().orElse(null))
    }

    override fun listPermissions(enterpriseId: Long?, objectType: String?, roleId: Long?): List<MetadataAttributePermission> {
        return permissions.values.stream()
            .filter { permission -> enterpriseId!! == permission.enterpriseId
                    && (objectType == null || objectType == permission.objectType)
                    && (roleId == null || Objects.equals(permission.roleId, roleId)) }
            .toList()
    }

    override fun insertPermission(permission: MetadataAttributePermission) {
        permission.id = sequence.incrementAndGet()
        permission.uuid = nextUuid()
        permissions[permission.id!!] = permission
    }

    override fun updatePermission(permission: MetadataAttributePermission) {
        permissions[permission.id!!] = permission
    }

    override fun deletePermission(id: Long?) {
        permissions.remove(id)
    }

    override fun deletePermissionsByField(enterpriseId: Long?, fieldId: Long?) {
        permissions.values.removeIf { permission -> enterpriseId!! == permission.enterpriseId
                && Objects.equals(permission.fieldId, fieldId) }
    }

    override fun insertMapping(mapping: MetadataAttributeMapping) {
        mapping.id = sequence.incrementAndGet()
        mapping.uuid = nextUuid()
        mappings[mapping.id!!] = mapping
    }

    override fun updateMapping(mapping: MetadataAttributeMapping) {
        mapping.id?.let { id -> mappings.computeIfPresent(id) { _, existing ->
            if (mapping.enabled != null) {
                existing.enabled = mapping.enabled
            }
            existing
        } }
    }

    override fun findMapping(enterpriseId: Long?, uuid: String?): Optional<MetadataAttributeMapping> {
        return Optional.ofNullable(mappings.values.stream()
            .filter { mapping -> enterpriseId!! == mapping.enterpriseId && uuid!! == mapping.uuid }
            .findFirst().orElse(null))
    }

    override fun listMappings(enterpriseId: Long?): List<MetadataAttributeMapping> {
        return ArrayList(mappings.values.stream()
            .filter { mapping -> enterpriseId!! == mapping.enterpriseId }
            .toList())
    }

    override fun deleteMapping(id: Long?) {
        mappings.remove(id)
    }

    override fun lockField(enterprise: Long?, uuid: String?): Optional<MetadataAttributeDefinition> {
        return findField(enterprise, uuid)
    }

    override fun hasValues(fieldUuid: String?): Boolean {
        return false
    }

    override fun optionHasValues(optionId: Long?): Boolean {
        return false
    }
}
