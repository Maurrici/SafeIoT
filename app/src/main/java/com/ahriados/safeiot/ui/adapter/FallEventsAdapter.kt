package com.ahriados.safeiot.ui.dashboard

import android.content.Context
import android.graphics.Color
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ahriados.safeiot.R
import com.ahriados.safeiot.models.FallRegisterResponse
import java.text.SimpleDateFormat
import java.util.Locale

private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
private val displayDateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())

class FallEventsAdapter(
    private val context: Context,
    private val profileType: String,
    private val listener: (FallRegisterResponse) -> Unit
) : RecyclerView.Adapter<FallEventsAdapter.FallViewHolder>() {

    private var events: List<FallRegisterResponse> = emptyList()

    fun submitList(newEvents: List<FallRegisterResponse>) {
        events = newEvents.sortedByDescending { it.date }
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FallViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_fall_event, parent, false)
        return FallViewHolder(view)
    }

    override fun onBindViewHolder(holder: FallViewHolder, position: Int) {
        holder.bind(events[position], listener)
    }

    override fun getItemCount(): Int = events.size

    private fun formatEventDate(dateString: String): String {
        return try {
            val datePart = dateString.substringBefore(".")
            val date = isoDateFormat.parse(datePart.replace("Z", ""))
            "Ocorrência: ${displayDateFormat.format(date!!)}"
        } catch (e: Exception) {
            Log.e("Adapter", "Erro ao formatar data: $dateString", e)
            "Ocorrência: Data inválida"
        }
    }

    inner class FallViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvPatientName: TextView = itemView.findViewById(R.id.tv_patient_name)
        private val tvEventDate: TextView = itemView.findViewById(R.id.tv_event_date)
        private val tvStatus: TextView = itemView.findViewById(R.id.tv_status)

        fun bind(event: FallRegisterResponse, clickListener: (FallRegisterResponse) -> Unit) {

            val displayPatientName = if (profileType == "PACIENTE") {
                "Você"
            } else {
                event.patient.name
            }

            tvPatientName.text = "Paciente: $displayPatientName"

            tvEventDate.text = formatEventDate(event.date)

            tvStatus.apply {
                if (event.isFall) {
                    text = "CONFIRMADO"
                    setBackgroundColor(Color.parseColor("#FF4500"))
                } else {
                    text = "EM ANÁLISE"
                    setBackgroundColor(Color.parseColor("#00BFFF"))
                }
            }

            itemView.setOnClickListener { clickListener(event) }
        }
    }
}