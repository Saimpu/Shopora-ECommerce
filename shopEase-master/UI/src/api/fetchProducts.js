import api from './client';
import { API_URLS } from './constant';


export const getAllProducts = async (categoryId, typeId) => {
    const params = new URLSearchParams();
    if (categoryId) params.set('categoryId', categoryId);
    if (typeId) params.set('typeId', typeId);
    const query = params.toString();
    const response = await api.get(`${API_URLS.GET_PRODUCTS}${query ? `?${query}` : ''}`);
    return Array.isArray(response.data) ? response.data : [];
}

export const getProductBySlug = async (slug) => {
    if (/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(slug ?? '')) {
        const response = await api.get(API_URLS.GET_PRODUCT(slug));
        return response.data ?? null;
    }
    const response = await api.get(API_URLS.GET_PRODUCTS, { params: { slug } });
    return Array.isArray(response.data) ? response.data[0] ?? null : null;
}
