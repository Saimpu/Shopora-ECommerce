import api from './client';

// Create CARD or COD order
export const placeOrderAPI = async (data) => {
    const response = await api.post('/api/order', data);

    return response.data;
};

// Confirm Stripe payment
export const confirmPaymentAPI = async (data) => {
    const response = await api.post('/api/order/update-payment', data);

    return response.data;
};

// Resume payment for an existing unpaid order; this never creates another order.
export const retryPaymentAPI = async orderId => {
    const response = await api.post(`/api/order/${encodeURIComponent(orderId)}/retry-payment`);
    return response.data;
};

// Fetch customer orders
export const fetchOrdersAPI = async () => {
    const response = await api.get('/api/order/user');

    return response.data;
};

// Cancel customer order
export const cancelOrderAPI = async (orderId, reason) => {
    const response = await api.post(`/api/order/cancel/${orderId}`, { reason });

    return response.data;
};

// Admin order management
export const fetchAdminOrdersAPI = async (params = {}) => {
    const response = await api.get('/api/admin/orders', { params });
    return response.data;
};

export const fetchAdminOrderStatisticsAPI = async () => {
    const response = await api.get('/api/admin/orders/statistics');
    return response.data;
};

export const fetchAdminOrderAPI = async orderId => {
    const response = await api.get(`/api/admin/orders/${encodeURIComponent(orderId)}`);
    return response.data;
};

export const updateAdminOrderStatusAPI = async (orderId, status, note) => {
    const response = await api.patch(`/api/admin/orders/${encodeURIComponent(orderId)}/status`, { status, note });
    return response.data;
};

export const confirmCodOrderAPI = async orderId => {
    const response = await api.post(`/api/admin/orders/${encodeURIComponent(orderId)}/confirm-cod`);
    return response.data;
};

export const collectCodPaymentAPI = async orderId => {
    const response = await api.post(`/api/admin/orders/${encodeURIComponent(orderId)}/confirm-cod-payment`);
    return response.data;
};

export const updateOrderShipmentAPI = async (orderId, shipment) => {
    const response = await api.patch(`/api/admin/orders/${encodeURIComponent(orderId)}/shipment`, shipment);
    return response.data;
};

export const updateExpectedDeliveryAPI = async (orderId, expectedDeliveryDate) => {
    const response = await api.patch(`/api/admin/orders/${encodeURIComponent(orderId)}/expected-delivery`, { expectedDeliveryDate });
    return response.data;
};

export const cancelAdminOrderAPI = async (orderId, reason) => {
    const response = await api.post(`/api/admin/orders/${encodeURIComponent(orderId)}/cancel`, { reason });
    return response.data;
};

export const refundAdminOrderAPI = async orderId => {
    const response = await api.post(`/api/admin/orders/${encodeURIComponent(orderId)}/refund`);
    return response.data;
};

export const retryAdminRefundAPI = async orderId => {
    await api.post(`/api/admin/orders/${encodeURIComponent(orderId)}/refund/retry`);
};
