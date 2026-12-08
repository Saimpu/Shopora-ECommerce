import axios from 'axios';
import { API_BASE_URL } from './constant';
import { getToken, logOut } from '../utils/jwt-helper';

const statusMessages = {
    400: 'Please check the information and try again.',
    401: 'Your session has expired. Please sign in again.',
    403: 'You do not have permission to do that.',
    404: 'The requested item could not be found.',
    409: 'This action conflicts with the current order or account state.',
    500: 'The server could not complete the request. Please try again later.'
};

export const getApiErrorMessage = (error, fallback = 'Something went wrong. Please try again.') => {
    const responseMessage = error?.response?.data?.message ?? error?.response?.data?.detail;
    if (typeof responseMessage === 'string' && responseMessage.trim()) return responseMessage;
    if (error?.response?.status && statusMessages[error.response.status]) return statusMessages[error.response.status];
    if (!error?.response && error?.request) return 'Unable to connect to ShopEase. Check your connection and try again.';
    return error?.message || fallback;
};

const api = axios.create({
    baseURL: API_BASE_URL,
    timeout: 20000,
    headers: { Accept: 'application/json' }
});

api.interceptors.request.use(config => {
    if (config.skipAuth) {
        if (config.headers?.Authorization) delete config.headers.Authorization;
        return config;
    }

    const token = getToken();
    if (token) config.headers.Authorization = `Bearer ${token}`;
    else if (config.headers?.Authorization) delete config.headers.Authorization;
    return config;
});

api.interceptors.response.use(
    response => response,
    error => {
        if (error?.response?.status === 401 && getToken() && !error?.config?.skipAuth) {
            logOut();
            if (typeof window !== 'undefined') window.dispatchEvent(new Event('shopease:auth-expired'));
        }
        error.userMessage = getApiErrorMessage(error);
        return Promise.reject(error);
    }
);

export default api;
