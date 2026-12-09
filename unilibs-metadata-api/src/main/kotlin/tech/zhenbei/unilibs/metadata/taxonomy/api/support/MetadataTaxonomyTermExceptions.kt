package tech.zhenbei.unilibs.metadata.taxonomy.api.support

import tech.zhenbei.unilibs.rest.problem.ProblemException

/**
 * Factory for taxonomy-term business exceptions.
 */
object MetadataTaxonomyTermExceptions {

    @JvmStatic
    fun notFound(id: Any?): ProblemException {
        return ProblemException.notFound("Taxonomy term not found: $id")
    }

    @JvmStatic
    fun badRequest(message: String): ProblemException {
        return ProblemException.badRequest(message)
    }
}
