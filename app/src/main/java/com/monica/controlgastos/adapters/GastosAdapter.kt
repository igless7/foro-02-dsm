package com.monica.controlgastos.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.monica.controlgastos.databinding.ItemGastoBinding
import com.monica.controlgastos.models.Gasto

/**
 * Adapter para mostrar la lista de gastos en un RecyclerView
 */
class GastosAdapter(
    private val gastos: List<Gasto>,
    private val onDeleteClick: (Gasto) -> Unit,
    private val onItemClick: (Gasto) -> Unit
) : RecyclerView.Adapter<GastosAdapter.GastoViewHolder>() {

    /**
     * ViewHolder para cada item de gasto
     */
    inner class GastoViewHolder(
        private val binding: ItemGastoBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(gasto: Gasto) {
            binding.apply {
                // Mostrar emoji de categoría
                tvEmoji.text = Gasto.getCategoriaEmoji(gasto.categoria)

                // Información del gasto
                tvNombre.text = gasto.nombre
                tvCategoria.text = gasto.categoria
                tvMonto.text = gasto.getMontoFormateado()
                tvFecha.text = gasto.getFechaFormateada()

                // Click en todo el item para ver detalles
                root.setOnClickListener {
                    onItemClick(gasto)
                }

                // Click en el botón de eliminar
                btnDelete.setOnClickListener {
                    onDeleteClick(gasto)
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GastoViewHolder {
        val binding = ItemGastoBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return GastoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: GastoViewHolder, position: Int) {
        holder.bind(gastos[position])
    }

    override fun getItemCount(): Int = gastos.size
}