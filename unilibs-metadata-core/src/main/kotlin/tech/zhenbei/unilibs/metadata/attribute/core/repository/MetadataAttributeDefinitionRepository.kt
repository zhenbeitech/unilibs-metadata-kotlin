package tech.zhenbei.unilibs.metadata.attribute.core.repository

import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeApplication
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeMapping
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeOption
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributePermission

import java.util.Optional

interface MetadataAttributeDefinitionRepository {
    fun insertField(field: MetadataAttributeDefinition)

    fun updateAttribute(field: MetadataAttributeDefinition)

    fun findField(enterpriseId: Long?, uuid: String?): Optional<MetadataAttributeDefinition>

    fun findField(enterpriseId: Long?, id: Long?): Optional<MetadataAttributeDefinition>

    fun listAttributes(enterpriseId: Long?): List<MetadataAttributeDefinition>

    /**
     * Lock the definition until the complete command commits.
     */
    fun lockField(enterpriseId: Long?, uuid: String?): Optional<MetadataAttributeDefinition>

    fun hasValues(fieldUuid: String?): Boolean

    fun optionHasValues(optionId: Long?): Boolean

    fun softDeleteField(id: Long?)

    fun insertOption(option: MetadataAttributeOption)

    fun updateOption(option: MetadataAttributeOption)

    fun findOption(enterpriseId: Long?, uuid: String?): Optional<MetadataAttributeOption>

    fun listOptions(fieldId: Long?): List<MetadataAttributeOption>

    fun softDeleteOption(id: Long?)

    /**
     * Exact enterprise row only; shared defaults are resolved by the core service.
     */
    fun findApplication(enterpriseId: Long?, fieldId: Long?,
                        objectType: String?, scene: String?): Optional<MetadataAttributeApplication>

    /**
     * Raw system defaults and enterprise rows; do not merge or discard explicit hidden overrides.
     */
    fun listApplications(enterpriseId: Long?): List<MetadataAttributeApplication>

    fun insertApplication(application: MetadataAttributeApplication)

    fun updateApplication(application: MetadataAttributeApplication)

    fun softDeleteApplication(id: Long?)

    fun findPermission(enterpriseId: Long?, fieldId: Long?,
                       objectType: String?, roleId: Long?): Optional<MetadataAttributePermission>

    fun listPermissions(enterpriseId: Long?, objectType: String?, roleId: Long?): List<MetadataAttributePermission>

    fun insertPermission(permission: MetadataAttributePermission)

    fun updatePermission(permission: MetadataAttributePermission)

    fun deletePermission(id: Long?)

    fun deletePermissionsByField(enterpriseId: Long?, fieldId: Long?)

    fun insertMapping(mapping: MetadataAttributeMapping)

    fun updateMapping(mapping: MetadataAttributeMapping)

    fun findMapping(enterpriseId: Long?, uuid: String?): Optional<MetadataAttributeMapping>

    fun listMappings(enterpriseId: Long?): List<MetadataAttributeMapping>

    fun deleteMapping(id: Long?)
}
