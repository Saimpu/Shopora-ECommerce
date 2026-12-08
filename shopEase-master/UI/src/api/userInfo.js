import api from './client';

// Fetch customer profile
export const fetchUserDetails = async () => {
    const response = await api.get('/api/user/profile');

    return response.data;
};

// Update customer profile
export const updateUserProfileAPI = async (data) => {
    const response = await api.put('/api/user/profile', data);

    return response.data;
};

// Fetch all addresses
export const fetchAddressesAPI = async () => {
    const response = await api.get('/api/address');

    return response.data;
};

// Fetch single address
export const fetchAddressAPI = async (id) => {
    const response = await api.get(`/api/address/${id}`);

    return response.data;
};

// Add address
export const addAddressAPI = async (data) => {
    const response = await api.post('/api/address', data);

    return response.data;
};

// Update address
export const updateAddressAPI = async (id, data) => {
    const response = await api.put(`/api/address/${id}`, data);

    return response.data;
};

// Delete address
export const deleteAddressAPI = async (id) => {
    const response = await api.delete(`/api/address/${id}`);

    return response.data;
};

// Maintain compatibility with existing order components
export {
    fetchOrdersAPI as fetchOrderAPI,
    cancelOrderAPI
} from "./order";
