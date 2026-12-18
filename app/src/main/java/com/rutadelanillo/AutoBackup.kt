package com.rutadelanillo

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.time.LocalDate

/**
 * Copia de seguridad automática en una carpeta que elige la persona.
 *
 * Guarda un archivo por día (`ruta-del-anillo-auto-AAAA-MM-DD.json`), que se reescribe con cada
 * cambio de ese día, y conserva los [KEEP] más recientes. Así, si un día se borra algo sin querer
 * (o se reinicia el viaje), las copias de los días anteriores siguen intactas.
 */
object AutoBackup {
    private const val PREFIX = "ruta-del-anillo-auto-"
    const val KEEP = 7

    fun fileName(day: LocalDate): String = "$PREFIX$day.json"

    /** Hace la copia si está activada. No lanza excepciones: anota si ha fallado. */
    fun run(context: Context, today: LocalDate = LocalDate.now()) {
        val store = Store(context)
        val folder = store.autoBackupFolder() ?: return
        val ok = try {
            write(context, Uri.parse(folder), fileName(today), store.exportJson())
            true
        } catch (e: Exception) {
            false
        }
        store.setAutoBackupResult(ok)
    }

    private fun write(context: Context, tree: Uri, name: String, json: String) {
        val resolver = context.contentResolver
        val dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(dir))

        val ours = mutableListOf<Pair<String, String>>() // nombre, id
        resolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val n = c.getString(1) ?: continue
                if (n.startsWith(PREFIX) && n.endsWith(".json")) ours += n to c.getString(0)
            }
        }

        val target = ours.firstOrNull { it.first == name }
            ?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it.second) }
            ?: DocumentsContract.createDocument(resolver, dir, "application/json", name)
            ?: error("No se pudo crear la copia")
        resolver.openOutputStream(target, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            ?: error("No se pudo escribir la copia")

        // Borra las copias más antiguas (los nombres llevan la fecha, así que se ordenan solos).
        val all = (ours.map { it.first } + name).distinct().sortedDescending()
        val old = all.drop(KEEP).toSet()
        ours.filter { it.first in old }.forEach {
            runCatching { DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, it.second)) }
        }
    }
}
