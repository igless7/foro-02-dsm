package com.monica.controlgastos

import android.app.DatePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.monica.controlgastos.databinding.ActivityAddGastoBinding
import com.monica.controlgastos.models.Gasto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AddGastoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddGastoBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    private var selectedDate: Long = System.currentTimeMillis()
    private val calendar = Calendar.getInstance()

    companion object {
        private const val TAG = "AddGastoActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddGastoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Configurar toolbar
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Agregar Gasto"

        // Inicializar Firebase
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        // Verificar que hay usuario autenticado
        if (auth.currentUser == null) {
            Toast.makeText(this, "Error: No hay sesión activa", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Configurar UI
        setupCategorySpinner()
        setupClickListeners()
        updateDateDisplay()
    }

    private fun setupCategorySpinner() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            Gasto.CATEGORIAS
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerCategoria.adapter = adapter
    }

    private fun setupClickListeners() {
        // Selector de fecha - botón
        binding.btnSelectDate.setOnClickListener {
            showDatePicker()
        }

        // Selector de fecha - texto también clickeable
        binding.tvSelectedDate.setOnClickListener {
            showDatePicker()
        }

        // Botón Guardar
        binding.btnSave.setOnClickListener {
            saveGasto()
        }

        // Botón Cancelar
        binding.btnCancel.setOnClickListener {
            finish()
        }
    }

    private fun showDatePicker() {
        calendar.timeInMillis = selectedDate

        val dialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                calendar.set(year, month, dayOfMonth, 12, 0, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                selectedDate = calendar.timeInMillis
                updateDateDisplay()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )

        // Fecha máxima: hoy
        dialog.datePicker.maxDate = System.currentTimeMillis()
        dialog.show()
    }

    private fun updateDateDisplay() {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        binding.tvSelectedDate.text = sdf.format(Date(selectedDate))
    }

    private fun saveGasto() {
        val nombre = binding.etNombre.text.toString().trim()
        val montoStr = binding.etMonto.text.toString().trim()
        val categoria = binding.spinnerCategoria.selectedItem?.toString() ?: "Otros"
        val descripcion = binding.etDescripcion.text.toString().trim()

        // Validaciones
        if (!validateInputs(nombre, montoStr)) return

        val monto = montoStr.toDoubleOrNull()
        if (monto == null || monto <= 0) {
            binding.etMonto.error = "Ingresa un monto válido"
            binding.etMonto.requestFocus()
            return
        }

        val userId = auth.currentUser?.uid
        if (userId == null) {
            Toast.makeText(this, "Error: No hay sesión activa", Toast.LENGTH_SHORT).show()
            return
        }

        showLoading(true)

        // Crear documento del gasto
        val gastoData = hashMapOf(
            "userId" to userId,
            "nombre" to nombre,
            "monto" to monto,
            "categoria" to categoria,
            "fecha" to selectedDate,
            "descripcion" to descripcion
        )

        Log.d(TAG, "Guardando gasto: $gastoData")

        firestore.collection("gastos")
            .add(gastoData)
            .addOnSuccessListener { documentRef ->
                showLoading(false)
                Log.d(TAG, "Gasto guardado con ID: ${documentRef.id}")
                Toast.makeText(this, "✅ Gasto guardado exitosamente", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                showLoading(false)
                Log.e(TAG, "Error al guardar gasto", e)
                Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun validateInputs(nombre: String, montoStr: String): Boolean {
        var isValid = true

        // Validar nombre
        if (nombre.isEmpty()) {
            binding.etNombre.error = "El nombre es requerido"
            binding.etNombre.requestFocus()
            isValid = false
        } else if (nombre.length < 3) {
            binding.etNombre.error = "Mínimo 3 caracteres"
            binding.etNombre.requestFocus()
            isValid = false
        }

        // Validar monto
        if (montoStr.isEmpty()) {
            binding.etMonto.error = "El monto es requerido"
            if (isValid) binding.etMonto.requestFocus()
            isValid = false
        } else {
            val monto = montoStr.toDoubleOrNull()
            if (monto == null || monto <= 0) {
                binding.etMonto.error = "Ingresa un monto válido mayor a 0"
                if (isValid) binding.etMonto.requestFocus()
                isValid = false
            }
        }

        return isValid
    }

    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        binding.btnSave.isEnabled = !show
        binding.btnCancel.isEnabled = !show
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}