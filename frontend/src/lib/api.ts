import axios from "axios";
import { getApiBaseURL } from "./config";

const isDev = import.meta.env.DEV;

const apiBaseURL = getApiBaseURL();

export const api = axios.create({
  baseURL: apiBaseURL,
  withCredentials: true, // envia cookie jwt automaticamente em toda requisicao
});

if (isDev) {
  console.info("[API] Base URL:", apiBaseURL);
}

api.interceptors.request.use((config) => {
  if (isDev) {
    console.debug("[API REQUEST]", {
      method: config.method,
      url: config.url,
    });
  }
  return config;
});

// Endpoints que retornam 401 de forma esperada — nao devem redirecionar para login
const AUTH_ENDPOINTS = ["/auth/me", "/auth/login", "/auth/logout"];

api.interceptors.response.use(
  (response) => {
    if (isDev) {
      console.debug("[API RESPONSE]", {
        status: response.status,
        url: response.config.url,
      });
    }
    return response;
  },
  (error) => {
    if (isDev) {
      console.error("[API ERROR]", {
        status: error.response?.status,
        url: error.config?.url,
        message: error.message,
      });
    }

    const isAuthEndpoint = AUTH_ENDPOINTS.some((ep) =>
      error.config?.url?.includes(ep)
    );

    if (error.response?.status === 401 && !isAuthEndpoint) {
      localStorage.removeItem("userId");
      localStorage.removeItem("userRole");
      localStorage.removeItem("email");
      localStorage.removeItem("userName");
      window.location.href = "/login";
    }

    return Promise.reject(error);
  }
);
