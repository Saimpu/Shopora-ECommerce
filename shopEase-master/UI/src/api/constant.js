import { getToken } from "../utils/jwt-helper";

export const API_URLS = {

    GET_PRODUCTS: "/api/products",

    GET_PRODUCT: (id) => `/api/products/${id}`,

    GET_CATEGORIES: "/api/category",

    GET_CATEGORY: (id) => `/api/category/${id}`,

};

export const API_BASE_URL =
    import.meta.env.VITE_API_BASE_URL ||
    "http://localhost:8080";

export const OAUTH_BASE_URL =
    import.meta.env.PROD
        ? window.location.origin
        : API_BASE_URL;

export const getHeaders = () => {

    const token = getToken();

    return token
        ? { Authorization: `Bearer ${token}` }
        : {};
};