package com.monica.controlgastos.models

import com.google.firebase.firestore.DocumentId
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

/**
 * Modelo de datos para representar un gasto
 */
data class Gasto(
    @DocumentId
    val id: String = "",
    val userId: String = "",
    val nombre: String = "",
    val monto: Double = 0.0,
    val categoria: String = "",
    val fecha: Long = System.currentTimeMillis(),
    val descripcion: String = ""
) {
    // Constructor vacío requerido por Firestore
    constructor() : this("", "", "", 0.0, "", System.currentTimeMillis(), "")

    /**
     * Formatea el monto a formato monetario
     */
    fun getMontoFormateado(): String {
        val formato = NumberFormat.getCurrencyInstance(Locale.US)
        return formato.format(monto)
    }

    /**
     * Formatea la fecha a formato legible
     */
    fun getFechaFormateada(): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return sdf.format(Date(fecha))
    }

    /**
     * Obtiene el mes y año del gasto
     */
    fun getMesAnio(): String {
        val sdf = SimpleDateFormat("MMMM yyyy", Locale("es", "ES"))
        return sdf.format(Date(fecha)).replaceFirstChar { it.uppercase() }
    }

    /**
     * Convierte el modelo a HashMap para Firestore
     */
    fun toHashMap(): HashMap<String, Any> {
        return hashMapOf(
            "userId" to userId,
            "nombre" to nombre,
            "monto" to monto,
            "categoria" to categoria,
            "fecha" to fecha,
            "descripcion" to descripcion
        )
    }

    companion object {
        /**
         * Lista de categorías disponibles
         */
        val CATEGORIAS = listOf(
            "Alimentación",
            "Transporte",
            "Servicios",
            "Entretenimiento",
            "Salud",
            "Educación",
            "Vivienda",
            "Ropa",
            "Tecnología",
            "Otros"
        )

        /**
         * Obtiene el emoji representativo de cada categoría
         */
        fun getCategoriaEmoji(categoria: String): String {
            return when (categoria) {
                "Alimentación" -> "🍕"
                "Transporte" -> "🚗"
                "Servicios" -> "💡"
                "Entretenimiento" -> "🎬"
                "Salud" -> "💊"
                "Educación" -> "📚"
                "Vivienda" -> "🏠"
                "Ropa" -> "👕"
                "Tecnología" -> "💻"
                else -> "💰"
            }
        }
    }
}