import axios from 'axios';
import { CUSTOMER_MESSAGES, mapApiErrorToMessage } from '../utils/messages';

export const TOKEN_STORAGE_KEY = 'banking_jwt_token';
export const USER_STORAGE_KEY = 'banking_user';
export const AUTH_EXPIRED_EVENT = 'banking:auth-expired';

const api = axios.create({
  baseURL: 'http://localhost:8080',
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Attach Bearer JWT automatically to all outgoing requests
api.interceptors.request.use(
  (config) => {
    const token = sessionStorage.getItem(TOKEN_STORAGE_KEY);
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Normalize API errors and handle expired/invalid JWTs (401)
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const requestUrl = error.config?.url || '';

    // If a protected endpoint returns 401, clear session and notify AuthContext
    if (status === 401 && !requestUrl.includes('/auth/login')) {
      sessionStorage.removeItem(TOKEN_STORAGE_KEY);
      sessionStorage.removeItem(USER_STORAGE_KEY);
      window.dispatchEvent(
        new CustomEvent(AUTH_EXPIRED_EVENT, {
          detail: CUSTOMER_MESSAGES.SESSION_EXPIRED,
        })
      );
    }

    error.userMessage = mapApiErrorToMessage(error);

    return Promise.reject(error);
  }
);

export default api;
