import api from './client';
import { API_URLS } from './constant';


export const fetchCategories = async () => {
    const response = await api.get(API_URLS.GET_CATEGORIES);
    return Array.isArray(response.data) ? response.data : [];
}
