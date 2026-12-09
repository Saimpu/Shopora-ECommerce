import api from './client';

// Exchange Google OAuth2 login code
export const exchangeOAuth2CodeAPI = async (code) => {

    const response = await api.post(
        '/oauth2/exchange',
        { code },
        {
            ...(import.meta.env.PROD
                ? { baseURL: window.location.origin }
                : {}),
            withCredentials: true,
            skipAuth: true
        }
    );

    return response.data;
};

// Login
export const loginAPI = async (body) => {
    const response = await api.post('/api/auth/login', body);

    return response.data;
};

// Register
export const registerAPI = async (body) => {
    const response = await api.post('/api/auth/register', body);

    return response.data;
};

// Verify email
export const verifyAPI = async (body) => {
    const response = await api.post('/api/auth/verify', body);

    return response.data;
};

// Change password
export const changePasswordAPI = async (body) => {
    const response = await api.post('/api/auth/change-password', body);

    return response.data;
};

// Forgot password
export const forgotPasswordAPI = async (body) => {
    const response = await api.post('/api/auth/forgot-password', body);

    return response.data;
};

// Reset password
export const resetPasswordAPI = async (body) => {
    const response = await api.post('/api/auth/reset-password', body);

    return response.data;
};