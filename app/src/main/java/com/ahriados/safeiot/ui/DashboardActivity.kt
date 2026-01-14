package com.ahriados.safeiot.ui

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.ahriados.safeiot.R
import com.ahriados.safeiot.database.LocalDataBase
import com.ahriados.safeiot.models.FallRegisterResponse
import com.ahriados.safeiot.repository.FallRepository
import com.ahriados.safeiot.services.RetrofitService
import com.ahriados.safeiot.services.api.FallService
import com.ahriados.safeiot.ui.MainActivity
import com.ahriados.safeiot.ui.dashboard.FallEventsAdapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DashboardActivity : AppCompatActivity() {

    private val TAG = "DashboardActivity"
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    lateinit var userId: String
    lateinit var profileType: String
    private var associatedPatientIds: List<String> = emptyList()

    private lateinit var fallRepository: FallRepository
    private lateinit var eventsAdapter: FallEventsAdapter

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmptyState: TextView
    private lateinit var tvHeaderTitle: TextView
    private lateinit var btnAddObserver: Button
    private lateinit var btnConnectDevice: Button
    private lateinit var btnAddPatient: Button
    private lateinit var llDashboardActions: LinearLayout
    private lateinit var swipeRefreshLayout: SwipeRefreshLayout


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        userId = intent.getStringExtra("USER_ID") ?: "DEFAULT_USER_ID"
        profileType = intent.getStringExtra("PROFILE_TYPE") ?: "PACIENTE"
        associatedPatientIds = intent.getStringArrayListExtra("PATIENT_IDS") ?: emptyList()

        recyclerView = findViewById(R.id.rv_fall_events)
        progressBar = findViewById(R.id.progress_bar)
        tvEmptyState = findViewById(R.id.tv_empty_state)
        tvHeaderTitle = findViewById(R.id.tv_header_title)
        btnAddObserver = findViewById(R.id.btn_add_observer)
        btnConnectDevice = findViewById(R.id.btn_connect_device)
        btnAddPatient = findViewById(R.id.btn_add_patient)
        llDashboardActions = findViewById(R.id.ll_dashboard_actions)

        val fallService = RetrofitService.createService(FallService::class.java)
        fallRepository = FallRepository(fallService)

        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout)

        swipeRefreshLayout.setColorSchemeResources(
            R.color.main,
            R.color.white
        )

        swipeRefreshLayout.setOnRefreshListener {
            loadFallEvents()
        }

        loadUserDataFromDatabase()
    }

    private fun loadUserDataFromDatabase() {
        progressBar.visibility = View.VISIBLE

        scope.launch {
            val userDao = LocalDataBase.getDatabase(this@DashboardActivity).userDao()

            val user = withContext(Dispatchers.IO) {
                userDao.getAnyUser()
            }

            withContext(Dispatchers.Main) {
                progressBar.visibility = View.GONE

                if (user != null) {
                    userId = user.uuid
                    profileType = user.profileType
                    associatedPatientIds = user.associatedIds

                    setupDashboard()
                } else {
                    Toast.makeText(this@DashboardActivity, "Sessão expirada. Faça login novamente.", Toast.LENGTH_LONG).show()
                    val intent = Intent(this@DashboardActivity, LoginActivity::class.java)
                    startActivity(intent)
                    finish()
                }
            }
        }
    }

    private fun setupDashboard() {
        eventsAdapter = FallEventsAdapter(this, profileType) { event ->
            handleEventClick(event)
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = eventsAdapter

        setupHeader()
        setupButtons()
        loadFallEvents()
    }

    private fun loadFallEvents() {
        progressBar.visibility = View.VISIBLE
        tvEmptyState.visibility = View.GONE

        scope.launch {
            try {
                val events: List<FallRegisterResponse> = withContext(Dispatchers.IO) {
                    fallRepository.getFallEvents(userId, profileType, associatedPatientIds)
                }

                withContext(Dispatchers.Main) {
                    eventsAdapter.submitList(events)
                    if (events.isEmpty()) {
                        tvEmptyState.visibility = View.VISIBLE
                    } else {
                        tvEmptyState.visibility = View.GONE
                    }
                }

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao carregar eventos de queda", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@DashboardActivity, "Erro ao carregar dados.", Toast.LENGTH_LONG).show()
                }
            } finally {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    swipeRefreshLayout.isRefreshing = false
                }
            }
        }
    }

    private fun handleEventClick(event: FallRegisterResponse) {
        val intent = Intent(this, FallDetailActivity::class.java).apply {
            putExtra("FALL_REGISTER_DETAIL", event)
        }
        startActivity(intent)
    }

    private fun setupHeader() {
        if (profileType == "OBSERVADOR") {
            tvHeaderTitle.text = "Eventos de Queda (Meus Pacientes)"
        } else {
            tvHeaderTitle.text = "Meus Eventos de Queda"
        }
    }

    private fun setupButtons() {
        if (profileType == "PACIENTE") {
            btnAddObserver.visibility = View.VISIBLE
            btnConnectDevice.visibility = View.VISIBLE
            btnAddPatient.visibility = View.GONE

            btnAddObserver.setOnClickListener {
                val intent = Intent(this, LinkUserActivity::class.java)

                intent.putExtra("USER_TYPE", profileType)
                intent.putExtra("USER_ID", userId)

                startActivity(intent)
            }

            btnConnectDevice.setOnClickListener {
                val intent = Intent(this, MainActivity::class.java)
                startActivity(intent)
            }

        } else if (profileType == "OBSERVADOR") {
            btnAddObserver.visibility = View.GONE
            btnConnectDevice.visibility = View.GONE
            btnAddPatient.visibility = View.VISIBLE

            btnAddPatient.setOnClickListener {
                val intent = Intent(this, LinkUserActivity::class.java)

                intent.putExtra("USER_TYPE", profileType)
                intent.putExtra("USER_ID", userId)

                startActivity(intent)
            }
        } else {
            llDashboardActions.visibility = View.GONE
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}