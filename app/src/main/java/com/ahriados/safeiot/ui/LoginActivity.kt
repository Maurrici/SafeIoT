package com.ahriados.safeiot.ui

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.ahriados.safeiot.R
import com.ahriados.safeiot.data.LoginRequest
import com.ahriados.safeiot.data.ObserverResponse
import com.ahriados.safeiot.data.PatientResponse
import com.ahriados.safeiot.database.LocalDataBase
import com.ahriados.safeiot.models.User
import com.ahriados.safeiot.services.RetrofitService
import com.ahriados.safeiot.services.api.AuthService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoginActivity : AppCompatActivity() {

    private val TAG = "LoginActivity"

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private lateinit var authService: AuthService

    private lateinit var rgProfileSelector: RadioGroup
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var btnRegister: Button
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        authService = RetrofitService.createService(AuthService::class.java)

        rgProfileSelector = findViewById(R.id.rg_profile_selector)
        etEmail = findViewById(R.id.et_email)
        etPassword = findViewById(R.id.et_password)
        btnLogin = findViewById(R.id.btn_login)
        progressBar = findViewById(R.id.progress_bar)
        btnRegister = findViewById(R.id.registerBtn)

        btnLogin.setOnClickListener {
            performLogin()
        }

        btnRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun getSelectedProfile(): String {
        return when (rgProfileSelector.checkedRadioButtonId) {
            R.id.rb_patient -> "PACIENTE"
            R.id.rb_observer -> "OBSERVADOR"
            else -> throw IllegalStateException("Nenhum perfil selecionado.")
        }
    }

    private fun performLogin() {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString().trim()
        val profileType = getSelectedProfile()

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "E-mail e senha são obrigatórios.", Toast.LENGTH_SHORT).show()
            return
        }

        progressBar.visibility = View.VISIBLE
        btnLogin.isEnabled = false

        val request = LoginRequest(email, password)

        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    when (profileType) {
                        "PACIENTE" -> authService.loginPatient(request)
                        "OBSERVADOR" -> authService.loginObserver(request)
                        else -> throw IllegalArgumentException("Perfil inválido.")
                    }
                }

                handleLoginSuccess(result, profileType)

            } catch (e: Exception) {
                handleLoginFailure(e)
            } finally {
                progressBar.visibility = View.GONE
                btnLogin.isEnabled = true
            }
        }
    }

    private fun handleLoginSuccess(result: Any, profileType: String) {
        val user: User
        val dao = LocalDataBase.getDatabase(this).userDao()
        val userId: String
        val successMessage: String

        when (result) {
            is PatientResponse -> {
                userId = result.id
                successMessage = "Paciente ${result.name} logado!"
                user = User(
                    uuid = result.id,
                    name = result.name,
                    email = result.email,
                    profileType = "PACIENTE",
                    associatedIds = result.observerIds
                )
            }
            is ObserverResponse -> {
                userId = result.id
                successMessage = "Observador ${result.name} logado!"
                user = User(
                    uuid = result.id,
                    name = result.name,
                    email = result.email,
                    profileType = "OBSERVADOR",
                    associatedIds = result.patientIds
                )
            }
            else -> return
        }

        scope.launch(Dispatchers.IO) {
            dao.deleteAll()
            dao.insertUser(user)
            Log.i(TAG, "Usuário e IDs associados salvos no banco local.")
        }

        Toast.makeText(this@LoginActivity, successMessage, Toast.LENGTH_SHORT).show()
        Log.i(TAG, "$profileType logado com sucesso. ID: $userId")

        val intent = Intent(this, DashboardActivity::class.java)
        startActivity(intent)
    }

    private fun handleLoginFailure(e: Exception) {
        Log.e(TAG, "Falha na Autenticação.", e)
        val message = when (e) {
            is retrofit2.HttpException -> "Erro HTTP: ${e.code()}. Verifique credenciais."
            else -> "Erro de comunicação: ${e.message}"
        }
        Toast.makeText(this@LoginActivity, message, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}