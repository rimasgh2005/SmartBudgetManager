package com.example.smartbudget;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

/**
 * Launcher screen: sign in / create account with Firebase Authentication (email + password).
 * "Continue as guest" lets the user use the app without an account.
 */
public class LoginActivity extends AppCompatActivity {

    private EditText etName, etEmail, etPassword;
    private View pbLogin, btnLogin, btnRegister, btnGuest;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        etName = findViewById(R.id.etLoginName);
        etEmail = findViewById(R.id.etLoginEmail);
        etPassword = findViewById(R.id.etLoginPassword);
        pbLogin = findViewById(R.id.pbLogin);
        btnLogin = findViewById(R.id.btnLogin);
        btnRegister = findViewById(R.id.btnRegister);
        btnGuest = findViewById(R.id.btnGuest);

        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                signIn();
            }
        });
        btnRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                register();
            }
        });
        btnGuest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openHome();
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // A user who is already signed in goes directly to the home screen
        if (AuthHelper.currentUser(this) != null) {
            openHome();
        }
    }

    private boolean validate(boolean needName) {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (needName && etName.getText().toString().trim().isEmpty()) {
            etName.setError(getString(R.string.err_required));
            return false;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError(getString(R.string.err_email));
            return false;
        }
        if (password.length() < 6) {
            etPassword.setError(getString(R.string.err_password));
            return false;
        }
        return true;
    }

    private void signIn() {
        if (!validate(false)) {
            return;
        }
        FirebaseAuth auth = AuthHelper.auth(this);
        if (auth == null) {
            Toast.makeText(this, R.string.firebase_missing, Toast.LENGTH_LONG).show();
            return;
        }
        setLoading(true);
        auth.signInWithEmailAndPassword(etEmail.getText().toString().trim(),
                        etPassword.getText().toString())
                .addOnCompleteListener(this, new OnCompleteListener<AuthResult>() {
                    @Override
                    public void onComplete(Task<AuthResult> task) {
                        setLoading(false);
                        if (task.isSuccessful()) {
                            Toast.makeText(LoginActivity.this, R.string.toast_login_ok,
                                    Toast.LENGTH_SHORT).show();
                            openHome();
                        } else {
                            showError(task);
                        }
                    }
                });
    }

    private void register() {
        if (!validate(true)) {
            return;
        }
        FirebaseAuth auth = AuthHelper.auth(this);
        if (auth == null) {
            Toast.makeText(this, R.string.firebase_missing, Toast.LENGTH_LONG).show();
            return;
        }
        final String name = etName.getText().toString().trim();
        setLoading(true);
        auth.createUserWithEmailAndPassword(etEmail.getText().toString().trim(),
                        etPassword.getText().toString())
                .addOnCompleteListener(this, new OnCompleteListener<AuthResult>() {
                    @Override
                    public void onComplete(Task<AuthResult> task) {
                        if (!task.isSuccessful()) {
                            setLoading(false);
                            showError(task);
                            return;
                        }
                        // Save the display name in the user profile, then open the app
                        FirebaseUser user = task.getResult().getUser();
                        if (user == null) {
                            setLoading(false);
                            openHome();
                            return;
                        }
                        UserProfileChangeRequest update = new UserProfileChangeRequest.Builder()
                                .setDisplayName(name).build();
                        user.updateProfile(update).addOnCompleteListener(new OnCompleteListener<Void>() {
                            @Override
                            public void onComplete(Task<Void> profileTask) {
                                setLoading(false);
                                Toast.makeText(LoginActivity.this, R.string.toast_register_ok,
                                        Toast.LENGTH_SHORT).show();
                                openHome();
                            }
                        });
                    }
                });
    }

    private void showError(Task<AuthResult> task) {
        String message = getString(R.string.auth_failed);
        if (task.getException() != null && task.getException().getLocalizedMessage() != null) {
            message = task.getException().getLocalizedMessage();
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void setLoading(boolean loading) {
        pbLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        btnRegister.setEnabled(!loading);
        btnGuest.setEnabled(!loading);
    }

    private void openHome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
