package com.rutadelanillo

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Explica para qué se usan los pasos. Health Connect la abre desde su pantalla de permisos
 * (y no muestra el permiso si la app no la tiene).
 */
class PrivacyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        box.addView(TextView(this).apply {
            text = "Ruta del anillo y tus pasos"
            textSize = 22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        })
        box.addView(TextView(this).apply {
            textSize = 16f
            setLineSpacing(0f, 1.2f)
            setPadding(0, pad / 2, 0, 0)
            text = "La app lee de Health Connect solo el número de pasos de cada día, para convertirlo " +
                "en kilómetros del viaje.\n\n" +
                "No lee ningún otro dato de salud, no escribe nada en Health Connect y no envía tus pasos " +
                "a ningún sitio: todo se queda en este teléfono. Solo salen de él si guardas una copia de " +
                "seguridad, en el archivo y la carpeta que tú elijas.\n\n" +
                "Puedes quitar el permiso cuando quieras desde Health Connect o desde los ajustes de la app."
        })
        setContentView(ScrollView(this).apply { addView(box) })
    }
}
