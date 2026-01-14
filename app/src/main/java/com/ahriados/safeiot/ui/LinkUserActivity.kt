package com.ahriados.safeiot.ui

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.ahriados.safeiot.R
import com.ahriados.safeiot.services.RetrofitService
import com.ahriados.safeiot.services.api.PatientObserverService
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

class LinkUserActivity : AppCompatActivity() {

    private lateinit var currentUserType: String // "patient" ou "observer"
    private lateinit var currentUserId: String
    private var foundUserId: String? = null
    private lateinit var apiService: PatientObserverService

    private lateinit var etSearchEmail: TextInputEditText
    private lateinit var cardResult: MaterialCardView
    private lateinit var tvFoundName: TextView
    private lateinit var btnConfirmLink: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_link_user)

        currentUserType = intent.getStringExtra("USER_TYPE") ?: "PACIENTE"
        currentUserId = intent.getStringExtra("USER_ID") ?: ""
        apiService = RetrofitService.createService(PatientObserverService::class.java)

        setupUI()

        findViewById<Button>(R.id.btn_search).setOnClickListener {
            val email = etSearchEmail.text.toString().trim()
            if (email.isNotEmpty()) performSearch(email)
        }

        btnConfirmLink.setOnClickListener { confirmLink() }
    }

    private fun setupUI() {
        etSearchEmail = findViewById(R.id.et_search_email)
        cardResult = findViewById(R.id.card_result)
        tvFoundName = findViewById(R.id.tv_found_name)
        btnConfirmLink = findViewById(R.id.btn_confirm_link)

        val title = findViewById<TextView>(R.id.tv_link_title)
        if (currentUserType == "PACIENTE") {
            title.text = "Adicionar Observador"
            etSearchEmail.hint = "E-mail do Observador"
        } else {
            title.text = "Adicionar Paciente"
            etSearchEmail.hint = "E-mail do Paciente"
        }
    }

    private fun performSearch(email: String) {
        val targetToFind = if (currentUserType == "PACIENTE") "observer" else "patient"

        lifecycleScope.launch {
            try {
                val response = apiService.searchUser(email, targetToFind)
                if (response.isSuccessful && response.body() != null) {
                    val user = response.body()!!
                    foundUserId = user.id
                    tvFoundName.text = user.name
                    cardResult.visibility = View.VISIBLE
                } else {
                    cardResult.visibility = View.GONE
                    Toast.makeText(this@LinkUserActivity, "Usuário não encontrado.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@LinkUserActivity, "Erro na busca.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun confirmLink() {
        val targetId = foundUserId ?: return

        val (obsId, patId) = if (currentUserType == "PACIENTE") {
            Pair(targetId, currentUserId)
        } else {
            Pair(currentUserId, targetId)
        }

        lifecycleScope.launch {
            try {
                val response = apiService.linkUsers(obsId, patId)
                if (response.isSuccessful) {
                    Toast.makeText(this@LinkUserActivity, "Vínculo realizado com sucesso!", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    Toast.makeText(this@LinkUserActivity, "Erro ao vincular.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@LinkUserActivity, "Erro de conexão.", Toast.LENGTH_SHORT).show()
            }
        }
    }
}