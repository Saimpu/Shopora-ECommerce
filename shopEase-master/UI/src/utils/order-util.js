export const createOrderRequest = (
    cartItems,
    userId,
    addressId,
    paymentMethod = "CARD"
) => {

    return {
        addressId: addressId,

        paymentMethod: paymentMethod,

        orderItemRequests: (cartItems ?? []).map(item => ({
            productId: item.productId,
            productVariantId: item.variant?.id,
            quantity: item.quantity
        }))
    };
};

export const getStepCount = {
    PENDING: 1,
    IN_PROGRESS: 2,
    SHIPPED: 3,
    DELIVERED: 4,
    CANCELLED: 0
};