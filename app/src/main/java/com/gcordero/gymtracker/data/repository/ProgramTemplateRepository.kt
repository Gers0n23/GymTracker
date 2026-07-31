package com.gcordero.gymtracker.data.repository

import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Colección global `program_templates/` (rediseno-rutinas.md §6.1) — sin `userId`, mismo patrón
 * que `exercise_catalog`/`ExerciseCatalogRepository`: caché en memoria para la sesión actual.
 */
class ProgramTemplateRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val templatesCollection = firestore.collection("program_templates")

    private var cachedTemplates: List<ProgramTemplate>? = null

    /** Plantillas publicadas, ordenadas por nivel y luego por días/semana. */
    suspend fun getPublishedTemplates(): List<ProgramTemplate> {
        cachedTemplates?.let { return it }
        val snapshot = templatesCollection.get().await()
        val templates = snapshot.documents
            .mapNotNull { doc -> doc.toObject(ProgramTemplate::class.java)?.copy(id = doc.id) }
            .filter { it.isPublished }
        cachedTemplates = templates
        return templates
    }

    suspend fun getTemplateById(templateId: String): ProgramTemplate? {
        cachedTemplates?.firstOrNull { it.id == templateId }?.let { return it }
        val doc = templatesCollection.document(templateId).get().await()
        return doc.toObject(ProgramTemplate::class.java)?.copy(id = doc.id)
    }

    suspend fun isPopulated(): Boolean {
        val snapshot = templatesCollection.limit(1).get().await()
        return !snapshot.isEmpty
    }

    /** Publica una plantilla (solo para seeding). */
    suspend fun addTemplate(template: ProgramTemplate) {
        val docRef = templatesCollection.document()
        docRef.set(template.copy(id = docRef.id)).await()
    }

    fun invalidateCache() {
        cachedTemplates = null
    }
}
