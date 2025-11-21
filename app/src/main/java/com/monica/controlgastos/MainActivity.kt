package com.monica.controlgastos

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.monica.controlgastos.adapters.GastosAdapter
import com.monica.controlgastos.databinding.ActivityMainBinding
import com.monica.controlgastos.models.Gasto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var adapter: GastosAdapter

    // Lista completa de gastos del usuario
    private val allGastosList = mutableListOf<Gasto>()
    // Lista filtrada que se muestra
    private val filteredGastosList = mutableListOf<Gasto>()

    private var selectedMonth: Int = Calendar.getInstance().get(Calendar.MONTH)
    private var selectedYear: Int = Calendar.getInstance().get(Calendar.YEAR)
    private var selectedCategory: String = "Todas"

    companion object {
        private const val TAG = "MainActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Configurar toolbar
        setSupportActionBar(binding.toolbar)

        // Inicializar Firebase
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        // Verificar autenticación
        if (auth.currentUser == null) {
            navigateToLogin()
            return
        }

        // Configurar UI
        setupRecyclerView()
        setupSpinners()
        setupClickListeners()
        displayUserInfo()
    }

    override fun onResume() {
        super.onResume()
        if (auth.currentUser != null) {
            loadAllGastos()
        }
    }

    private fun setupRecyclerView() {
        adapter = GastosAdapter(
            gastos = filteredGastosList,
            onDeleteClick = { gasto -> confirmDeleteGasto(gasto) },
            onItemClick = { gasto -> showGastoDetails(gasto) }
        )

        binding.recyclerViewGastos.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
        }
    }

    private fun setupSpinners() {
        // Spinner de Meses
        val meses = arrayOf(
            "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
            "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
        )

        val monthAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, meses)
        monthAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerMes.adapter = monthAdapter
        binding.spinnerMes.setSelection(selectedMonth)

        binding.spinnerMes.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedMonth = position
                filterAndDisplayGastos()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Spinner de Categorías
        val categorias = mutableListOf("Todas")
        categorias.addAll(Gasto.CATEGORIAS)

        val categoryAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, categorias)
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerCategoria.adapter = categoryAdapter

        binding.spinnerCategoria.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedCategory = categorias[position]
                filterAndDisplayGastos()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun setupClickListeners() {
        binding.fabAddGasto.setOnClickListener {
            startActivity(Intent(this, AddGastoActivity::class.java))
        }
    }

    private fun displayUserInfo() {
        val user = auth.currentUser
        val displayName = user?.displayName ?: user?.email?.substringBefore("@") ?: "Usuario"
        binding.tvWelcome.text = "Hola, $displayName"
    }

    /**
     * Carga TODOS los gastos del usuario (consulta simple sin índice)
     * Luego filtra localmente por mes y categoría
     */
    private fun loadAllGastos() {
        showLoading(true)

        val userId = auth.currentUser?.uid
        if (userId == null) {
            showLoading(false)
            Log.e(TAG, "No hay usuario autenticado")
            return
        }

        Log.d(TAG, "Cargando gastos para userId: $userId")

        // Consulta SIMPLE - solo filtra por userId (no requiere índice compuesto)
        firestore.collection("gastos")
            .whereEqualTo("userId", userId)
            .get()
            .addOnSuccessListener { documents ->
                allGastosList.clear()

                Log.d(TAG, "Documentos encontrados: ${documents.size()}")

                for (document in documents) {
                    try {
                        val gasto = Gasto(
                            id = document.id,
                            userId = document.getString("userId") ?: "",
                            nombre = document.getString("nombre") ?: "",
                            monto = document.getDouble("monto") ?: 0.0,
                            categoria = document.getString("categoria") ?: "",
                            fecha = document.getLong("fecha") ?: 0L,
                            descripcion = document.getString("descripcion") ?: ""
                        )
                        allGastosList.add(gasto)
                        Log.d(TAG, "Gasto cargado: ${gasto.nombre} - ${gasto.monto}")
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parseando documento: ${document.id}", e)
                    }
                }

                // Ordenar por fecha descendente (más recientes primero)
                allGastosList.sortByDescending { it.fecha }

                Log.d(TAG, "Total gastos cargados: ${allGastosList.size}")

                // Filtrar y mostrar
                filterAndDisplayGastos()
                showLoading(false)
            }
            .addOnFailureListener { e ->
                showLoading(false)
                Log.e(TAG, "Error cargando gastos", e)
                Toast.makeText(this, "Error al cargar gastos: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    /**
     * Filtra los gastos localmente por mes y categoría
     */
    private fun filterAndDisplayGastos() {
        filteredGastosList.clear()

        // Calcular rango de fechas del mes seleccionado
        val calendar = Calendar.getInstance()
        calendar.set(selectedYear, selectedMonth, 1, 0, 0, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfMonth = calendar.timeInMillis

        calendar.set(Calendar.DAY_OF_MONTH, calendar.getActualMaximum(Calendar.DAY_OF_MONTH))
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        val endOfMonth = calendar.timeInMillis

        Log.d(TAG, "Filtrando: Mes=$selectedMonth, Categoría=$selectedCategory")
        Log.d(TAG, "Rango: $startOfMonth - $endOfMonth")

        for (gasto in allGastosList) {
            // Filtrar por fecha (mes seleccionado)
            val dentroDelMes = gasto.fecha in startOfMonth..endOfMonth

            // Filtrar por categoría
            val categoriaCoincide = selectedCategory == "Todas" || gasto.categoria == selectedCategory

            if (dentroDelMes && categoriaCoincide) {
                filteredGastosList.add(gasto)
            }
        }

        Log.d(TAG, "Gastos después de filtrar: ${filteredGastosList.size}")

        // Actualizar UI
        adapter.notifyDataSetChanged()
        updateTotalMensual()
        updateEmptyState()
    }

    private fun updateTotalMensual() {
        val total = filteredGastosList.sumOf { it.monto }
        val formato = NumberFormat.getCurrencyInstance(Locale.US)
        binding.tvTotalMensual.text = "Total: ${formato.format(total)}"
    }

    private fun updateEmptyState() {
        if (filteredGastosList.isEmpty()) {
            binding.layoutEmpty.visibility = View.VISIBLE
            binding.recyclerViewGastos.visibility = View.GONE
        } else {
            binding.layoutEmpty.visibility = View.GONE
            binding.recyclerViewGastos.visibility = View.VISIBLE
        }
    }

    private fun confirmDeleteGasto(gasto: Gasto) {
        AlertDialog.Builder(this)
            .setTitle("Eliminar gasto")
            .setMessage("¿Estás seguro de eliminar '${gasto.nombre}'?")
            .setPositiveButton("Eliminar") { _, _ ->
                deleteGasto(gasto)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun deleteGasto(gasto: Gasto) {
        showLoading(true)

        firestore.collection("gastos")
            .document(gasto.id)
            .delete()
            .addOnSuccessListener {
                Log.d(TAG, "Gasto eliminado: ${gasto.id}")
                Toast.makeText(this, "Gasto eliminado", Toast.LENGTH_SHORT).show()
                // Recargar todos los gastos
                loadAllGastos()
            }
            .addOnFailureListener { e ->
                showLoading(false)
                Log.e(TAG, "Error eliminando gasto", e)
                Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun showGastoDetails(gasto: Gasto) {
        val mensaje = buildString {
            append("📝 Nombre: ${gasto.nombre}\n\n")
            append("💵 Monto: ${gasto.getMontoFormateado()}\n\n")
            append("📁 Categoría: ${gasto.categoria}\n\n")
            append("📅 Fecha: ${gasto.getFechaFormateada()}")
            if (gasto.descripcion.isNotEmpty()) {
                append("\n\n📋 Descripción: ${gasto.descripcion}")
            }
        }

        AlertDialog.Builder(this)
            .setTitle("Detalle del Gasto")
            .setMessage(mensaje)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun signOut() {
        AlertDialog.Builder(this)
            .setTitle("Cerrar sesión")
            .setMessage("¿Deseas cerrar sesión?")
            .setPositiveButton("Sí") { _, _ ->
                auth.signOut()
                navigateToLogin()
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun navigateToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_refresh -> {
                loadAllGastos()
                true
            }
            R.id.action_logout -> {
                signOut()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}