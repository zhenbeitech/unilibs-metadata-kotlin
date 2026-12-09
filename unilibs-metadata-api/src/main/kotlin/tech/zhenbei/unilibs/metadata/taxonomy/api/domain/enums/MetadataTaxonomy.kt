package tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue

/**
 * Open taxonomy code. Product directories are registered by host policies.
 */
@JvmRecord
data class MetadataTaxonomy(@get:JsonValue val code: String?) {

    init {
        if (code == null || !code.matches(Regex("[a-z][a-z0-9_]{0,127}"))) {
            throw IllegalArgumentException("Invalid taxonomy code")
        }
    }

    fun getCode(): String = code!!

    override fun toString(): String = code!!

    companion object {
        @JvmField
        val TAG = MetadataTaxonomy("tag")

        @JsonCreator
        @JvmStatic
        fun fromCode(code: String?): MetadataTaxonomy? {
            return if (code == null) null else MetadataTaxonomy(code)
        }
    }
}
