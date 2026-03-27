package com.example.tareano3

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/**
 * Adaptador del RecyclerView para mostrar la lista de tareas.
 * Cada elemento tiene botones de editar y eliminar.
 * El color del estado cambia según sea: pendiente, en_progreso o completada.
 */
class TareasAdapter(
    private val tareas: MutableList<Tarea>,
    private val onEditar: (Tarea) -> Unit,
    private val onEliminar: (Tarea) -> Unit
) : RecyclerView.Adapter<TareasAdapter.TareaViewHolder>() {

    /** ViewHolder: referencia a las vistas de cada elemento de la lista. */
    class TareaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvTitulo:      TextView     = itemView.findViewById(R.id.tvItemTitulo)
        val tvDescripcion: TextView     = itemView.findViewById(R.id.tvItemDescripcion)
        val tvEstado:      TextView     = itemView.findViewById(R.id.tvItemEstado)
        val btnEditar:     ImageButton  = itemView.findViewById(R.id.btnEditarTarea)
        val btnEliminar:   ImageButton  = itemView.findViewById(R.id.btnEliminarTarea)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TareaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_tarea, parent, false)
        return TareaViewHolder(view)
    }

    override fun onBindViewHolder(holder: TareaViewHolder, position: Int) {
        val tarea = tareas[position]

        holder.tvTitulo.text      = tarea.titulo
        holder.tvDescripcion.text = tarea.descripcion.ifEmpty { "Sin descripción" }
        holder.tvEstado.text      = formatearEstado(tarea.estado)

        // Cambiar el color de fondo de la etiqueta según el estado
        val colorFondo = when (tarea.estado) {
            "pendiente"   -> Color.parseColor("#FF9800")  // naranja
            "en_progreso" -> Color.parseColor("#2196F3")  // azul
            "completada"  -> Color.parseColor("#4CAF50")  // verde
            else          -> Color.parseColor("#9C27B0")  // morado por defecto
        }
        holder.tvEstado.setBackgroundColor(colorFondo)

        holder.btnEditar.setOnClickListener   { onEditar(tarea)   }
        holder.btnEliminar.setOnClickListener { onEliminar(tarea) }
    }

    override fun getItemCount(): Int = tareas.size

    /** Reemplaza la lista completa y notifica al RecyclerView. */
    fun actualizarLista(nuevasTareas: List<Tarea>) {
        tareas.clear()
        tareas.addAll(nuevasTareas)
        notifyDataSetChanged()
    }

    /** Convierte el valor de estado de la API a texto legible. */
    private fun formatearEstado(estado: String): String = when (estado) {
        "pendiente"   -> "Pendiente"
        "en_progreso" -> "En Progreso"
        "completada"  -> "Completada"
        else          -> estado
    }
}
