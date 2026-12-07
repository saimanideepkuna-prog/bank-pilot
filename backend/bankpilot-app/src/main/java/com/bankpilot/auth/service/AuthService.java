package com.bankpilot.auth.service;

import com.bankpilot.auth.dto.AuthResponse;
import com.bankpilot.auth.dto.LoginRequest;
import com.bankpilot.auth.dto.SignUpRequest;
import com.bankpilot.auth.dto.UserResponse;

public interface AuthService {

    AuthResponse signUp(SignUpRequest request);

    AuthResponse logIn(LoginRequest request);

    UserResponse resolveApiKey(String apiKey);
}
