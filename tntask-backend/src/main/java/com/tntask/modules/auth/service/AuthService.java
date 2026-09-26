package com.tntask.modules.auth.service;

import com.tntask.modules.auth.dto.AuthResponse;
import com.tntask.modules.auth.dto.LoginRequest;
import com.tntask.modules.auth.dto.RefreshTokenRequest;
import com.tntask.modules.auth.dto.RegisterRequest;
import com.tntask.modules.auth.dto.UserResponse;

import java.util.UUID;

public interface AuthService {

    /**
     * Registers a new user account with default role USER and status ACTIVE.
     *
     * @param request the registration details
     * @return AuthResponse containing tokens and created user info
     */
    AuthResponse register(RegisterRequest request);

    /**
     * Authenticates a user with email and password.
     *
     * @param request the login credentials
     * @return AuthResponse containing tokens and user info
     */
    AuthResponse login(LoginRequest request);

    /**
     * Generates a new access token using a valid refresh token.
     *
     * @param request the refresh token request
     * @return AuthResponse containing renewed access token and user info
     */
    AuthResponse refreshToken(RefreshTokenRequest request);

    /**
     * Retrieves the profile of the currently authenticated user.
     *
     * @param userId the user's UUID
     * @return UserResponse
     */
    UserResponse getCurrentUser(UUID userId);

    /**
     * Authenticates or registers a user via Google OAuth2 ID Token.
     *
     * @param request the google login request containing idToken
     * @return AuthResponse containing tokens and user info
     */
    AuthResponse loginWithGoogle(com.tntask.modules.auth.dto.GoogleLoginRequest request);
}
