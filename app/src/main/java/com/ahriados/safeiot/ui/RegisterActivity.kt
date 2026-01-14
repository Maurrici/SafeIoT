package com.ahriados.safeiot.ui

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.ahriados.safeiot.R
import com.ahriados.safeiot.models.UserRegisterRequest
import com.ahriados.safeiot.services.RetrofitService
import com.ahriados.safeiot.services.api.AuthService
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RegisterActivity : AppCompatActivity() {

    private val TAG = "RegisterActivity"

    private lateinit var etName: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPhone: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var rgProfileType: RadioGroup
    private lateinit var btnRegister: Button
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        etName = findViewById(R.id.et_name)
        etEmail = findViewById(R.id.et_email)
        etPhone = findViewById(R.id.et_phone)
        etPassword = findViewById(R.id.et_password)
        rgProfileType = findViewById(R.id.rg_profile_type)
        btnRegister = findViewById(R.id.btn_register)
        progressBar = findViewById(R.id.progress_bar)

        btnRegister.setOnClickListener {
            performRegistration()
        }
    }

    private fun performRegistration() {
        val name = etName.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val phone = etPhone.text.toString().trim()
        val password = etPassword.text.toString().trim()

        if (name.length < 3) {
            etName.error = "Nome deve ter no mínimo 3 caracteres"
            return
        }
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "E-mail inválido"
            return
        }
        if (password.length < 6) {
            etPassword.error = "Senha deve ter no mínimo 6 caracteres"
            return
        }

        val request = UserRegisterRequest(
            name = name,
            email = email,
            password = password,
            phoneNumber = if (phone.isNotEmpty()) phone else null
        )

        val isPatient = findViewById<RadioButton>(R.id.rb_patient).isChecked

        setLoading(true)

        lifecycleScope.launch {
            try {
                val authService = RetrofitService.createService(AuthService::class.java)

                val success = withContext(Dispatchers.IO) {
                    if (isPatient) {
                        val response = authService.createPatient(request)
                        if (response.isSuccessful) {
                            Log.i(TAG, "Paciente criado: ${response.body()}")
                            true
                        } else {
                            Log.e(TAG, "Erro criando paciente: ${response.errorBody()?.string()}")
                            false
                        }
                    } else {
                        val response = authService.createObserver(request)
                        if (response.isSuccessful) {
                            Log.i(TAG, "Observador criado: ${response.body()}")
                            true
                        } else {
                            Log.e(TAG, "Erro criando observador: ${response.errorBody()?.string()}")
                            false
                        }
                    }
                }

                if (success) {
                    Toast.makeText(this@RegisterActivity, "Cadastro realizado com sucesso!", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    Toast.makeText(this@RegisterActivity, "Falha no cadastro. Verifique se o e-mail já existe.", Toast.LENGTH_LONG).show()
                }

            } catch (e: Exception) {
                Log.e(TAG, "Exceção de rede", e)
                Toast.makeText(this@RegisterActivity, "Erro de conexão: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(isLoading: Boolean) {
        if (isLoading) {
            btnRegister.visibility = View.INVISIBLE
            progressBar.visibility = View.VISIBLE
            etName.isEnabled = false
            etEmail.isEnabled = false
            etPassword.isEnabled = false
        } else {
            btnRegister.visibility = View.VISIBLE
            progressBar.visibility = View.GONE
            etName.isEnabled = true
            etEmail.isEnabled = true
            etPassword.isEnabled = true
        }
    }
}