import { createSlice } from "@reduxjs/toolkit";

// Safely load cart from local storage
const loadCart = () => {
    try {
        const savedCart = JSON.parse(
            localStorage.getItem('cart')
        );

        return Array.isArray(savedCart)
            ? savedCart
            : [];

    } catch {
        return [];
    }
};

const initialState = {
    cart: loadCart()
};

const cartSlice = createSlice({

    name: 'cartState',

    initialState,

    reducers: {

        // Add product to cart
        addToCart: (state, action) => {

            const newItem = action.payload;

            if (!newItem?.variant?.id) {
                return;
            }

            const quantity = Number(
                newItem.quantity ?? 1
            );
            const stock = Number(newItem.variant?.stockQuantity ?? 0);

            if (
                !Number.isInteger(quantity) ||
                quantity <= 0 || stock <= 0
            ) {
                return;
            }

            const existingItem = state.cart.find(
                item =>
                    item.variant?.id === newItem.variant.id
            );

            if (existingItem) {

                if (Number(existingItem.quantity) + quantity > stock) return;

                existingItem.quantity =
                    Number(existingItem.quantity) + quantity;

                existingItem.subTotal =
                    existingItem.quantity *
                    Number(existingItem.price);

            } else {

                state.cart.push({
                    ...newItem,
                    quantity: quantity,
                    subTotal:
                        quantity * Number(newItem.price)
                });

            }
        },

        // Remove only the selected product variant
        removeFromCart: (state, action) => {

            const variantId =
                action.payload?.variantId;

            if (!variantId) {
                return;
            }

            state.cart = state.cart.filter(
                item => item.variant?.id !== variantId
            );
        },

        // Update product quantity
        updateQuantity: (state, action) => {

            const variantId =
                action.payload?.variant_id;

            const quantity = Number(
                action.payload?.quantity
            );

            if (
                !Number.isInteger(quantity) ||
                quantity <= 0
            ) {
                return;
            }

            const item = state.cart.find(
                item => item.variant?.id === variantId
            );

            if (item) {

                if (quantity > Number(item.variant?.stockQuantity ?? 0)) return;

                item.quantity = quantity;

                item.subTotal =
                    quantity * Number(item.price);

            }
        },

        // Clear all cart items
        deleteCart: (state) => {
            state.cart = [];
        }
    }
});

// Export actions
export const {
    addToCart,
    removeFromCart,
    updateQuantity,
    deleteCart
} = cartSlice.actions;

// Count distinct cart items
export const countCartItems = (state) =>
    (state?.cartState?.cart ?? []).reduce((total, item) => total + Number(item?.quantity ?? 0), 0);

// Get all cart items
export const selectCartItems = (state) =>
    state?.cartState?.cart ?? [];

// Export reducer
export default cartSlice.reducer;
