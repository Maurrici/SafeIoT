package com.ahriados.safeiot.ui

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.ahriados.safeiot.R
import com.ahriados.safeiot.models.FallDataResponse
import com.ahriados.safeiot.models.FallRegisterResponse
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import java.text.SimpleDateFormat
import java.util.Locale

class FallDetailActivity : AppCompatActivity() {

    private val TAG = "FallDetailActivity"

    private lateinit var fallDetails: FallRegisterResponse

    private lateinit var tvDetailPatientName: TextView
    private lateinit var tvDetailDate: TextView
    private lateinit var tvDetailStatus: TextView
    private lateinit var chartAcceleration: LineChart
    private lateinit var chartGyroscope: LineChart
    private lateinit var progressBarDetail: ProgressBar

    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
    private val displayDateFormat = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm:ss", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fall_detail)

        tvDetailPatientName = findViewById(R.id.tv_detail_patient_name)
        tvDetailDate = findViewById(R.id.tv_detail_date)
        tvDetailStatus = findViewById(R.id.tv_detail_status)
        chartAcceleration = findViewById(R.id.chart_acceleration)
        chartGyroscope = findViewById(R.id.chart_gyroscope)
        progressBarDetail = findViewById(R.id.progress_bar_detail)

        fallDetails = intent.getParcelableExtra("FALL_REGISTER_DETAIL")
            ?: run {
                Toast.makeText(this, "Detalhes do registro não fornecidos.", Toast.LENGTH_LONG).show()
                finish()
                return
            }

        displayFallDetails(fallDetails)
    }

    private fun displayFallDetails(details: FallRegisterResponse) {
        progressBarDetail.visibility = View.GONE

        tvDetailPatientName.text = "Paciente: ${details.patient.name}"

        val dateString = details.date.substringBefore(".")
        val formattedDate = try {
            displayDateFormat.format(isoDateFormat.parse(dateString.replace("Z", ""))!!)
        } catch (e: Exception) {
            "Data inválida"
        }
        tvDetailDate.text = "Data: $formattedDate"

        val statusText = if (details.isFall) "CONFIRMADO" else "EM ANÁLISE"
        tvDetailStatus.text = "Status: $statusText"

        if (details.dataPoints.isNotEmpty()) {
            setupChart(chartAcceleration, details.dataPoints, ::createAccelerationDatasets, "Aceleração (g/s²)")
            setupChart(chartGyroscope, details.dataPoints, ::createGyroscopeDatasets, "Giroscópio (rad/s)")
        } else {
            Toast.makeText(this, "Nenhum ponto de dados encontrado para o gráfico.", Toast.LENGTH_LONG).show()
        }
    }

    private fun setupChart(
        chart: LineChart,
        dataPoints: List<FallDataResponse>,
        datasetCreator: (List<FallDataResponse>) -> List<LineDataSet>,
        descriptionText: String
    ) {
        val datasets = datasetCreator(dataPoints)
        val lineData = LineData(datasets)

        chart.apply {
            data = lineData
            description.text = descriptionText
            description.textSize = 12f
            description.xOffset = 10f

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                granularity = 10f
            }
            axisLeft.setDrawGridLines(true)
            axisRight.isEnabled = false

            legend.apply {
                verticalAlignment = Legend.LegendVerticalAlignment.TOP
                horizontalAlignment = Legend.LegendHorizontalAlignment.LEFT
                orientation = Legend.LegendOrientation.HORIZONTAL
                setDrawInside(false)
            }

            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(true)
            setPinchZoom(true)
            animateX(500)
            invalidate()
        }
    }

    private fun createAccelerationDatasets(dataPoints: List<FallDataResponse>): List<LineDataSet> {
        val entriesAx = ArrayList<Entry>()
        val entriesAy = ArrayList<Entry>()
        val entriesAz = ArrayList<Entry>()

        dataPoints.forEachIndexed { index, data ->
            val x = index.toFloat()
            entriesAx.add(Entry(x, data.ax))
            entriesAy.add(Entry(x, data.ay))
            entriesAz.add(Entry(x, data.az))
        }

        val dataSetAx = LineDataSet(entriesAx, "Eixo X (ax)").apply { color = Color.RED; setDrawCircles(false) }
        val dataSetAy = LineDataSet(entriesAy, "Eixo Y (ay)").apply { color = Color.GREEN; setDrawCircles(false) }
        val dataSetAz = LineDataSet(entriesAz, "Eixo Z (az)").apply { color = Color.BLUE; setDrawCircles(false) }

        return listOf(dataSetAx, dataSetAy, dataSetAz)
    }

    private fun createGyroscopeDatasets(dataPoints: List<FallDataResponse>): List<LineDataSet> {
        val entriesGx = ArrayList<Entry>()
        val entriesGy = ArrayList<Entry>()
        val entriesGz = ArrayList<Entry>()

        dataPoints.forEachIndexed { index, data ->
            val x = index.toFloat()
            entriesGx.add(Entry(x, data.gx))
            entriesGy.add(Entry(x, data.gy))
            entriesGz.add(Entry(x, data.gz))
        }

        val dataSetGx = LineDataSet(entriesGx, "Eixo X (gx)").apply { color = Color.parseColor("#FFA500"); setDrawCircles(false) }
        val dataSetGy = LineDataSet(entriesGy, "Eixo Y (gy)").apply { color = Color.parseColor("#800080"); setDrawCircles(false) }
        val dataSetGz = LineDataSet(entriesGz, "Eixo Z (gz)").apply { color = Color.parseColor("#00FFFF"); setDrawCircles(false) }

        return listOf(dataSetGx, dataSetGy, dataSetGz)
    }
}